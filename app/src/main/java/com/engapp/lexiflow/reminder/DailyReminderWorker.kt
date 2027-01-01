package com.engapp.lexiflow.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.engapp.lexiflow.LexiFlowApp
import com.engapp.lexiflow.MainActivity
import com.engapp.lexiflow.R
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.domain.LexiRepository
import com.engapp.lexiflow.domain.ReminderPlanner
import com.engapp.lexiflow.domain.ReminderSnapshot
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val lang = try {
            (applicationContext as? LexiFlowApp)?.container?.settingsStore?.settingsFlow?.first()?.resolvedLang()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } ?: AppLang.PL
        ensureChannel(lang)
        val notification = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lexiflow)
            .setContentTitle(lang.pick("LexiFlow • Przypomnienie", "LexiFlow • Reminder"))
            .setContentText(lang.pick("Sprawdzam zaplanowane powtórki…", "Checking scheduled reviews…"))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        return ForegroundInfo(ReminderScheduler.NOTIFICATION_ID + 1, notification)
    }

    override suspend fun doWork(): Result {
        val isTest = inputData.getBoolean(ReminderScheduler.KEY_IS_TEST, false)
        val app = applicationContext as? LexiFlowApp ?: return Result.success()

        try {
            app.container.repository.ensureSeeded()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
        }

        var settingsReadFailed = false
        var rescheduledNext = false
        var loadedSettings: com.engapp.lexiflow.data.local.AppSettings? = null
        try {
            val settings = app.container.settingsStore.readSettingsOrNull()
            loadedSettings = settings
            if (settings == null) {
                settingsReadFailed = true
            } else if (!isTest && !settings.reminderEnabled) {
                ReminderScheduler.syncSchedule(applicationContext, settings, fromWorker = true)
                return Result.success()
            } else {
                val dao = app.container.database.dao()
                val allEntries = dao.getAllEntriesOnce()
                val activeBand = settings.profile.resolvedLevelBand()
                val entries = allEntries.filter { activeBand.matchesEntry(it) }.ifEmpty { allEntries }
                val logs = dao.getAllStudyLogsOnce()
                val now = System.currentTimeMillis()
                val dueEntries = entries
                    .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= now }
                    .sortedBy { it.srsNextReviewAt }
                val toLearnTotal = entries.count { it.knowledgeState == KnowledgeState.TO_LEARN }
                val todayEpoch = LocalDate.now().toEpochDay()
                val todayLog = logs.firstOrNull { it.epochDay == todayEpoch }
                val streakDays = LexiRepository.calculateStreak(logs, todayEpoch)
                val lang = settings.resolvedLang()

                val snapshot = ReminderSnapshot(
                    dueNow = dueEntries.size,
                    toLearnTotal = toLearnTotal,
                    todayReviews = todayLog?.reviewsDone ?: 0,
                    todayPoints = todayLog?.pointsEarned ?: 0,
                    dailyCardGoal = settings.dailyGoal,
                    dailyPointGoal = settings.dailyPointGoal,
                    streakDays = streakDays,
                    displayName = settings.profile.displayName,
                    sampleDueTerm = dueEntries.firstOrNull()?.term.orEmpty()
                )

                val decision = ReminderPlanner.evaluate(
                    snapshot = snapshot,
                    smartMode = settings.reminderSmartMode,
                    lang = lang,
                    forceForTest = isTest
                )

                if (decision.shouldNotify && ReminderScheduler.hasNotificationPermission(applicationContext)) {
                    ensureChannel(lang)
                    val contentIntent = buildDeepLinkPendingIntent(decision.deepLinkRoute, requestCode = 7010)
                    val primaryActionIntent = buildDeepLinkPendingIntent(decision.deepLinkRoute, requestCode = 7011)

                    val builder = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_stat_lexiflow)
                        .setContentTitle(decision.title)
                        .setContentText(decision.body)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(decision.bigText))
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setCategory(NotificationCompat.CATEGORY_REMINDER)
                        .setAutoCancel(true)
                        .setContentIntent(contentIntent)
                        .addAction(0, decision.actionLabel, primaryActionIntent)

                    if (decision.secondaryActionLabel != null && decision.secondaryRoute != null) {
                        val secondaryActionIntent = buildDeepLinkPendingIntent(
                            decision.secondaryRoute,
                            requestCode = 7012
                        )
                        builder.addAction(0, decision.secondaryActionLabel, secondaryActionIntent)
                    }

                    val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(
                            applicationContext,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                    if (canNotify) {
                        try {
                            NotificationManagerCompat.from(applicationContext)
                                .notify(ReminderScheduler.NOTIFICATION_ID, builder.build())
                        } catch (_: SecurityException) {
                            // Notification permission revoked between check and post.
                        }
                    }
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Never fail the worker when finally chains the next reminder via APPEND_OR_REPLACE,
            // otherwise WorkManager cascade-fails all future daily reminders.
        } finally {
            if (!isTest && !isStopped) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    val freshSettings = app.container.settingsStore.readSettingsOrNull()
                    if (freshSettings != null && !freshSettings.reminderEnabled) {
                        settingsReadFailed = false
                    }
                    val targetSettings = freshSettings ?: loadedSettings
                    if (targetSettings != null && targetSettings.reminderEnabled) {
                        ReminderScheduler.syncSchedule(
                            context = applicationContext,
                            settings = targetSettings,
                            replaceExisting = false,
                            minLeadSeconds = 3600L,
                            fromWorker = true
                        )
                        rescheduledNext = true
                    }
                }
            }
        }

        if (settingsReadFailed && !isTest && !rescheduledNext && runAttemptCount < 3) {
            return Result.retry()
        }
        return Result.success()
    }

    private fun ensureChannel(lang: AppLang) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            ReminderScheduler.CHANNEL_ID,
            lang.pick("Codzienne przypomnienia", "Daily Review Reminders"),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = lang.pick(
                "Inteligentne przypomnienia o powtórkach SRS i ochronie serii w LexiFlow",
                "Smart reminders for due SRS reviews and streak protection in LexiFlow"
            )
            setShowBadge(true)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildDeepLinkPendingIntent(route: String, requestCode: Int): PendingIntent {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_ROUTE, route)
        }
        return PendingIntent.getActivity(
            applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

package com.engapp.lexiflow.reminder

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.domain.ReminderPlanner
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val UNIQUE_DAILY_WORK_NAME = "lexiflow_daily_reminder"
    const val UNIQUE_TEST_WORK_NAME = "lexiflow_daily_reminder_test"
    const val KEY_IS_TEST = "is_test"
    const val CHANNEL_ID = "lexiflow_daily_reminder"
    const val NOTIFICATION_ID = 7002

    fun syncSchedule(
        context: Context,
        settings: AppSettings,
        replaceExisting: Boolean = true,
        minLeadSeconds: Long = 60L,
        fromWorker: Boolean = false
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!settings.reminderEnabled) {
            workManager.cancelUniqueWork(UNIQUE_DAILY_WORK_NAME)
            return
        }

        val next = ReminderPlanner.computeNextReminder(
            now = ZonedDateTime.now(),
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            minLeadSeconds = minLeadSeconds
        )

        val request = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInitialDelay(next.delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_IS_TEST to false))
            .addTag(UNIQUE_DAILY_WORK_NAME)
            .build()

        val policy = when {
            fromWorker -> ExistingWorkPolicy.APPEND_OR_REPLACE
            replaceExisting -> ExistingWorkPolicy.REPLACE
            else -> ExistingWorkPolicy.KEEP
        }
        workManager.enqueueUniqueWork(UNIQUE_DAILY_WORK_NAME, policy, request)
    }

    fun enqueueTestNotification(context: Context) {
        val request = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInputData(workDataOf(KEY_IS_TEST to true))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(UNIQUE_TEST_WORK_NAME)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_TEST_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}

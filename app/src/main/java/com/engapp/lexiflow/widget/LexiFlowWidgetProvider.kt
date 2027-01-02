package com.engapp.lexiflow.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.content.res.Configuration
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.engapp.lexiflow.LexiFlowApp
import com.engapp.lexiflow.MainActivity
import com.engapp.lexiflow.R
import com.engapp.lexiflow.commute.CommuteSessionManager
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.theme.ApplePalette
import com.engapp.lexiflow.ui.theme.UiStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.LocalDate

class LexiFlowWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        widgetScope.launch {
            try {
                withTimeoutOrNull(5_500L) {
                    refreshAllWidgetsSuspend(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pending = goAsync()
        widgetScope.launch {
            try {
                withTimeoutOrNull(5_500L) {
                    refreshAllWidgetsSuspend(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // Custom actions are now routed via non-exported WidgetActionReceiver so
        // third-party apps cannot trigger TTS or mutate widget state through this exported receiver.
    }

    companion object {
        const val ACTION_WIDGET_SPEAK = "com.engapp.lexiflow.ACTION_WIDGET_SPEAK"
        const val ACTION_WIDGET_NEXT = "com.engapp.lexiflow.ACTION_WIDGET_NEXT"
        const val EXTRA_WORD_ID = "com.engapp.lexiflow.widget.EXTRA_WORD_ID"
        private const val PREFS_NAME = "lexiflow_widget_prefs"
        private const val KEY_OFFSET = "widget_word_offset"

        private val widgetExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, _ -> }
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + widgetExceptionHandler)
        private val refreshMutex = Mutex()
        private var debouncedRefreshJob: kotlinx.coroutines.Job? = null
        private var speakJob: kotlinx.coroutines.Job? = null
        private val speakSeq = java.util.concurrent.atomic.AtomicLong(0L)

        internal suspend fun handleNextAction(appCtx: Context) {
            withTimeoutOrNull(5_500L) {
                refreshMutex.withLock {
                    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val nextOffset = prefs.getInt(KEY_OFFSET, 0) + 1
                    prefs.edit { putInt(KEY_OFFSET, nextOffset) }
                }
                refreshAllWidgetsSuspend(appCtx)
            }
        }

        internal suspend fun handleSpeakAction(appCtx: Context, wordId: Long) {
            val app = appCtx.applicationContext as? LexiFlowApp ?: return
            val mySeq = speakSeq.incrementAndGet()
            kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                val cm = app.container.commuteManager
                val cState = cm.state.value
                if (cState.holdsAudioSession) {
                    cm.pause()
                } else if (cm.isStarting()) {
                    cm.stopSession()
                }
            }
            val job = synchronized(this) {
                if (speakSeq.get() != mySeq) return
                speakJob?.cancel()
                widgetScope.launch {
                    withTimeoutOrNull(6_500L) {
                        try {
                            app.container.repository.ensureSeeded()
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                        }
                        val dao = app.container.database.dao()
                        val settings = app.container.settingsStore.settingsFlow.first()
                        val entry = if (wordId > 0L) dao.getEntryById(wordId) else {
                            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            val activeBand = settings.profile.resolvedLevelBand()
                            val all = dao.getAllEntriesOnce()
                            val scoped = all.filter { activeBand.matchesEntry(it) }.ifEmpty { all }
                            CommuteSessionManager.pickWidgetWord(
                                scoped,
                                offset = prefs.getInt(KEY_OFFSET, 0)
                            )
                        }
                        if (entry != null && speakSeq.get() == mySeq) {
                            val isUs = settings.accent.equals("US", ignoreCase = true)
                            app.container.britishAudioPlayer.speakAndAwait(
                                entry = entry,
                                text = entry.term,
                                accent = if (isUs) "US" else "UK",
                                speechRate = settings.speechRate,
                                slow = false,
                                preferNativeUkMp3 = !isUs && settings.preferNativeUkAudio,
                                preferredUkVoiceName = if (isUs) settings.usVoiceName else settings.ukVoiceName,
                                allowNetworkFetch = false,
                                randomizeUkVoice = !isUs && settings.randomizeUkVoice && settings.ukVoiceName.isBlank()
                            )
                        }
                    } ?: run {
                        if (speakSeq.get() == mySeq) app.container.britishAudioPlayer.stop()
                    }
                }.also { speakJob = it }
            }
            withTimeoutOrNull(7_000L) { job.join() }
        }

        fun refreshAllWidgets(context: Context) {
            val appCtx = context.applicationContext
            synchronized(this) {
                debouncedRefreshJob?.cancel()
                debouncedRefreshJob = widgetScope.launch {
                    kotlinx.coroutines.delay(350L)
                    try {
                        refreshAllWidgetsSuspend(appCtx)
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                    }
                }
            }
        }

        private suspend fun refreshAllWidgetsSuspend(context: Context) = refreshMutex.withLock {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = runCatching {
                manager.getAppWidgetIds(ComponentName(appCtx, LexiFlowWidgetProvider::class.java))
            }.getOrDefault(IntArray(0))
            if (ids.isEmpty()) return@withLock

            run {
                val app = appCtx as? LexiFlowApp ?: return@withLock
                try {
                    app.container.repository.ensureSeeded()
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                }
                val dao = app.container.database.dao()
                val entries = try {
                    dao.getAllEntriesOnce()
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    emptyList()
                }
                val logs = try {
                    dao.getAllStudyLogsOnce()
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    emptyList()
                }
                val settings = try {
                    app.container.settingsStore.settingsFlow.first()
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    AppSettings()
                }
                val activeBand = settings.profile.resolvedLevelBand()
                val scopedEntries = entries.filter { activeBand.matchesEntry(it) }.ifEmpty { entries }
                val now = System.currentTimeMillis()
                val dueCount = scopedEntries.count { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= now }
                val totalPoints = logs.sumOf { it.pointsEarned }

                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val offset = prefs.getInt(KEY_OFFSET, 0)
                val word = CommuteSessionManager.pickWidgetWord(
                    allEntries = scopedEntries,
                    offset = offset,
                    dayOfYear = LocalDate.now().dayOfYear,
                    nowMillis = now
                )

                val lang = settings.resolvedLang()
                val wScale = settings.textScale.coerceIn(1.0f, 1.25f)
                val isApple = UiStyle.fromKey(settings.uiStyle) == UiStyle.APPLE_GLASS
                val isDark = when (settings.themeMode) {
                    "DARK" -> true
                    "LIGHT" -> false
                    else -> (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                }

                val isUs = settings.accent.equals("US", ignoreCase = true)
                val firstEx = word?.examples()?.firstOrNull { it.sentence.isNotBlank() }?.sentence
                val bmp = if (word != null) loadRoundedWidgetArt(appCtx, word, 128) else null
                val sysScale = appCtx.resources.configuration.fontScale.coerceIn(0.85f, 1.5f)
                val combinedScale = (sysScale * wScale).coerceIn(0.9f, 1.30f)

                fun buildWidgetViews(): RemoteViews {
                    val views = RemoteViews(appCtx.packageName, R.layout.widget_lexiflow_word)
                    if (isApple) {
                        val palette = ApplePalette.fromKey(settings.applePalette)
                        val isNeonCrimson = palette == ApplePalette.NEON_CRIMSON
                        val bgRes = if (isDark) R.drawable.widget_bg_apple_dark else R.drawable.widget_bg_apple_light
                        val pillRes = if (isDark) R.drawable.widget_pill_apple_dark else R.drawable.widget_pill_apple_light
                        val ctaRes = when {
                            isNeonCrimson && isDark -> R.drawable.widget_pill_apple_neon
                            isNeonCrimson && !isDark -> R.drawable.widget_pill_apple_neon_light
                            else -> R.drawable.widget_pill_apple_blue
                        }
                        val primaryText = if (isDark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
                        val secondaryText = if (isDark) 0xFFD1D1D6.toInt() else 0xFF3C3C43.toInt()
                        val accentPrimary = if (isNeonCrimson) {
                            if (isDark) 0xFFFF5CA8.toInt() else 0xFFB81862.toInt()
                        } else {
                            if (isDark) 0xFF409CFF.toInt() else 0xFF0055B8.toInt()
                        }
                        val accentDue = if (isNeonCrimson) {
                            if (isDark) 0xFFC084FC.toInt() else 0xFF6D28D9.toInt()
                        } else {
                            accentPrimary
                        }
                        val accentPoints = if (isNeonCrimson) {
                            if (isDark) 0xFFFF5A78.toInt() else 0xFFB91C3C.toInt()
                        } else {
                            if (isDark) 0xFFFFB340.toInt() else 0xFF8A4700.toInt()
                        }
                        views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
                        views.setInt(R.id.widget_due_badge, "setBackgroundResource", pillRes)
                        views.setInt(R.id.widget_points_badge, "setBackgroundResource", pillRes)
                        views.setInt(R.id.widget_btn_speak, "setBackgroundResource", pillRes)
                        views.setInt(R.id.widget_btn_next, "setBackgroundResource", pillRes)
                        views.setInt(R.id.widget_btn_practice, "setBackgroundResource", ctaRes)
                        views.setTextColor(R.id.widget_brand, accentPrimary)
                        views.setTextColor(R.id.widget_due_badge, accentDue)
                        views.setTextColor(R.id.widget_points_badge, accentPoints)
                        views.setTextColor(R.id.widget_term, primaryText)
                        views.setTextColor(R.id.widget_phonetic, accentPrimary)
                        views.setTextColor(R.id.widget_translation, if (isNeonCrimson) accentDue else primaryText)
                        views.setTextColor(R.id.widget_definition, secondaryText)
                        views.setTextColor(R.id.widget_example, secondaryText)
                        views.setTextColor(R.id.widget_btn_speak, primaryText)
                        views.setTextColor(R.id.widget_btn_next, primaryText)
                        views.setTextColor(R.id.widget_btn_practice, 0xFFFFFFFF.toInt())
                    } else if (isDark) {
                        views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_obsidian)
                        views.setInt(R.id.widget_due_badge, "setBackgroundResource", R.drawable.widget_pill_dark)
                        views.setInt(R.id.widget_points_badge, "setBackgroundResource", R.drawable.widget_pill_dark)
                        views.setInt(R.id.widget_btn_speak, "setBackgroundResource", R.drawable.widget_pill_dark)
                        views.setInt(R.id.widget_btn_next, "setBackgroundResource", R.drawable.widget_pill_dark)
                        views.setInt(R.id.widget_btn_practice, "setBackgroundResource", R.drawable.widget_pill_purple)
                        views.setTextColor(R.id.widget_brand, 0xFFD8B4FE.toInt())
                        views.setTextColor(R.id.widget_due_badge, 0xFF33B5C8.toInt())
                        views.setTextColor(R.id.widget_points_badge, 0xFFFFB830.toInt())
                        views.setTextColor(R.id.widget_term, 0xFFFFFFFF.toInt())
                        views.setTextColor(R.id.widget_phonetic, 0xFF33B5C8.toInt())
                        views.setTextColor(R.id.widget_translation, 0xFFC084FC.toInt())
                        views.setTextColor(R.id.widget_definition, 0xFFD1D5DB.toInt())
                        views.setTextColor(R.id.widget_example, 0xFFE9D5FF.toInt())
                        views.setTextColor(R.id.widget_btn_speak, 0xFFFFFFFF.toInt())
                        views.setTextColor(R.id.widget_btn_next, 0xFFFFFFFF.toInt())
                        views.setTextColor(R.id.widget_btn_practice, 0xFFFFFFFF.toInt())
                    } else {
                        views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_apple_light)
                        views.setInt(R.id.widget_due_badge, "setBackgroundResource", R.drawable.widget_pill_apple_light)
                        views.setInt(R.id.widget_points_badge, "setBackgroundResource", R.drawable.widget_pill_apple_light)
                        views.setInt(R.id.widget_btn_speak, "setBackgroundResource", R.drawable.widget_pill_apple_light)
                        views.setInt(R.id.widget_btn_next, "setBackgroundResource", R.drawable.widget_pill_apple_light)
                        views.setInt(R.id.widget_btn_practice, "setBackgroundResource", R.drawable.widget_pill_purple)
                        views.setTextColor(R.id.widget_brand, 0xFF6D28D9.toInt())
                        views.setTextColor(R.id.widget_due_badge, 0xFF0B637A.toInt())
                        views.setTextColor(R.id.widget_points_badge, 0xFF8A4700.toInt())
                        views.setTextColor(R.id.widget_term, 0xFF141624.toInt())
                        views.setTextColor(R.id.widget_phonetic, 0xFF0B637A.toInt())
                        views.setTextColor(R.id.widget_translation, 0xFF6D28D9.toInt())
                        views.setTextColor(R.id.widget_definition, 0xFF3C3C43.toInt())
                        views.setTextColor(R.id.widget_example, 0xFF4C1D95.toInt())
                        views.setTextColor(R.id.widget_btn_speak, 0xFF141624.toInt())
                        views.setTextColor(R.id.widget_btn_next, 0xFF141624.toInt())
                        views.setTextColor(R.id.widget_btn_practice, 0xFFFFFFFF.toInt())
                    }

                    views.setTextViewText(R.id.widget_brand, "LexiFlow ${activeBand.badge}")
                    views.setTextViewText(R.id.widget_due_badge, lang.pick("$dueCount do powt.", "$dueCount due"))
                    views.setTextViewText(R.id.widget_points_badge, lang.pick("$totalPoints pkt", "$totalPoints pts"))
                    views.setTextViewText(R.id.widget_btn_speak, if (isUs) "🔊 US" else "🔊 UK")
                    views.setTextViewText(R.id.widget_btn_next, lang.pick("↻ Dalej", "↻ Next"))
                    views.setTextViewText(R.id.widget_btn_practice, lang.pick("Ćwicz", "Practice"))
                    views.setContentDescription(R.id.widget_btn_speak, lang.pick("Odsłuchaj wymowę ${if (isUs) "US" else "UK"}", "Speak ${if (isUs) "US" else "UK"} pronunciation"))
                    views.setContentDescription(R.id.widget_btn_next, lang.pick("Następne słowo", "Next word"))
                    views.setContentDescription(R.id.widget_btn_practice, lang.pick("Ćwicz słowo", "Practice word"))
                    // Avoid double-multiplying app textScale on top of system fontScale in compact widgets
                    val headerScale = combinedScale.coerceAtMost(1.18f)
                    views.setTextViewTextSize(R.id.widget_brand, TypedValue.COMPLEX_UNIT_DIP, 11f * headerScale)
                    views.setTextViewTextSize(R.id.widget_due_badge, TypedValue.COMPLEX_UNIT_DIP, 11f * headerScale)
                    views.setTextViewTextSize(R.id.widget_points_badge, TypedValue.COMPLEX_UNIT_DIP, 11f * headerScale)
                    views.setTextViewTextSize(R.id.widget_btn_speak, TypedValue.COMPLEX_UNIT_DIP, 12f * headerScale)
                    views.setTextViewTextSize(R.id.widget_btn_next, TypedValue.COMPLEX_UNIT_DIP, 12f * headerScale)
                    views.setTextViewTextSize(R.id.widget_btn_practice, TypedValue.COMPLEX_UNIT_DIP, 12f * headerScale)
                    views.setTextViewTextSize(R.id.widget_term, TypedValue.COMPLEX_UNIT_DIP, 18f * combinedScale)
                    views.setTextViewTextSize(R.id.widget_phonetic, TypedValue.COMPLEX_UNIT_DIP, 12f * combinedScale)
                    views.setTextViewTextSize(R.id.widget_translation, TypedValue.COMPLEX_UNIT_DIP, 13f * combinedScale)
                    views.setTextViewTextSize(R.id.widget_definition, TypedValue.COMPLEX_UNIT_DIP, 12f * combinedScale)
                    views.setTextViewTextSize(R.id.widget_example, TypedValue.COMPLEX_UNIT_DIP, 12f * combinedScale)

                    if (word != null) {
                        views.setViewVisibility(R.id.widget_btn_speak, View.VISIBLE)
                        views.setTextViewText(R.id.widget_term, word.term)
                        views.setTextViewText(
                            R.id.widget_phonetic,
                            if (isUs) word.phoneticUs.ifBlank { word.phoneticUk }.ifBlank { word.cefrLevel }
                            else word.phoneticUk.ifBlank { word.cefrLevel }
                        )
                        views.setTextViewText(R.id.widget_translation, word.translationPl)
                        views.setTextViewText(R.id.widget_definition, word.definitionEn)
                        if (bmp != null) {
                            views.setImageViewBitmap(R.id.widget_art, bmp)
                        } else {
                            views.setImageViewResource(R.id.widget_art, R.mipmap.ic_launcher)
                        }

                        val speakPending = PendingIntent.getBroadcast(
                            appCtx,
                            201,
                            Intent(appCtx, WidgetActionReceiver::class.java).apply {
                                action = ACTION_WIDGET_SPEAK
                                putExtra(EXTRA_WORD_ID, word.id)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_btn_speak, speakPending)

                        val openCardPending = PendingIntent.getActivity(
                            appCtx,
                            202,
                            Intent(appCtx, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra(MainActivity.EXTRA_OPEN_WORD_ID, word.id)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_content_row, openCardPending)
                    } else {
                        views.setViewVisibility(R.id.widget_btn_speak, View.GONE)
                        views.setTextViewText(R.id.widget_term, "LexiFlow ${activeBand.badge}")
                        views.setTextViewText(R.id.widget_phonetic, "")
                        views.setTextViewText(R.id.widget_translation, lang.pick("Otwórz aplikację, aby rozpocząć", "Open app to start learning"))
                        views.setTextViewText(R.id.widget_definition, "")
                        views.setViewVisibility(R.id.widget_example, View.GONE)
                        val openAppPending = PendingIntent.getActivity(
                            appCtx,
                            205,
                            Intent(appCtx, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_content_row, openAppPending)
                    }

                    val nextPending = PendingIntent.getBroadcast(
                        appCtx,
                        203,
                        Intent(appCtx, WidgetActionReceiver::class.java).apply { action = ACTION_WIDGET_NEXT },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_btn_next, nextPending)

                    val practicePending = PendingIntent.getActivity(
                        appCtx,
                        204,
                        Intent(appCtx, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(MainActivity.EXTRA_START_ROUTE, "srs_session?mode=ADAPTIVE")
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_btn_practice, practicePending)
                    return views
                }

                ids.forEach { id ->
                    runCatching {
                        val views = buildWidgetViews()
                        val opts = manager.getAppWidgetOptions(id)
                        val minHeightDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 220)
                        val showExample = !firstEx.isNullOrBlank() &&
                            minHeightDp >= 225 &&
                            !(combinedScale > 1.15f && minHeightDp < 245)
                        if (showExample) {
                            views.setViewVisibility(R.id.widget_example, View.VISIBLE)
                            views.setTextViewText(R.id.widget_example, "“$firstEx”")
                        } else {
                            views.setViewVisibility(R.id.widget_example, View.GONE)
                        }
                        if (minHeightDp < 195 && combinedScale > 1.15f) {
                            views.setViewVisibility(R.id.widget_definition, View.GONE)
                        } else {
                            views.setViewVisibility(R.id.widget_definition, View.VISIBLE)
                            views.setInt(R.id.widget_definition, "setMaxLines", if (minHeightDp < 195) 1 else 2)
                        }
                        manager.updateAppWidget(id, views)
                    }
                }
            }
        }

        fun requestPinWidget(context: Context): Boolean = runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, LexiFlowWidgetProvider::class.java)
            if (manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(provider, null, null)
            } else {
                false
            }
        }.getOrDefault(false)

        private fun loadRoundedWidgetArt(context: Context, entry: VocabEntryEntity, sizePx: Int): Bitmap? {
            fun decodeStream(opener: () -> java.io.InputStream): Bitmap? {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching { opener().use { BitmapFactory.decodeStream(it, null, bounds) } }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                var inSample = 1
                while (bounds.outWidth / (inSample * 2) >= sizePx && bounds.outHeight / (inSample * 2) >= sizePx) {
                    inSample *= 2
                }
                return runCatching {
                    opener().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = inSample }) }
                }.getOrNull()
            }

            val src: Bitmap = run {
                if (entry.customImagePath.isNotBlank() && File(entry.customImagePath).exists()) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    runCatching { BitmapFactory.decodeFile(entry.customImagePath, bounds) }
                    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                        var inSample = 1
                        while (bounds.outWidth / (inSample * 2) >= sizePx && bounds.outHeight / (inSample * 2) >= sizePx) {
                            inSample *= 2
                        }
                        runCatching {
                            BitmapFactory.decodeFile(entry.customImagePath, BitmapFactory.Options().apply { inSampleSize = inSample })
                        }.getOrNull()?.let { return@run it }
                    }
                }
                if (entry.artAssetKey.isNotBlank()) {
                    decodeStream { context.assets.open("art/${entry.artAssetKey}.webp") }?.let { return@run it }
                }
                decodeStream { context.assets.open("art/${entry.visualScene.ifBlank { "prism" }}.webp") }
            } ?: return null
            var cropped: Bitmap? = null
            var scaled: Bitmap? = null
            return try {
                val side = minOf(src.width, src.height)
                val x = (src.width - side) / 2
                val y = (src.height - side) / 2
                cropped = Bitmap.createBitmap(src, x, y, side, side)
                scaled = cropped.scale(sizePx, sizePx)
                val out = createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
                val radius = sizePx * 0.16f
                canvas.drawRoundRect(rect, radius, radius, paint)
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                canvas.drawBitmap(scaled, 0f, 0f, paint)
                out
            } catch (_: Throwable) {
                null
            } finally {
                if (scaled != null && scaled !== cropped && !scaled.isRecycled) scaled.recycle()
                if (cropped != null && cropped !== src && !cropped.isRecycled) cropped.recycle()
                if (!src.isRecycled) src.recycle()
            }
        }
    }
}

package com.engapp.lexiflow.commute

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.engapp.lexiflow.LexiFlowApp
import com.engapp.lexiflow.MainActivity
import com.engapp.lexiflow.R
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AudioCommuteService : Service() {

    private val manager: CommuteSessionManager by lazy {
        (application as LexiFlowApp).container.commuteManager
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> })
    private var currentLang: AppLang = AppLang.PL
    private var currentAccent: String = "UK"
    private var mediaSession: MediaSession? = null
    private var cachedArtKey: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var artLoadJob: kotlinx.coroutines.Job? = null
    private var pausedIdleStopJob: kotlinx.coroutines.Job? = null
    private var startGuardJob: kotlinx.coroutines.Job? = null
    private var isDetachedForPause = false
    private var inStartCommand = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var noisyReceiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (manager.state.value.holdsAudioSession) {
                    manager.pause()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private val notificationListener: (CommuteUiState) -> Unit = { state ->
        syncWakeLock(state)
        if (!inStartCommand) {
            refreshMediaAndNotification(state)
        }
    }

    override fun onCreate() {
        super.onCreate()
        currentLang = AppLang.PL
        ensureChannel()
        serviceScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val cached = com.engapp.lexiflow.data.local.SettingsStore.readCachedLang(applicationContext)
            if (cached != currentLang) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    currentLang = cached
                    ensureChannel()
                    syncMediaSession(manager.state.value)
                    updateNotification(manager.state.value)
                }
            }
        }
        serviceScope.launch {
            (application as LexiFlowApp).container.settingsStore.settingsFlow.collect { appSettings ->
                val resolved = appSettings.resolvedLang()
                val accent = if (appSettings.accent.equals("US", ignoreCase = true)) "US" else "UK"
                if (resolved != currentLang || accent != currentAccent) {
                    val langChanged = resolved != currentLang
                    currentLang = resolved
                    currentAccent = accent
                    if (langChanged) ensureChannel()
                    syncMediaSession(manager.state.value)
                    updateNotification(manager.state.value)
                }
            }
        }
        mediaSession = MediaSession(this, "LexiFlowAudioCommute").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    manager.startOrResume()
                }

                override fun onPause() {
                    manager.pause()
                }

                override fun onSkipToNext() {
                    manager.next()
                }

                override fun onSkipToPrevious() {
                    manager.previous()
                }

                override fun onStop() {
                    manager.stopSession()
                    stopSelf()
                }

                override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                    when (action) {
                        ACTION_MARK_KNOWN -> manager.markCurrentWordKnown()
                        ACTION_MARK_HARD -> manager.markCurrentWordHard()
                    }
                }
            })
            isActive = true
        }
        manager.onNotificationUpdate = notificationListener
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LexiFlow:AudioCommuteWakeLock")?.apply {
            setReferenceCounted(false)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            manager.stopSession()
            releaseWakeLock()
            syncMediaSession(manager.state.value)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialState = manager.state.value
        val notification = buildNotification(initialState, artBitmap = cachedArtBitmap)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, notification)
            }
            true
        }.getOrDefault(false)
        if (!started) {
            manager.onNotificationUpdate = null
            manager.stopSession()
            releaseWakeLock()
            cancelCommuteNotification()
            stopSelf()
            return START_NOT_STICKY
        }
        isDetachedForPause = false

        inStartCommand = true
        try {
            when (intent?.action) {
                ACTION_TOGGLE_PAUSE -> manager.togglePlayPause()
                ACTION_NEXT -> manager.next()
                ACTION_PREV -> manager.previous()
                ACTION_MARK_KNOWN -> manager.markCurrentWordKnown()
                ACTION_MARK_HARD -> manager.markCurrentWordHard()
            }
        } finally {
            inStartCommand = false
        }

        val currentState = manager.state.value
        syncWakeLock(currentState)
        startGuardJob?.cancel()
        startGuardJob = serviceScope.launch {
            kotlinx.coroutines.delay(4_500L)
            if (!manager.state.value.isPlaying && !manager.isStarting()) {
                cancelCommuteNotification()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        refreshMediaAndNotification(currentState)
        return START_NOT_STICKY
    }

    private fun cancelCommuteNotification() {
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIF_ID)
        }
    }

    override fun onDestroy() {
        val isCurrentOwner = manager.onNotificationUpdate === notificationListener
        if (isCurrentOwner) {
            manager.onNotificationUpdate = null
        }
        startGuardJob?.cancel()
        startGuardJob = null
        pausedIdleStopJob?.cancel()
        pausedIdleStopJob = null
        artLoadJob?.cancel()
        artLoadJob = null
        if (isCurrentOwner && manager.state.value.holdsAudioSession) {
            manager.pause()
        }
        releaseWakeLock()
        wakeLock = null
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyReceiverRegistered = false
        }
        serviceScope.cancel()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        cachedArtKey = null
        cachedArtBitmap = null
        if (isCurrentOwner) {
            cancelCommuteNotification()
        }
        super.onDestroy()
    }

    private fun syncWakeLock(state: CommuteUiState) {
        val wl = wakeLock ?: return
        if (state.isPlaying && !state.isPaused) {
            runCatching {
                wl.acquire(WAKELOCK_TIMEOUT_MS)
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        val wl = wakeLock ?: return
        runCatching {
            if (wl.isHeld) wl.release()
        }
    }

    private fun refreshMediaAndNotification(state: CommuteUiState) {
        if (!state.isPlaying) {
            if (manager.isStarting()) {
                return
            }
            pausedIdleStopJob?.cancel()
            pausedIdleStopJob = null
            startGuardJob?.cancel()
            startGuardJob = null
            syncMediaSession(state, null)
            cancelCommuteNotification()
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return
        }
        if (state.isPaused && !manager.isStarting()) {
            if (!state.isTransientFocusPause && !isDetachedForPause) {
                isDetachedForPause = true
                runCatching { stopForeground(STOP_FOREGROUND_DETACH) }
            }
            if (pausedIdleStopJob == null || pausedIdleStopJob?.isActive != true) {
                pausedIdleStopJob = serviceScope.launch {
                    kotlinx.coroutines.delay(5 * 60_000L)
                    if (manager.state.value.isPlaying && manager.state.value.isPaused) {
                        manager.stopSession()
                        cancelCommuteNotification()
                        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                        stopSelf()
                    }
                }
            }
        } else {
            pausedIdleStopJob?.cancel()
            pausedIdleStopJob = null
            if (isDetachedForPause && !manager.isStarting()) {
                val notif = buildNotification(state, cachedArtBitmap)
                val reattached = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                    } else {
                        startForeground(NOTIF_ID, notif)
                    }
                    true
                }.getOrDefault(false)
                if (reattached) {
                    isDetachedForPause = false
                } else if (!manager.isStarting()) {
                    manager.pause()
                    return
                }
            }
        }

        val entry = state.currentEntry
        if (entry == null) {
            syncMediaSession(state, null)
            if (state.isPlaying) updateNotification(state, null)
            return
        }
        val key = artCacheKey(entry)
        if (key == cachedArtKey) {
            syncMediaSession(state, cachedArtBitmap)
            if (state.isPlaying) updateNotification(state, cachedArtBitmap)
            return
        }
        artLoadJob?.cancel()
        syncMediaSession(state, null)
        if (state.isPlaying) updateNotification(state, null)
        artLoadJob = serviceScope.launch {
            val bmp = withContext(Dispatchers.IO) { loadArtworkBitmap(entry, maxPx = 256) }
            if (manager.state.value.currentEntry?.id != entry.id) return@launch
            cachedArtKey = key
            cachedArtBitmap = bmp
            val latest = manager.state.value
            syncMediaSession(latest, bmp)
            if (latest.isPlaying) updateNotification(latest, bmp)
        }
    }

    private fun artCacheKey(entry: VocabEntryEntity): String = when {
        entry.customImagePath.isNotBlank() -> "file:${entry.customImagePath}"
        entry.artAssetKey.isNotBlank() -> "asset:art/${entry.artAssetKey}.webp"
        else -> "asset:art/${entry.visualScene.ifBlank { "prism" }}.webp"
    }

    private fun syncMediaSession(state: CommuteUiState, artBitmap: Bitmap? = cachedArtBitmap) {
        val session = mediaSession ?: return
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_STOP

        val pbState = when {
            !state.isPlaying -> PlaybackState.STATE_STOPPED
            state.isPaused -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_PLAYING
        }
        val playbackSpeed = if (state.isPlaying && !state.isPaused) state.config.speechRate else 0f

        val pbBuilder = PlaybackState.Builder()
            .setActions(actions)
            .setState(pbState, PlaybackState.PLAYBACK_POSITION_UNKNOWN, playbackSpeed)
            .addCustomAction(
                ACTION_MARK_KNOWN,
                currentLang.pick("Znam", "Known"),
                android.R.drawable.checkbox_on_background
            )
            .addCustomAction(
                ACTION_MARK_HARD,
                currentLang.pick("Trudne", "Hard"),
                android.R.drawable.ic_dialog_alert
            )
        session.setPlaybackState(pbBuilder.build())

        val entry = state.currentEntry
        if (entry != null) {
            val phonetic = if (currentAccent == "US") entry.phoneticUs.ifBlank { entry.phoneticUk } else entry.phoneticUk
            val metaBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, entry.term)
                .putString(
                    MediaMetadata.METADATA_KEY_ARTIST,
                    "$phonetic • ${entry.cefrLevel} • ${state.stage.label(currentLang, currentAccent)}"
                )
                .putString(
                    MediaMetadata.METADATA_KEY_ALBUM,
                    currentLang.pick("LexiFlow • Tryb Audio", "LexiFlow Audio Commute")
                )

            artBitmap?.let { bmp ->
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
            }
            session.setMetadata(metaBuilder.build())
        }
    }

    private fun loadArtworkBitmap(entry: VocabEntryEntity, maxPx: Int): Bitmap? {
        fun decodeFromStream(opener: () -> java.io.InputStream): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            runCatching { opener().use { BitmapFactory.decodeStream(it, null, bounds) } }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var inSample = 1
            while (bounds.outWidth / (inSample * 2) >= maxPx && bounds.outHeight / (inSample * 2) >= maxPx) {
                inSample *= 2
            }
            return runCatching {
                opener().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = inSample }) }
            }.getOrNull()
        }

        if (entry.customImagePath.isNotBlank()) {
            val f = File(entry.customImagePath)
            if (f.exists()) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching { BitmapFactory.decodeFile(f.absolutePath, bounds) }
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    var inSample = 1
                    while (bounds.outWidth / (inSample * 2) >= maxPx && bounds.outHeight / (inSample * 2) >= maxPx) {
                        inSample *= 2
                    }
                    runCatching {
                        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = inSample })
                    }.getOrNull()?.let { return it }
                }
            }
        }
        if (entry.artAssetKey.isNotBlank()) {
            decodeFromStream { assets.open("art/${entry.artAssetKey}.webp") }?.let { return it }
        }
        return decodeFromStream { assets.open("art/${entry.visualScene.ifBlank { "prism" }}.webp") }
    }

    private fun updateNotification(state: CommuteUiState, artBitmap: Bitmap? = cachedArtBitmap) {
        if (!state.isPlaying) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIF_ID, buildNotification(state, artBitmap))
    }

    private fun buildNotification(state: CommuteUiState, artBitmap: Bitmap? = null): Notification {
        val entry = state.currentEntry
        val title = if (entry != null) {
            val phonetic = if (currentAccent == "US") entry.phoneticUs.ifBlank { entry.phoneticUk } else entry.phoneticUk
            "${entry.term}  $phonetic"
        } else {
            currentLang.pick("LexiFlow • Tryb Audio", "LexiFlow Audio Commute")
        }
        val subtitle = if (state.playlist.isNotEmpty()) {
            val statusLabel = if (state.isPaused) currentLang.pick("Pauza", "Paused") else state.stage.label(currentLang, currentAccent)
            "$statusLabel • ${state.currentIndex + 1}/${state.playlist.size}"
        } else {
            val varietyPl = if (currentAccent == "US") "amerykańskiego angielskiego" else "brytyjskiego angielskiego"
            val varietyEn = if (currentAccent == "US") "American English" else "British English"
            currentLang.pick("Nauka $varietyPl bez rąk", "Hands-free $varietyEn practice")
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_START_ROUTE, "audio_commute")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_previous),
            currentLang.pick("Poprz.", "Prev"),
            serviceActionIntent(ACTION_PREV, 101)
        ).build()

        val pauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (state.isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause
            ),
            if (state.isPaused) currentLang.pick("Graj", "Play") else currentLang.pick("Pauza", "Pause"),
            serviceActionIntent(ACTION_TOGGLE_PAUSE, 102)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_next),
            currentLang.pick("Nast.", "Next"),
            serviceActionIntent(ACTION_NEXT, 103)
        ).build()

        val knownAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.checkbox_on_background),
            currentLang.pick("Znam", "Known"),
            serviceActionIntent(ACTION_MARK_KNOWN, 106)
        ).build()

        val hardAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_dialog_alert),
            currentLang.pick("Trudne", "Hard"),
            serviceActionIntent(ACTION_MARK_HARD, 107)
        ).build()

        val style = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            style.setMediaSession(token)
        }

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lexiflow)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openAppIntent)
            .setDeleteIntent(serviceActionIntent(ACTION_STOP, 105))
            .setOngoing(state.isPlaying && !state.isPaused)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(style)
            .addAction(prevAction)
            .addAction(pauseAction)
            .addAction(nextAction)
            .addAction(knownAction)
            .addAction(hardAction)

        if (entry != null && artBitmap != null) {
            builder.setLargeIcon(artBitmap)
        }

        return builder.build()
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val i = Intent(this, AudioCommuteService::class.java).apply { this.action = action }
        return if (action == ACTION_STOP) {
            PendingIntent.getBroadcast(
                this,
                requestCode,
                Intent(this, com.engapp.lexiflow.widget.WidgetActionReceiver::class.java).apply {
                    this.action = ACTION_STOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getForegroundService(
                this,
                requestCode,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            currentLang.pick("LexiFlow • Tryb Audio", "LexiFlow Audio Commute"),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            val varietyPl = if (currentAccent == "US") "amerykańskiego angielskiego" else "brytyjskiego angielskiego"
            val varietyEn = if (currentAccent == "US") "American English" else "British English"
            description = currentLang.pick(
                "Sterowanie odsłuchem $varietyPl bez rąk",
                "Hands-free $varietyEn listening controls"
            )
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "lexiflow_commute"
        const val NOTIF_ID = 7001
        const val ACTION_START = "com.engapp.lexiflow.commute.START"
        const val ACTION_TOGGLE_PAUSE = "com.engapp.lexiflow.commute.TOGGLE_PAUSE"
        const val ACTION_NEXT = "com.engapp.lexiflow.commute.NEXT"
        const val ACTION_PREV = "com.engapp.lexiflow.commute.PREV"
        const val ACTION_MARK_KNOWN = "com.engapp.lexiflow.commute.MARK_KNOWN"
        const val ACTION_MARK_HARD = "com.engapp.lexiflow.commute.MARK_HARD"
        const val ACTION_STOP = "com.engapp.lexiflow.commute.STOP"
        private const val WAKELOCK_TIMEOUT_MS = 30 * 60 * 1000L
    }
}

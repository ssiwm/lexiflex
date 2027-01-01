package com.engapp.lexiflow.domain

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

data class ShadowingState(
    val recordingOwnerKey: String? = null,
    val isRecording: Boolean = false,
    val isPlayingUser: Boolean = false,
    val isComparing: Boolean = false,
    val hasRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitude: Float = 0f,
    val errorMessage: String? = null
)

class ShadowingRecorder(
    context: Context,
    private val britishAudioPlayer: BritishAudioPlayer
) {
    private val appContext = context.applicationContext
    private val audioManager by lazy { appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    private val recordingFile by lazy { File(appContext.cacheDir, "shadowing_take.m4a") }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })

    private val lock = Any()
    private val focusLock = Any()
    private val recorderMutex = Mutex()
    private val recorderToken = AtomicLong(0L)
    private val playbackToken = AtomicLong(0L)
    private var mediaRecorder: MediaRecorder? = null
    private var mediaRecorderToken: Long = 0L
    private var userPlayer: MediaPlayer? = null
    private var userPlayerToken: Long = 0L
    private var activePlayDeferred: CompletableDeferred<Unit>? = null
    private var transientFocusRequest: AudioFocusRequest? = null
    private var focusOwnerToken: Long = 0L

    @Volatile
    private var isReleased: Boolean = false
    @Volatile
    private var recordJob: Job? = null
    @Volatile
    private var meterJob: Job? = null
    @Volatile
    private var compareJob: Job? = null
    private val compareToken = AtomicLong(0L)
    @Volatile
    private var recordingStartedAtMs: Long = 0L
    @Volatile
    private var hitMaxDuration: Boolean = false

    private val _state = MutableStateFlow(ShadowingState())
    val state: StateFlow<ShadowingState> = _state.asStateFlow()

    fun startRecording(ownerKey: String, lang: AppLang = AppLang.PL): Boolean {
        stopPlaybackAndCompare()
        britishAudioPlayer.stop()
        recordJob?.cancel()
        val myRecToken = recorderToken.incrementAndGet()
        recordJob = scope.launch {
            recorderMutex.withLock {
                if (!isActive || recorderToken.get() != myRecToken) return@withLock
                stopRecorderInternal(discardShort = false, lang = lang, expectedToken = null)
                if (!isActive || recorderToken.get() != myRecToken) return@withLock
                runCatching { if (recordingFile.exists()) recordingFile.delete() }
                val recFocusToken = playbackToken.incrementAndGet()
                requestTransientAudioFocus(recFocusToken)
                hitMaxDuration = false

                var createdRecorder: MediaRecorder? = null
                val recorder = runCatching {
                    val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        MediaRecorder(appContext)
                    } else {
                        @Suppress("DEPRECATION")
                        MediaRecorder()
                    }
                    createdRecorder = mr
                    mr.apply {
                        setAudioSource(MediaRecorder.AudioSource.MIC)
                        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                        setAudioSamplingRate(44_100)
                        setAudioEncodingBitRate(96_000)
                        setMaxDuration(12_000)
                        setOutputFile(recordingFile.absolutePath)
                        setOnInfoListener { _, what, _ ->
                            if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                                hitMaxDuration = true
                                stopRecording(lang)
                            }
                        }
                        prepare()
                        start()
                    }
                }.getOrElse { err ->
                    runCatching { createdRecorder?.release() }
                    abandonTransientAudioFocus(recFocusToken)
                    if (recorderToken.get() == myRecToken) {
                        _state.update {
                            it.copy(
                                recordingOwnerKey = ownerKey,
                                isRecording = false,
                                hasRecording = false,
                                elapsedMs = 0L,
                                amplitude = 0f,
                                errorMessage = lang.pick(
                                    "Nie udało się nagrać dźwięku: ${err.localizedMessage ?: "błąd mikrofonu"}.",
                                    "Could not start recording: ${err.localizedMessage ?: "mic error"}."
                                )
                            )
                        }
                    }
                    return@withLock
                }

                val stillActive = isActive
                val committed = synchronized(lock) {
                    if (!stillActive || isReleased || recorderToken.get() != myRecToken) {
                        false
                    } else {
                        mediaRecorder = recorder
                        mediaRecorderToken = recFocusToken
                        recordingStartedAtMs = System.currentTimeMillis()
                        _state.value = ShadowingState(
                            recordingOwnerKey = ownerKey,
                            isRecording = true,
                            isPlayingUser = false,
                            isComparing = false,
                            hasRecording = false,
                            elapsedMs = 0L,
                            amplitude = 0f,
                            errorMessage = null
                        )
                        true
                    }
                }
                if (!committed) {
                    runCatching { recorder.stop() }
                    runCatching { recorder.release() }
                    abandonTransientAudioFocus(recFocusToken)
                    return@withLock
                }

                meterJob?.cancel()
                meterJob = scope.launch {
                    while (isActive && recorderToken.get() == myRecToken) {
                        val ampRaw = synchronized(lock) {
                            if (mediaRecorderToken != recFocusToken) -1
                            else runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                        }
                        if (ampRaw < 0) break
                        val amp = sqrt((ampRaw / 32_767.0).coerceIn(0.0, 1.0)).toFloat()
                        val elapsed = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(0L)
                        _state.update { cur ->
                            if (cur.isRecording && recorderToken.get() == myRecToken) {
                                cur.copy(elapsedMs = elapsed, amplitude = amp)
                            } else {
                                cur
                            }
                        }
                        delay(80L)
                    }
                }
            }
        }
        return true
    }

    fun stopRecording(lang: AppLang = AppLang.PL): Boolean {
        val wasRecording = _state.value.isRecording ||
            recordJob?.isActive == true ||
            synchronized(lock) { mediaRecorder != null }
        if (!wasRecording) return false
        val stopToken = recorderToken.incrementAndGet()
        recordJob?.cancel()
        recordJob = null
        meterJob?.cancel()
        meterJob = null
        scope.launch {
            recorderMutex.withLock {
                if (recorderToken.get() != stopToken) return@withLock
                stopRecorderInternal(discardShort = true, lang = lang, expectedToken = stopToken)
            }
        }
        return true
    }

    private fun stopRecorderInternal(discardShort: Boolean, lang: AppLang, expectedToken: Long?): Boolean {
        meterJob?.cancel()
        meterJob = null

        val recorderToStop: MediaRecorder?
        val ownedFocusToken: Long
        synchronized(lock) {
            recorderToStop = mediaRecorder
            ownedFocusToken = mediaRecorderToken
            mediaRecorder = null
            mediaRecorderToken = 0L
        }

        var stoppedCleanly = false
        val reachedMax = hitMaxDuration
        hitMaxDuration = false
        if (recorderToStop != null) {
            stoppedCleanly = runCatching { recorderToStop.stop() }.isSuccess || reachedMax
            runCatching { recorderToStop.release() }
        }
        if (ownedFocusToken != 0L) {
            abandonTransientAudioFocus(ownedFocusToken)
        }

        if (expectedToken != null && recorderToken.get() != expectedToken) {
            return false
        }

        if (!discardShort) {
            _state.update { it.copy(isRecording = false, amplitude = 0f) }
            return false
        }

        val fileOk = stoppedCleanly && recordingFile.exists() && recordingFile.length() >= 512L
        if (!fileOk) {
            runCatching { if (recordingFile.exists()) recordingFile.delete() }
            _state.update {
                it.copy(
                    isRecording = false,
                    hasRecording = false,
                    amplitude = 0f,
                    errorMessage = lang.pick(
                        "Nagranie było zbyt krótkie — mów przez co najmniej pół sekundy.",
                        "Recording was too short — speak for at least half a second."
                    )
                )
            }
            return false
        }

        _state.update {
            it.copy(
                isRecording = false,
                hasRecording = true,
                amplitude = 0f,
                elapsedMs = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(0L),
                errorMessage = null
            )
        }
        return true
    }

    fun playUserRecording(ownerKey: String, lang: AppLang = AppLang.PL) {
        if (!_state.value.hasRecording || _state.value.recordingOwnerKey != ownerKey) {
            _state.update {
                it.copy(errorMessage = lang.pick("Najpierw nagraj swoją próbę.", "Record your take first."))
            }
            return
        }
        stopPlaybackAndCompare()
        britishAudioPlayer.stop()
        val myRecToken = recorderToken.incrementAndGet()

        compareJob = scope.launch {
            try {
                recorderMutex.withLock {
                    if (recorderToken.get() != myRecToken) return@withLock
                    stopRecorderInternal(discardShort = false, lang = lang, expectedToken = myRecToken)
                }
                val exists = withContext(Dispatchers.IO) { recordingFile.exists() && recordingFile.length() >= 512L }
                if (!exists) {
                    _state.update {
                        it.copy(
                            hasRecording = false,
                            errorMessage = lang.pick("Najpierw nagraj swoją próbę.", "Record your take first.")
                        )
                    }
                    return@launch
                }
                if (isActive && recorderToken.get() == myRecToken) {
                    playUserRecordingAndAwait(manageAudioFocus = true)
                }
            } catch (_: CancellationException) {
                // Clean cancellation
            }
        }
    }

    fun compareWithNative(
        ownerKey: String,
        entry: VocabEntryEntity?,
        text: String,
        accent: String,
        speechRate: Float,
        slow: Boolean,
        preferNativeUkMp3: Boolean,
        preferredUkVoiceName: String,
        lang: AppLang = AppLang.PL,
        randomizeUkVoice: Boolean = false
    ) {
        if (!_state.value.hasRecording || _state.value.recordingOwnerKey != ownerKey) {
            _state.update {
                it.copy(errorMessage = lang.pick("Najpierw nagraj swoją próbę.", "Record your take first."))
            }
            return
        }
        stopPlaybackAndCompare()
        britishAudioPlayer.stop()
        val myRecToken = recorderToken.incrementAndGet()
        val myCompareToken = compareToken.incrementAndGet()

        compareJob = scope.launch {
            _state.update { it.copy(isComparing = true, errorMessage = null) }
            try {
                recorderMutex.withLock {
                    if (recorderToken.get() != myRecToken) return@withLock
                    stopRecorderInternal(discardShort = false, lang = lang, expectedToken = myRecToken)
                }
                if (!isActive || recorderToken.get() != myRecToken) return@launch
                britishAudioPlayer.speakAndAwait(
                    entry = entry,
                    text = text,
                    accent = accent,
                    speechRate = speechRate,
                    slow = slow,
                    preferNativeUkMp3 = preferNativeUkMp3,
                    preferredUkVoiceName = preferredUkVoiceName,
                    manageAudioFocus = true,
                    randomizeUkVoice = randomizeUkVoice
                )
                delay(450L)
                if (isActive && recorderToken.get() == myRecToken) {
                    playUserRecordingAndAwait(manageAudioFocus = true)
                }
            } catch (_: CancellationException) {
                // Clean cancellation
            } finally {
                if (compareToken.get() == myCompareToken) {
                    _state.update { it.copy(isComparing = false) }
                }
            }
        }
    }

    private suspend fun playUserRecordingAndAwait(manageAudioFocus: Boolean) {
        val done = CompletableDeferred<Unit>()
        val token = playbackToken.incrementAndGet()
        val started = withContext(Dispatchers.IO) {
            var createdPlayer: MediaPlayer? = null
            var registered = false
            try {
                if (manageAudioFocus) requestTransientAudioFocus(token)
                val player = MediaPlayer()
                createdPlayer = player
                player.apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(recordingFile.absolutePath)
                    setOnCompletionListener { mp ->
                        val ownsRelease = synchronized(lock) {
                            if (userPlayer === mp && userPlayerToken == token) {
                                userPlayer = null
                                userPlayerToken = 0L
                                activePlayDeferred = null
                                true
                            } else {
                                false
                            }
                        }
                        if (ownsRelease) {
                            runCatching { mp.release() }
                            if (manageAudioFocus) abandonTransientAudioFocus(token)
                            _state.update { it.copy(isPlayingUser = false) }
                        }
                        done.complete(Unit)
                    }
                    setOnErrorListener { mp, _, _ ->
                        val ownsRelease = synchronized(lock) {
                            if (userPlayer === mp && userPlayerToken == token) {
                                userPlayer = null
                                userPlayerToken = 0L
                                activePlayDeferred = null
                                true
                            } else {
                                false
                            }
                        }
                        if (ownsRelease) {
                            runCatching { mp.release() }
                            if (manageAudioFocus) abandonTransientAudioFocus(token)
                            _state.update { it.copy(isPlayingUser = false) }
                        }
                        done.complete(Unit)
                        true
                    }
                    prepare()
                }
                val superseded: MediaPlayer?
                val oldDeferred: CompletableDeferred<Unit>?
                val stillActive = currentCoroutineContext().isActive
                val shouldStart = synchronized(lock) {
                    if (!stillActive || isReleased || playbackToken.get() != token) {
                        superseded = player
                        oldDeferred = null
                        false
                    } else {
                        superseded = userPlayer
                        oldDeferred = activePlayDeferred
                        userPlayer = player
                        userPlayerToken = token
                        activePlayDeferred = done
                        registered = true
                        true
                    }
                }
                superseded?.let { mp ->
                    runCatching { mp.stop() }
                    runCatching { mp.release() }
                }
                oldDeferred?.complete(Unit)
                if (!shouldStart) {
                    createdPlayer = null
                    if (manageAudioFocus) abandonTransientAudioFocus(token)
                    done.complete(Unit)
                    return@withContext false
                }
                var failedToStart = false
                val startedSafely = synchronized(lock) {
                    if (userPlayer !== player || userPlayerToken != token || playbackToken.get() != token) {
                        if (userPlayer === player && userPlayerToken == token) {
                            userPlayer = null
                            userPlayerToken = 0L
                            activePlayDeferred = null
                            failedToStart = true
                        }
                        false
                    } else {
                        player.start()
                        true
                    }
                }
                if (!startedSafely) {
                    if (failedToStart) {
                        createdPlayer = null
                        runCatching { player.release() }
                    }
                    if (manageAudioFocus) abandonTransientAudioFocus(token)
                    done.complete(Unit)
                    return@withContext false
                }
                if (playbackToken.get() == token) {
                    _state.update { it.copy(isPlayingUser = true, errorMessage = null) }
                }
                true
            } catch (ce: CancellationException) {
                val ownsRelease = synchronized(lock) {
                    if (!registered) {
                        true
                    } else if (userPlayer === createdPlayer && userPlayerToken == token) {
                        userPlayer = null
                        userPlayerToken = 0L
                        activePlayDeferred = null
                        true
                    } else {
                        false
                    }
                }
                if (ownsRelease) {
                    runCatching { createdPlayer?.release() }
                }
                if (manageAudioFocus) abandonTransientAudioFocus(token)
                if (playbackToken.get() == token) {
                    _state.update { it.copy(isPlayingUser = false) }
                }
                done.complete(Unit)
                throw ce
            } catch (_: Throwable) {
                val ownsRelease = synchronized(lock) {
                    if (!registered) {
                        true
                    } else if (userPlayer === createdPlayer && userPlayerToken == token) {
                        userPlayer = null
                        userPlayerToken = 0L
                        activePlayDeferred = null
                        true
                    } else {
                        false
                    }
                }
                if (ownsRelease) {
                    runCatching { createdPlayer?.release() }
                }
                if (manageAudioFocus) abandonTransientAudioFocus(token)
                if (playbackToken.get() == token) {
                    _state.update { it.copy(isPlayingUser = false) }
                }
                done.complete(Unit)
                false
            }
        }
        if (!started) return
        try {
            withTimeoutOrNull(14_000L) { done.await() }
        } finally {
            if (!done.isCompleted) {
                stopUserPlayerIfTokenMatches(token)
            }
            if (playbackToken.get() == token) {
                _state.update { it.copy(isPlayingUser = false) }
            }
        }
    }

    private fun stopPlaybackAndCompare() {
        val wasComparing = _state.value.isComparing || compareJob?.isActive == true
        compareToken.incrementAndGet()
        compareJob?.cancel()
        compareJob = null
        if (wasComparing) {
            britishAudioPlayer.stop()
        }
        stopUserPlayerOnly()
        _state.update { it.copy(isComparing = false, isPlayingUser = false) }
    }

    private fun stopUserPlayerOnly() {
        playbackToken.incrementAndGet()
        val playerToStop: MediaPlayer?
        val deferredToComplete: CompletableDeferred<Unit>?
        synchronized(lock) {
            playerToStop = userPlayer
            deferredToComplete = activePlayDeferred
            userPlayer = null
            userPlayerToken = 0L
            activePlayDeferred = null
        }
        playerToStop?.let { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        deferredToComplete?.complete(Unit)
        abandonTransientAudioFocus(null)
    }

    private fun stopUserPlayerIfTokenMatches(token: Long) {
        val playerToStop: MediaPlayer?
        val deferredToComplete: CompletableDeferred<Unit>?
        synchronized(lock) {
            if (userPlayerToken != token) return
            playerToStop = userPlayer
            deferredToComplete = activePlayDeferred
            userPlayer = null
            userPlayerToken = 0L
            activePlayDeferred = null
        }
        playerToStop?.let { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        deferredToComplete?.complete(Unit)
        abandonTransientAudioFocus(token)
    }

    private fun requestTransientAudioFocus(ownerToken: Long) {
        val am = audioManager ?: return
        synchronized(focusLock) {
            focusOwnerToken = ownerToken
            if (transientFocusRequest != null) return
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .build()
            runCatching {
                if (am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    transientFocusRequest = req
                }
            }
        }
    }

    private fun abandonTransientAudioFocus(ownerToken: Long? = null) {
        val req = synchronized(focusLock) {
            if (ownerToken != null && focusOwnerToken != ownerToken) return
            val existing = transientFocusRequest
            transientFocusRequest = null
            focusOwnerToken = 0L
            existing
        } ?: return
        runCatching { audioManager?.abandonAudioFocusRequest(req) }
    }

    fun stopAll() {
        val wasRecording = _state.value.isRecording || recordJob?.isActive == true
        val stopToken = recorderToken.incrementAndGet()
        recordJob?.cancel()
        recordJob = null
        stopPlaybackAndCompare()
        meterJob?.cancel()
        meterJob = null
        val keepExistingTake = !wasRecording && _state.value.hasRecording
        _state.update {
            it.copy(
                isRecording = false,
                isPlayingUser = false,
                isComparing = false,
                hasRecording = keepExistingTake,
                amplitude = 0f
            )
        }
        scope.launch {
            recorderMutex.withLock {
                if (recorderToken.get() != stopToken) return@withLock
                val recorderToStop: MediaRecorder?
                val ownedFocusToken: Long
                synchronized(lock) {
                    recorderToStop = mediaRecorder
                    ownedFocusToken = mediaRecorderToken
                    mediaRecorder = null
                    mediaRecorderToken = 0L
                }
                recorderToStop?.let { mr ->
                    runCatching { mr.stop() }
                    runCatching { mr.release() }
                }
                if (ownedFocusToken != 0L) {
                    abandonTransientAudioFocus(ownedFocusToken)
                }
            }
        }
    }

    fun release() {
        recorderToken.incrementAndGet()
        playbackToken.incrementAndGet()
        recordJob?.cancel()
        recordJob = null
        meterJob?.cancel()
        meterJob = null
        compareJob?.cancel()
        compareJob = null
        britishAudioPlayer.stop()

        val recorderToStop: MediaRecorder?
        val playerToStop: MediaPlayer?
        val deferredToComplete: CompletableDeferred<Unit>?
        synchronized(lock) {
            isReleased = true
            recorderToStop = mediaRecorder
            mediaRecorder = null
            mediaRecorderToken = 0L
            playerToStop = userPlayer
            userPlayer = null
            userPlayerToken = 0L
            deferredToComplete = activePlayDeferred
            activePlayDeferred = null
        }
        playerToStop?.let { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        deferredToComplete?.complete(Unit)
        recorderToStop?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        abandonTransientAudioFocus(null)
        scope.cancel()
        runCatching { if (recordingFile.exists()) recordingFile.delete() }
        _state.value = ShadowingState()
    }
}

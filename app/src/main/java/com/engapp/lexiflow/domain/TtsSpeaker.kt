package com.engapp.lexiflow.domain

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class VoiceOption(
    val name: String,
    val label: String,
    val isOffline: Boolean
)

class TtsSpeaker(context: Context) {

    private data class PendingSpeak(
        val text: String,
        val accent: String,
        val speechRate: Float,
        val preferredUkVoiceName: String,
        val manageAudioFocus: Boolean,
        val seq: Long,
        val speakSeq: Long
    )

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _availableUkVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableUkVoices: StateFlow<List<VoiceOption>> = _availableUkVoices.asStateFlow()

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var transientFocusRequest: AudioFocusRequest? = null
    private val activeFocusUtterances = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var tts: TextToSpeech? = null
    private var initStarted = false
    private var initSucceeded = false
    private var initFailed = false
    @Volatile
    private var isShutdown = false
    @Volatile
    private var activeUtteranceId: String? = null
    @Volatile
    private var readySignal: CompletableDeferred<Boolean> = CompletableDeferred()
    @Volatile
    private var pendingSpeak: PendingSpeak? = null
    @Volatile
    private var ukVoiceObjects: List<Voice> = emptyList()
    @Volatile
    private var usVoiceObjects: List<Voice> = emptyList()
    private val ttsLock = Any()
    private val stateLock = Any()
    private val focusLock = Any()
    private val utteranceSeq = AtomicLong(0L)
    private val stopSeq = AtomicLong(0L)
    private val speakSeq = AtomicLong(0L)
    private val queuedSpeakSeq = AtomicLong(0L)
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val ttsExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "LexiFlow-TTS").apply { isDaemon = true }
    }

    private fun ensureInitialized(): TextToSpeech? {
        val signal: CompletableDeferred<Boolean>
        var staleToShutdown: TextToSpeech? = null
        synchronized(ttsLock) {
            if (isShutdown) return null
            tts?.let { existing ->
                if (initSucceeded && _isReady.value) return existing
                if (initStarted) return existing
                // Stale failed engine left behind — clean up and retry
                staleToShutdown = existing
                tts = null
            }
            if (initStarted) return null
            initStarted = true
            initSucceeded = false
            initFailed = false
            signal = readySignal
        }
        staleToShutdown?.let { engine -> runCatching { engine.shutdown() } }

        val created = runCatching {
            TextToSpeech(appContext) { status ->
                val ok = status == TextToSpeech.SUCCESS
                var toFlush: PendingSpeak? = null
                var toShutdown: TextToSpeech? = null
                var failedSignal: CompletableDeferred<Boolean>? = null
                var completeOk = false
                var shouldLoadVoices = false
                synchronized(ttsLock) {
                    if (isShutdown) {
                        toShutdown = tts
                        tts = null
                        initStarted = false
                        initSucceeded = false
                        initFailed = true
                        _isReady.value = false
                        pendingSpeak = null
                        failedSignal = signal
                    } else if (!ok) {
                        toShutdown = tts
                        tts = null
                        initStarted = false
                        initSucceeded = false
                        initFailed = true
                        _isReady.value = false
                        pendingSpeak = null
                        failedSignal = signal
                        if (readySignal === signal) {
                            readySignal = CompletableDeferred()
                        }
                    } else {
                        initSucceeded = true
                        initFailed = false
                        if (tts != null) {
                            attachProgressListenerLocked()
                            _isReady.value = true
                            completeOk = true
                            shouldLoadVoices = true
                            toFlush = pendingSpeak
                            pendingSpeak = null
                        }
                    }
                }
                toShutdown?.let { engine -> runCatching { engine.shutdown() } }
                if (shouldLoadVoices) {
                    runCatching { ttsExecutor.execute { loadVoicesAsync() } }
                }
                if (completeOk) {
                    if (!signal.isCompleted) signal.complete(true)
                    toFlush?.let { dispatchPendingSpeak(it) }
                } else if (failedSignal != null && !failedSignal!!.isCompleted) {
                    failedSignal!!.complete(false)
                }
            }
        }.getOrNull()

        var toFlushAfterAssign: PendingSpeak? = null
        var toShutdownAfterAssign: TextToSpeech? = null
        var signalToComplete: Pair<CompletableDeferred<Boolean>, Boolean>? = null
        var loadVoicesAfterAssign = false

        val result = synchronized(ttsLock) {
            if (isShutdown) {
                toShutdownAfterAssign = created
                pendingSpeak = null
                signalToComplete = signal to false
                return@synchronized null
            }
            if (created == null) {
                initStarted = false
                initSucceeded = false
                initFailed = true
                _isReady.value = false
                pendingSpeak = null
                if (!signal.isCompleted) {
                    if (readySignal === signal) {
                        readySignal = CompletableDeferred()
                    }
                    signalToComplete = signal to false
                }
                return@synchronized null
            }
            // Callback already fired with failure before constructor returned (even if signal.complete hasn't run yet)
            if (!initSucceeded && initFailed) {
                toShutdownAfterAssign = created
                tts = null
                initStarted = false
                _isReady.value = false
                pendingSpeak = null
                return@synchronized null
            }
            tts = created
            if (initSucceeded) {
                attachProgressListenerLocked()
                _isReady.value = true
                signalToComplete = signal to true
                loadVoicesAfterAssign = true
                toFlushAfterAssign = pendingSpeak
                pendingSpeak = null
            }
            created
        }

        toShutdownAfterAssign?.let { engine -> runCatching { engine.shutdown() } }
        if (loadVoicesAfterAssign) {
            runCatching { ttsExecutor.execute { loadVoicesAsync() } }
        }
        signalToComplete?.let { (sig, ok) ->
            if (!sig.isCompleted) sig.complete(ok)
        }
        toFlushAfterAssign?.let { dispatchPendingSpeak(it) }
        return result
    }

    private fun dispatchPendingSpeak(pending: PendingSpeak) {
        if (isShutdown || stopSeq.get() != pending.seq || speakSeq.get() != pending.speakSeq) return
        runCatching {
            ttsExecutor.execute {
                executeSpeakNow(
                    text = pending.text,
                    accent = pending.accent,
                    speechRate = pending.speechRate,
                    preferredUkVoiceName = pending.preferredUkVoiceName,
                    manageAudioFocus = pending.manageAudioFocus,
                    expectedSeq = pending.seq,
                    expectedSpeakSeq = pending.speakSeq
                )
            }
        }
    }

    fun warmUpAsync() {
        if (isShutdown) return
        runCatching {
            ttsExecutor.execute { ensureInitialized() }
        }
    }

    suspend fun awaitReady(timeoutMs: Long = 3_500L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        var retries = 0
        while (!isShutdown) {
            val signal = synchronized(ttsLock) {
                if (isShutdown) return false
                if (_isReady.value && tts != null) return true
                readySignal
            }
            val remaining = deadline - System.currentTimeMillis()
            if (remaining <= 0L) return false
            warmUpAsync()
            val ok = withTimeoutOrNull(remaining) { signal.await() } == true
            if (ok) return true
            val replaced = synchronized(ttsLock) { !isShutdown && readySignal !== signal }
            if (!replaced || retries >= 2) return false
            retries++
            delay(250L)
        }
        return false
    }

    private fun requestTransientAudioFocus(utteranceId: String, clearExisting: Boolean = false) {
        val am = audioManager ?: return
        synchronized(focusLock) {
            if (clearExisting) {
                activeFocusUtterances.clear()
            }
            activeFocusUtterances.add(utteranceId)
            if (transientFocusRequest != null) return
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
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

    private fun releaseTransientAudioFocusIfIdle(utteranceId: String?) {
        synchronized(focusLock) {
            if (utteranceId != null) {
                activeFocusUtterances.remove(utteranceId)
            } else {
                activeFocusUtterances.clear()
            }
            if (activeFocusUtterances.isEmpty()) {
                transientFocusRequest?.let { req ->
                    runCatching { audioManager?.abandonAudioFocusRequest(req) }
                }
                transientFocusRequest = null
            }
        }
    }

    private fun attachProgressListenerLocked() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                utteranceId?.let { inFlight.remove(it)?.complete(Unit) }
                releaseTransientAudioFocusIfIdle(utteranceId)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                utteranceId?.let { inFlight.remove(it)?.complete(Unit) }
                releaseTransientAudioFocusIfIdle(utteranceId)
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                utteranceId?.let { inFlight.remove(it)?.complete(Unit) }
                releaseTransientAudioFocusIfIdle(utteranceId)
            }
            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                utteranceId?.let { inFlight.remove(it)?.complete(Unit) }
                releaseTransientAudioFocusIfIdle(utteranceId)
            }
        })
    }

    private fun loadVoicesAsync() {
        val engine = synchronized(ttsLock) { tts } ?: return
        val all = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        ukVoiceObjects = all.filter { v ->
            val loc = v.locale
            loc.language.equals("en", ignoreCase = true) &&
                (loc.country.equals("GB", ignoreCase = true) || loc.country.equals("UK", ignoreCase = true))
        }.sortedWith(
            compareByDescending<Voice> { !it.isNetworkConnectionRequired }
                .thenByDescending { it.quality }
                .thenBy { it.name }
        )
        usVoiceObjects = all.filter { v ->
            v.locale.language.equals("en", ignoreCase = true) && v.locale.country.equals("US", ignoreCase = true)
        }.sortedWith(
            compareByDescending<Voice> { !it.isNetworkConnectionRequired }
                .thenByDescending { it.quality }
                .thenBy { it.name }
        )

        _availableUkVoices.value = ukVoiceObjects.mapIndexed { idx, v ->
            val mode = if (v.isNetworkConnectionRequired) "Online" else "Offline"
            val qLabel = when {
                v.quality >= Voice.QUALITY_VERY_HIGH -> "HD"
                v.quality >= Voice.QUALITY_HIGH -> "High"
                else -> "Std"
            }
            VoiceOption(
                name = v.name,
                label = "UK Voice ${idx + 1} ($qLabel, $mode)",
                isOffline = !v.isNetworkConnectionRequired
            )
        }
    }

    private fun applyVoice(engine: TextToSpeech, accent: String, preferredUkVoiceName: String): Boolean {
        return when {
            accent.equals("PL", ignoreCase = true) -> {
                val polish = Locale.forLanguageTag("pl-PL")
                val avail = engine.isLanguageAvailable(polish)
                if (avail >= TextToSpeech.LANG_AVAILABLE) {
                    engine.setLanguage(polish)
                    true
                } else {
                    false
                }
            }
            accent.equals("US", ignoreCase = true) -> {
                val chosen = usVoiceObjects.firstOrNull()
                if (chosen != null) {
                    engine.voice = chosen
                } else {
                    val r = engine.setLanguage(Locale.US)
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.language = Locale.ENGLISH
                    }
                }
                true
            }
            else -> {
                val chosen = ukVoiceObjects.firstOrNull { it.name == preferredUkVoiceName }
                    ?: ukVoiceObjects.firstOrNull()
                if (chosen != null) {
                    engine.voice = chosen
                } else {
                    val r = engine.setLanguage(Locale.UK)
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.language = Locale.ENGLISH
                    }
                }
                true
            }
        }
    }

    private fun completeAllInFlightExcept(keepId: String?) {
        val keys = inFlight.keys.toList()
        for (k in keys) {
            if (k != keepId) {
                inFlight.remove(k)?.complete(Unit)
            }
        }
    }

    private fun executeSpeakNow(
        text: String,
        accent: String,
        speechRate: Float,
        preferredUkVoiceName: String,
        manageAudioFocus: Boolean,
        expectedSeq: Long,
        expectedSpeakSeq: Long
    ) {
        if (isShutdown || stopSeq.get() != expectedSeq || speakSeq.get() != expectedSpeakSeq) return
        val needQueue = synchronized(ttsLock) {
            synchronized(stateLock) {
                if (isShutdown || stopSeq.get() != expectedSeq || speakSeq.get() != expectedSpeakSeq) return
                if (tts == null || !_isReady.value || !initSucceeded) {
                    pendingSpeak = PendingSpeak(
                        text = text,
                        accent = accent,
                        speechRate = speechRate,
                        preferredUkVoiceName = preferredUkVoiceName,
                        manageAudioFocus = manageAudioFocus,
                        seq = expectedSeq,
                        speakSeq = expectedSpeakSeq
                    )
                    true
                } else {
                    false
                }
            }
        }
        if (needQueue) {
            ensureInitialized()
            return
        }

        val id = "lexiflow_${utteranceSeq.incrementAndGet()}"
        var queued = false
        try {
            val status = synchronized(ttsLock) {
                val engine = tts ?: return@synchronized TextToSpeech.ERROR
                val proceed = synchronized(stateLock) {
                    if (isShutdown || stopSeq.get() != expectedSeq || speakSeq.get() != expectedSpeakSeq) {
                        false
                    } else {
                        activeUtteranceId = id
                        true
                    }
                }
                if (!proceed) {
                    return@synchronized TextToSpeech.STOPPED
                }
                completeAllInFlightExcept(keepId = id)
                if (manageAudioFocus) {
                    requestTransientAudioFocus(id, clearExisting = true)
                }
                if (!applyVoice(engine, accent, preferredUkVoiceName)) return@synchronized TextToSpeech.ERROR
                engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.4f))
                val stillValid = synchronized(stateLock) {
                    if (isShutdown || stopSeq.get() != expectedSeq || speakSeq.get() != expectedSpeakSeq) {
                        if (activeUtteranceId == id) activeUtteranceId = null
                        false
                    } else {
                        queuedSpeakSeq.incrementAndGet()
                        true
                    }
                }
                if (!stillValid) {
                    return@synchronized TextToSpeech.STOPPED
                }
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            }
            queued = status == TextToSpeech.SUCCESS
        } catch (_: Throwable) {
            queued = false
        } finally {
            if (!queued) {
                synchronized(stateLock) {
                    if (activeUtteranceId == id) activeUtteranceId = null
                }
                if (manageAudioFocus) {
                    releaseTransientAudioFocusIfIdle(id)
                }
            }
        }
    }

    fun speak(
        text: String,
        accent: String = "UK",
        speechRate: Float = 0.95f,
        preferredUkVoiceName: String = "",
        manageAudioFocus: Boolean = true
    ) {
        if (text.isBlank()) return
        val seq: Long
        val mySpeakSeq: Long
        synchronized(stateLock) {
            if (isShutdown) return
            seq = stopSeq.get()
            mySpeakSeq = speakSeq.incrementAndGet()
        }
        runCatching {
            ttsExecutor.execute {
                executeSpeakNow(text, accent, speechRate, preferredUkVoiceName, manageAudioFocus, seq, mySpeakSeq)
            }
        }
    }

    suspend fun speakAndAwait(
        text: String,
        accent: String = "UK",
        speechRate: Float = 0.95f,
        preferredUkVoiceName: String = "",
        timeoutMs: Long = 0L,
        manageAudioFocus: Boolean = true
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        val effectiveTimeoutMs = if (timeoutMs > 0L) {
            timeoutMs
        } else {
            ((clean.length * 110L) / speechRate.coerceIn(0.6f, 1.4f)).toLong().coerceIn(16_000L, 120_000L)
        }
        val seq: Long
        val mySpeakSeq: Long
        synchronized(stateLock) {
            if (isShutdown) return
            seq = stopSeq.get()
            mySpeakSeq = speakSeq.incrementAndGet()
            pendingSpeak = null
        }
        val ready = awaitReady(timeoutMs = 3_500L)
        if (!ready || isShutdown || stopSeq.get() != seq || speakSeq.get() != mySpeakSeq) {
            if (!ready && !isShutdown && stopSeq.get() == seq && speakSeq.get() == mySpeakSeq) {
                delay((clean.length * 45L).coerceIn(900L, 3_500L))
            }
            return
        }

        val id = "lexiflow_await_${utteranceSeq.incrementAndGet()}"
        val deferred = CompletableDeferred<Unit>()
        var voiceReady = false
        var stoppedBeforeStart = false
        val queuedFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        val myQueuedSeq = AtomicLong(-1L)

        try {
            withContext(Dispatchers.IO) {
                try {
                    synchronized(ttsLock) {
                        val engine = tts
                        val proceed = synchronized(stateLock) {
                            if (engine == null || isShutdown || stopSeq.get() != seq || speakSeq.get() != mySpeakSeq) {
                                false
                            } else {
                                activeUtteranceId = id
                                true
                            }
                        }
                        if (!proceed) {
                            stoppedBeforeStart = true
                            return@synchronized
                        }
                        completeAllInFlightExcept(keepId = null)
                        inFlight[id] = deferred
                        if (manageAudioFocus) requestTransientAudioFocus(id, clearExisting = true)
                        voiceReady = applyVoice(engine!!, accent, preferredUkVoiceName)
                        if (!voiceReady) return@synchronized
                        engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.4f))
                        val nextQueuedSeq = synchronized(stateLock) {
                            if (isShutdown || stopSeq.get() != seq || speakSeq.get() != mySpeakSeq) {
                                if (activeUtteranceId == id) activeUtteranceId = null
                                -1L
                            } else {
                                queuedSpeakSeq.incrementAndGet()
                            }
                        }
                        if (nextQueuedSeq < 0L) {
                            inFlight.remove(id)
                            stoppedBeforeStart = true
                            return@synchronized
                        }
                        myQueuedSeq.set(nextQueuedSeq)
                        if (engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS) {
                            queuedFlag.set(true)
                        }
                    }
                } catch (_: Throwable) {
                    // queuedFlag remains false
                }
            }

            if (stoppedBeforeStart || !voiceReady) return
            if (!queuedFlag.get()) {
                if (stopSeq.get() == seq && speakSeq.get() == mySpeakSeq) {
                    delay((clean.length * 45L).coerceIn(900L, 3_500L))
                }
                return
            }
            withTimeoutOrNull(effectiveTimeoutMs) { deferred.await() }
        } finally {
            val wasIncomplete = !deferred.isCompleted
            inFlight.remove(id)
            if (wasIncomplete) {
                val stopQueuedCheck = synchronized(stateLock) {
                    val isStillActive = activeUtteranceId == id
                    if (isStillActive) activeUtteranceId = null
                    if (isStillActive && queuedFlag.get()) myQueuedSeq.get() else -1L
                }
                if (stopQueuedCheck >= 0L) {
                    runCatching {
                        ttsExecutor.execute {
                            synchronized(ttsLock) {
                                val shouldStop = synchronized(stateLock) {
                                    activeUtteranceId == null && queuedSpeakSeq.get() == stopQueuedCheck
                                }
                                if (shouldStop) {
                                    runCatching { tts?.stop() }
                                }
                            }
                        }
                    }
                }
            } else {
                synchronized(stateLock) {
                    if (activeUtteranceId == id) activeUtteranceId = null
                }
            }
            if (manageAudioFocus) releaseTransientAudioFocusIfIdle(id)
        }
    }

    fun speakSlowUk(
        text: String,
        preferredUkVoiceName: String = "",
        manageAudioFocus: Boolean = true
    ) {
        speak(
            text = text,
            accent = "UK",
            speechRate = 0.72f,
            preferredUkVoiceName = preferredUkVoiceName,
            manageAudioFocus = manageAudioFocus
        )
    }

    fun stop() {
        val myStop: Long
        val myQueued: Long
        synchronized(stateLock) {
            myStop = stopSeq.incrementAndGet()
            speakSeq.incrementAndGet()
            myQueued = queuedSpeakSeq.get()
            pendingSpeak = null
            activeUtteranceId = null
        }
        completeAllInFlightExcept(keepId = null)
        releaseTransientAudioFocusIfIdle(null)
        runCatching {
            ttsExecutor.execute {
                synchronized(ttsLock) {
                    val shouldStop = synchronized(stateLock) {
                        activeUtteranceId == null && stopSeq.get() == myStop && queuedSpeakSeq.get() == myQueued
                    }
                    if (shouldStop) {
                        runCatching { tts?.stop() }
                    }
                }
            }
        }
    }

    fun shutdown() {
        val signalToFail: CompletableDeferred<Boolean>
        synchronized(ttsLock) {
            synchronized(stateLock) {
                isShutdown = true
                stopSeq.incrementAndGet()
                speakSeq.incrementAndGet()
                pendingSpeak = null
                activeUtteranceId = null
            }
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            initStarted = false
            initSucceeded = false
            _isReady.value = false
            signalToFail = readySignal
        }
        completeAllInFlightExcept(keepId = null)
        releaseTransientAudioFocusIfIdle(null)
        runCatching { ttsExecutor.shutdownNow() }
        if (!signalToFail.isCompleted) {
            signalToFail.complete(false)
        }
    }
}

package com.engapp.lexiflow.domain

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.engapp.lexiflow.ui.i18n.AppLang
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

enum class VoiceGender {
    FEMALE,
    MALE,
    UNKNOWN
}

data class VoiceOption(
    val name: String,
    val label: String,
    val isOffline: Boolean,
    val qualityLabel: String = "Std",
    val gender: VoiceGender = VoiceGender.UNKNOWN,
    val accent: String = "UK",
    val displayName: String = label
) {
    fun subtitle(lang: AppLang): String {
        val mode = if (isOffline) "Offline" else "Online"
        val qLocalized = when (qualityLabel) {
            "High" -> lang.pick("Wysoka", "High")
            "Std" -> lang.pick("Standard", "Std")
            else -> qualityLabel
        }
        val genderSuffix = when (gender) {
            VoiceGender.FEMALE -> lang.pick(" · żeński", " · female")
            VoiceGender.MALE -> lang.pick(" · męski", " · male")
            VoiceGender.UNKNOWN -> ""
        }
        return "$qLocalized · $mode$genderSuffix"
    }

    fun localizedDisplayName(lang: AppLang): String {
        if (lang != AppLang.PL) return displayName
        return displayName
            .replace("UK Voice ", "Głos UK ")
            .replace("US Voice ", "Głos US ")
            .replace("PL Voice ", "Głos PL ")
    }
}

object VoiceMetadataFormatter {
    private data class KnownVoice(val displayName: String, val gender: VoiceGender)

    private val knownGoogleVoices: Map<String, KnownVoice> = mapOf(
        // British English (en-GB)
        "en-gb-x-gba" to KnownVoice("Emma", VoiceGender.FEMALE),
        "en-gb-x-gbc" to KnownVoice("Charlotte", VoiceGender.FEMALE),
        "en-gb-x-gbg" to KnownVoice("Sophie", VoiceGender.FEMALE),
        "en-gb-x-fis" to KnownVoice("Alice", VoiceGender.FEMALE),
        "en-gb-x-gbb" to KnownVoice("Oliver", VoiceGender.MALE),
        "en-gb-x-gbd" to KnownVoice("Arthur", VoiceGender.MALE),
        "en-gb-x-rjs" to KnownVoice("Harry", VoiceGender.MALE),
        // American English (en-US)
        "en-us-x-sfg" to KnownVoice("Maya", VoiceGender.FEMALE),
        "en-us-x-tpc" to KnownVoice("Clara", VoiceGender.FEMALE),
        "en-us-x-iob" to KnownVoice("Ava", VoiceGender.FEMALE),
        "en-us-x-iom" to KnownVoice("Grace", VoiceGender.FEMALE),
        "en-us-x-tpd" to KnownVoice("Liam", VoiceGender.MALE),
        "en-us-x-iol" to KnownVoice("Noah", VoiceGender.MALE),
        "en-us-x-tpf" to KnownVoice("Ethan", VoiceGender.MALE),
        "en-us-x-iog" to KnownVoice("Lucas", VoiceGender.MALE),
        // Polish (pl-PL)
        "pl-pl-x-oda" to KnownVoice("Anna", VoiceGender.FEMALE),
        "pl-pl-x-zfg" to KnownVoice("Kasia", VoiceGender.FEMALE),
        "pl-pl-x-jmk" to KnownVoice("Marta", VoiceGender.FEMALE),
        "pl-pl-x-bmg" to KnownVoice("Piotr", VoiceGender.MALE),
        "pl-pl-x-afb" to KnownVoice("Marek", VoiceGender.MALE)
    )

    fun describeVoice(
        rawName: String,
        quality: Int,
        isNetworkRequired: Boolean,
        accent: String,
        index: Int
    ): VoiceOption {
        val norm = rawName.trim().lowercase(Locale.ROOT)
        val normAccent = accent.uppercase(Locale.ROOT)
        val mode = if (isNetworkRequired) "Online" else "Offline"
        val qLabel = when {
            quality >= Voice.QUALITY_VERY_HIGH -> "HD"
            quality >= Voice.QUALITY_HIGH -> "High"
            else -> "Std"
        }
        val baseId = norm
            .removeSuffix("-local")
            .removeSuffix("-network")
        val known = knownGoogleVoices[baseId]
            ?: knownGoogleVoices.entries.firstOrNull { baseId.startsWith(it.key) }?.value

        val gender = known?.gender ?: detectGenderHeuristic(norm)
        val genderBadge = when (gender) {
            VoiceGender.FEMALE -> "♀"
            VoiceGender.MALE -> "♂"
            VoiceGender.UNKNOWN -> ""
        }
        val fallbackPrefix = when (normAccent) {
            "US" -> "US Voice"
            "PL" -> "PL Voice"
            else -> "UK Voice"
        }
        val friendlyName = known?.displayName ?: "$fallbackPrefix ${index + 1}"
        val displayName = if (genderBadge.isNotEmpty()) "$genderBadge $friendlyName" else friendlyName
        val label = "$displayName ($qLabel, $mode)"
        return VoiceOption(
            name = rawName,
            label = label,
            isOffline = !isNetworkRequired,
            qualityLabel = qLabel,
            gender = gender,
            accent = normAccent,
            displayName = displayName
        )
    }

    private fun detectGenderHeuristic(lowerName: String): VoiceGender {
        return when {
            Regex("(^|[-_])(female|woman|fem|f[0-9]*)([-_]|$)").containsMatchIn(lowerName) -> VoiceGender.FEMALE
            Regex("(^|[-_])(male|man|m[0-9]*)([-_]|$)").containsMatchIn(lowerName) -> VoiceGender.MALE
            lowerName.contains("female") || lowerName.contains("woman") -> VoiceGender.FEMALE
            lowerName.contains("male") && !lowerName.contains("female") -> VoiceGender.MALE
            else -> VoiceGender.UNKNOWN
        }
    }

    fun formatEngineLabel(enginePackage: String?): String = formatEngineLabel(enginePackage, AppLang.EN)

    fun formatEngineLabel(enginePackage: String?, lang: AppLang): String {
        val pkg = enginePackage?.trim().orEmpty()
        val fallback = lang.pick("Systemowy TTS", "System TTS")
        if (pkg.isEmpty()) return fallback
        val low = pkg.lowercase(Locale.ROOT)
        return when {
            low == "com.google.android.tts" || low.contains("google") -> "Google Speech"
            low == "com.samsung.smt" || low.contains("samsung") -> "Samsung TTS"
            low.startsWith("com.svox.") -> "SVOX"
            low.contains("pico") -> "Pico TTS"
            low.contains("espeak") -> "eSpeak"
            low.contains("rhvoice") -> "RHVoice"
            low.contains("sherpa") -> "Sherpa ONNX"
            else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }.ifBlank { fallback }
        }
    }

    fun isSamsungEngine(enginePackage: String?): Boolean {
        val low = enginePackage?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return low == "com.samsung.smt" || low.contains("samsung")
    }
}

class TtsSpeaker(context: Context) {

    private data class PendingSpeak(
        val text: String,
        val accent: String,
        val speechRate: Float,
        val preferredUkVoiceName: String,
        val randomizeUkVoice: Boolean,
        val manageAudioFocus: Boolean,
        val seq: Long,
        val speakSeq: Long,
        val onVoiceResolved: ((String) -> Unit)? = null
    )

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _availableUkVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableUkVoices: StateFlow<List<VoiceOption>> = _availableUkVoices.asStateFlow()

    private val _availableUsVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableUsVoices: StateFlow<List<VoiceOption>> = _availableUsVoices.asStateFlow()

    private val _availablePlVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availablePlVoices: StateFlow<List<VoiceOption>> = _availablePlVoices.asStateFlow()

    private val _activeEnginePackage = MutableStateFlow("")
    val activeEnginePackage: StateFlow<String> = _activeEnginePackage.asStateFlow()

    private val _activeEngineLabel = MutableStateFlow("System TTS")
    val activeEngineLabel: StateFlow<String> = _activeEngineLabel.asStateFlow()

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
    @Volatile
    private var plVoiceObjects: List<Voice> = emptyList()
    @Volatile
    private var lastRandomizedUkVoice: String = ""
    @Volatile
    private var lastResolvedUkVoiceLabel: String = ""
    @Volatile
    private var boundEnginePackage: String = ""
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
                            completeOk = true
                            shouldLoadVoices = true
                            toFlush = pendingSpeak
                            pendingSpeak = null
                        }
                    }
                }
                toShutdown?.let { engine -> runCatching { engine.shutdown() } }
                if (shouldLoadVoices) {
                    runCatching {
                        ttsExecutor.execute {
                            try {
                                loadVoicesAsync()
                            } finally {
                                val markReady = synchronized(ttsLock) {
                                    !isShutdown && tts != null && initSucceeded
                                }
                                if (markReady) _isReady.value = true
                                if (!signal.isCompleted) signal.complete(markReady)
                                if (markReady) toFlush?.let { dispatchPendingSpeak(it) }
                            }
                        }
                    }.onFailure {
                        val markReady = synchronized(ttsLock) {
                            !isShutdown && tts != null && initSucceeded
                        }
                        if (markReady) _isReady.value = true
                        if (!signal.isCompleted) signal.complete(markReady)
                        if (markReady) toFlush?.let { dispatchPendingSpeak(it) }
                    }
                } else {
                    failedSignal?.takeIf { !it.isCompleted }?.complete(false)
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
                loadVoicesAfterAssign = true
                toFlushAfterAssign = pendingSpeak
                pendingSpeak = null
            }
            created
        }

        toShutdownAfterAssign?.let { engine -> runCatching { engine.shutdown() } }
        if (loadVoicesAfterAssign) {
            runCatching {
                ttsExecutor.execute {
                    try {
                        loadVoicesAsync()
                    } finally {
                        val markReady = synchronized(ttsLock) {
                            !isShutdown && tts === created && initSucceeded
                        }
                        if (markReady) _isReady.value = true
                        if (!signal.isCompleted) signal.complete(markReady)
                        if (markReady) toFlushAfterAssign?.let { dispatchPendingSpeak(it) }
                    }
                }
            }.onFailure {
                val markReady = synchronized(ttsLock) {
                    !isShutdown && tts === created && initSucceeded
                }
                if (markReady) _isReady.value = true
                if (!signal.isCompleted) signal.complete(markReady)
                if (markReady) toFlushAfterAssign?.let { dispatchPendingSpeak(it) }
            }
        } else {
            signalToComplete?.let { (sig, ok) ->
                if (!sig.isCompleted) sig.complete(ok)
            }
            toFlushAfterAssign?.let { dispatchPendingSpeak(it) }
        }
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
                    randomizeUkVoice = pending.randomizeUkVoice,
                    manageAudioFocus = pending.manageAudioFocus,
                    expectedSeq = pending.seq,
                    expectedSpeakSeq = pending.speakSeq,
                    onVoiceResolved = pending.onVoiceResolved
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

    fun refreshVoices() {
        if (isShutdown) return
        runCatching {
            ttsExecutor.execute {
                val existing = synchronized(ttsLock) { tts }
                val currentDefault = existing?.let { runCatching { it.defaultEngine.orEmpty() }.getOrDefault("") }.orEmpty()
                val needsRebind = existing != null &&
                    boundEnginePackage.isNotEmpty() &&
                    currentDefault.isNotEmpty() &&
                    currentDefault != boundEnginePackage
                if (needsRebind) {
                    val (stale, oldSignal) = synchronized(ttsLock) {
                        val s = tts
                        val prevSig = readySignal
                        tts = null
                        initStarted = false
                        initSucceeded = false
                        initFailed = false
                        _isReady.value = false
                        boundEnginePackage = ""
                        readySignal = CompletableDeferred()
                        synchronized(stateLock) {
                            stopSeq.incrementAndGet()
                            speakSeq.incrementAndGet()
                            pendingSpeak = null
                            activeUtteranceId = null
                        }
                        s to prevSig
                    }
                    if (!oldSignal.isCompleted) oldSignal.complete(false)
                    completeAllInFlightExcept(null)
                    releaseTransientAudioFocusIfIdle(null)
                    stale?.let { runCatching { it.shutdown() } }
                    ensureInitialized()
                } else {
                    ensureInitialized()
                    loadVoicesAsync()
                }
            }
        }
    }

    fun pickNextUkVoiceName(excludeName: String? = null): String {
        val candidates = ukVoiceObjects.filter { !it.isNetworkConnectionRequired }
            .ifEmpty { ukVoiceObjects }
        if (candidates.isEmpty()) return ""
        if (candidates.size == 1) {
            val only = candidates.first().name
            lastRandomizedUkVoice = only
            return only
        }
        val filtered = if (!excludeName.isNullOrBlank()) {
            candidates.filter { it.name != excludeName }.ifEmpty { candidates }
        } else {
            candidates
        }
        val chosen = filtered.random()
        lastRandomizedUkVoice = chosen.name
        return chosen.name
    }

    fun describeResolvedVoice(
        accent: String,
        preferredVoiceName: String,
        randomizeUkVoice: Boolean
    ): String {
        val normAccent = accent.uppercase(Locale.ROOT)
        val enginePrefix = _activeEngineLabel.value.ifBlank { "TTS" }
        return when (normAccent) {
            "US" -> {
                val opt = _availableUsVoices.value.firstOrNull { it.name == preferredVoiceName }
                    ?: _availableUsVoices.value.firstOrNull()
                if (opt != null) "US TTS · ${opt.label}" else "US TTS · $enginePrefix"
            }
            "PL" -> {
                val opt = _availablePlVoices.value.firstOrNull { it.name == preferredVoiceName }
                    ?: _availablePlVoices.value.firstOrNull()
                if (opt != null) "PL TTS · ${opt.label}" else "PL TTS · $enginePrefix"
            }
            else -> {
                val resolvedName = if (randomizeUkVoice && preferredVoiceName.isBlank()) {
                    lastRandomizedUkVoice
                } else {
                    preferredVoiceName
                }
                val opt = _availableUkVoices.value.firstOrNull { it.name == resolvedName }
                    ?: _availableUkVoices.value.firstOrNull()
                when {
                    opt != null -> "UK TTS · ${opt.label}"
                    lastResolvedUkVoiceLabel.isNotBlank() -> "UK TTS · $lastResolvedUkVoiceLabel"
                    else -> "UK TTS · $enginePrefix"
                }
            }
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
        val pkg = runCatching { engine.defaultEngine.orEmpty() }.getOrDefault("")
        if (boundEnginePackage.isEmpty() && pkg.isNotEmpty()) {
            boundEnginePackage = pkg
        }
        _activeEnginePackage.value = pkg
        _activeEngineLabel.value = VoiceMetadataFormatter.formatEngineLabel(pkg)

        val voiceSort = compareByDescending<Voice> { !it.isNetworkConnectionRequired }
            .thenByDescending { it.quality }
            .thenBy { it.name }
        val all = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val sortedUk = all.filter { v ->
            val loc = v.locale
            loc.language.equals("en", ignoreCase = true) &&
                (loc.country.equals("GB", ignoreCase = true) || loc.country.equals("UK", ignoreCase = true))
        }.sortedWith(voiceSort)
        val sortedUs = all.filter { v ->
            v.locale.language.equals("en", ignoreCase = true) && v.locale.country.equals("US", ignoreCase = true)
        }.sortedWith(voiceSort)
        val sortedPl = all.filter { v ->
            v.locale.language.equals("pl", ignoreCase = true)
        }.sortedWith(voiceSort)

        // Publish metadata StateFlows BEFORE voice object arrays so concurrent readers
        // never see a Voice object whose label is missing from _available*Voices.
        _availableUkVoices.value = sortedUk.mapIndexed { idx, v ->
            VoiceMetadataFormatter.describeVoice(v.name, v.quality, v.isNetworkConnectionRequired, "UK", idx)
        }
        _availableUsVoices.value = sortedUs.mapIndexed { idx, v ->
            VoiceMetadataFormatter.describeVoice(v.name, v.quality, v.isNetworkConnectionRequired, "US", idx)
        }
        _availablePlVoices.value = sortedPl.mapIndexed { idx, v ->
            VoiceMetadataFormatter.describeVoice(v.name, v.quality, v.isNetworkConnectionRequired, "PL", idx)
        }

        if (sortedUk.isEmpty()) {
            lastResolvedUkVoiceLabel = ""
            lastRandomizedUkVoice = ""
        }

        ukVoiceObjects = sortedUk
        usVoiceObjects = sortedUs
        plVoiceObjects = sortedPl
    }

    private fun applyVoice(
        engine: TextToSpeech,
        accent: String,
        preferredVoiceName: String,
        randomizeUkVoice: Boolean = false
    ): String? {
        val enginePrefix = _activeEngineLabel.value.ifBlank { "TTS" }
        return when {
            accent.equals("PL", ignoreCase = true) -> {
                val chosen = plVoiceObjects.firstOrNull { it.name == preferredVoiceName }
                    ?: plVoiceObjects.firstOrNull()
                if (chosen != null && runCatching { engine.setVoice(chosen) == TextToSpeech.SUCCESS }.getOrDefault(false)) {
                    val label = _availablePlVoices.value.firstOrNull { it.name == chosen.name }?.label ?: enginePrefix
                    "PL TTS · $label"
                } else {
                    val polish = Locale.forLanguageTag("pl-PL")
                    val avail = runCatching { engine.isLanguageAvailable(polish) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    if (avail >= TextToSpeech.LANG_AVAILABLE) {
                        runCatching { engine.setLanguage(polish) }
                        "PL TTS · $enginePrefix"
                    } else {
                        null
                    }
                }
            }
            accent.equals("US", ignoreCase = true) -> {
                val chosen = usVoiceObjects.firstOrNull { it.name == preferredVoiceName }
                    ?: usVoiceObjects.firstOrNull()
                if (chosen != null && runCatching { engine.setVoice(chosen) == TextToSpeech.SUCCESS }.getOrDefault(false)) {
                    val label = _availableUsVoices.value.firstOrNull { it.name == chosen.name }?.label ?: enginePrefix
                    "US TTS · $label"
                } else {
                    val r = runCatching { engine.setLanguage(Locale.US) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        runCatching { engine.language = Locale.ENGLISH }
                    }
                    "US TTS · $enginePrefix"
                }
            }
            else -> {
                val chosen = if (randomizeUkVoice && preferredVoiceName.isBlank() && ukVoiceObjects.isNotEmpty()) {
                    val nextName = pickNextUkVoiceName(lastRandomizedUkVoice)
                    ukVoiceObjects.firstOrNull { it.name == nextName } ?: ukVoiceObjects.firstOrNull()
                } else {
                    ukVoiceObjects.firstOrNull { it.name == preferredVoiceName }
                        ?: ukVoiceObjects.firstOrNull()
                }
                if (chosen != null && runCatching { engine.setVoice(chosen) == TextToSpeech.SUCCESS }.getOrDefault(false)) {
                    val resolvedLabel = _availableUkVoices.value
                        .firstOrNull { it.name == chosen.name }?.label.orEmpty()
                    lastResolvedUkVoiceLabel = resolvedLabel
                    if (resolvedLabel.isNotBlank()) "UK TTS · $resolvedLabel" else "UK TTS · $enginePrefix"
                } else {
                    lastResolvedUkVoiceLabel = ""
                    val r = runCatching { engine.setLanguage(Locale.UK) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        runCatching { engine.language = Locale.ENGLISH }
                    }
                    "UK TTS · $enginePrefix"
                }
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
        randomizeUkVoice: Boolean,
        manageAudioFocus: Boolean,
        expectedSeq: Long,
        expectedSpeakSeq: Long,
        onVoiceResolved: ((String) -> Unit)? = null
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
                        randomizeUkVoice = randomizeUkVoice,
                        manageAudioFocus = manageAudioFocus,
                        seq = expectedSeq,
                        speakSeq = expectedSpeakSeq,
                        onVoiceResolved = onVoiceResolved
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
                val resolvedLabel = applyVoice(engine, accent, preferredUkVoiceName, randomizeUkVoice)
                    ?: return@synchronized TextToSpeech.ERROR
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
                val speakStatus = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
                if (speakStatus == TextToSpeech.SUCCESS) {
                    onVoiceResolved?.invoke(resolvedLabel)
                }
                speakStatus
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
        manageAudioFocus: Boolean = true,
        randomizeUkVoice: Boolean = false,
        onVoiceResolved: ((String) -> Unit)? = null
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
                executeSpeakNow(text, accent, speechRate, preferredUkVoiceName, randomizeUkVoice, manageAudioFocus, seq, mySpeakSeq, onVoiceResolved)
            }
        }
    }

    suspend fun speakAndAwait(
        text: String,
        accent: String = "UK",
        speechRate: Float = 0.95f,
        preferredUkVoiceName: String = "",
        timeoutMs: Long = 0L,
        manageAudioFocus: Boolean = true,
        randomizeUkVoice: Boolean = false,
        onVoiceResolved: ((String) -> Unit)? = null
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
                        val activeEngine = engine ?: run {
                            stoppedBeforeStart = true
                            return@synchronized
                        }
                        completeAllInFlightExcept(keepId = null)
                        inFlight[id] = deferred
                        if (manageAudioFocus) requestTransientAudioFocus(id, clearExisting = true)
                        val resolvedLabel = applyVoice(activeEngine, accent, preferredUkVoiceName, randomizeUkVoice)
                        voiceReady = resolvedLabel != null
                        if (resolvedLabel == null) return@synchronized
                        activeEngine.setSpeechRate(speechRate.coerceIn(0.6f, 1.4f))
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
                        if (activeEngine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS) {
                            queuedFlag.set(true)
                            onVoiceResolved?.invoke(resolvedLabel)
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
        manageAudioFocus: Boolean = true,
        randomizeUkVoice: Boolean = false,
        onVoiceResolved: ((String) -> Unit)? = null
    ) {
        speak(
            text = text,
            accent = "UK",
            speechRate = 0.72f,
            preferredUkVoiceName = preferredUkVoiceName,
            manageAudioFocus = manageAudioFocus,
            randomizeUkVoice = randomizeUkVoice,
            onVoiceResolved = onVoiceResolved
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

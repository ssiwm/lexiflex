package com.engapp.lexiflow.commute

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.TrackWordCrossRef
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.domain.BritishAudioPlayer
import com.engapp.lexiflow.domain.LexiRepository
import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.domain.TtsSpeaker
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

enum class CommutePlaylistMode(val label: String) {
    TO_LEARN("To Learn (SRS)"),
    HARDEST_LEECHES("Hardest & Leeches"),
    BY_TRACK("By Track"),
    BAND_1("Band 1 Top 100"),
    IDIOMS_PHRASALS("Idioms & Phrasals"),
    ALL_SHUFFLE("All Shuffle");

    fun label(lang: AppLang): String = when (this) {
        TO_LEARN -> lang.pick("Do nauki (SRS)", "To Learn (SRS)")
        HARDEST_LEECHES -> lang.pick("Najtrudniejsze", "Hardest & Leeches")
        BY_TRACK -> lang.pick("Ścieżka", "By Track")
        BAND_1 -> lang.pick("Pasmo 1 Top 100", "Band 1 Top 100")
        IDIOMS_PHRASALS -> lang.pick("Idiomy i Phrasale", "Idioms & Phrasals")
        ALL_SHUFFLE -> lang.pick("Wszystkie (losowo)", "All Shuffle")
    }
}

enum class CommuteStage(val label: String) {
    IDLE("Ready"),
    SPEAKING_TERM("Listening (UK)"),
    RECALL_PAUSE("Recall in your head..."),
    SPEAKING_MEANING("Meaning & Nuance"),
    SPEAKING_EXAMPLE("Context Sentence"),
    TRANSITION("Next word...");

    fun label(lang: AppLang, accent: String = "UK"): String = when (this) {
        IDLE -> lang.pick("Gotowy", "Ready")
        SPEAKING_TERM -> {
            val tag = if (accent.equals("US", ignoreCase = true)) "US" else "UK"
            lang.pick("Odsłuch ($tag)", "Listening ($tag)")
        }
        RECALL_PAUSE -> lang.pick("Przypomnij sobie...", "Recall in your head...")
        SPEAKING_MEANING -> lang.pick("Znaczenie i niuans", "Meaning & Nuance")
        SPEAKING_EXAMPLE -> lang.pick("Zdanie w kontekście", "Context Sentence")
        TRANSITION -> lang.pick("Następne słowo...", "Next word...")
    }
}

data class CommuteConfig(
    val playlistMode: CommutePlaylistMode = CommutePlaylistMode.TO_LEARN,
    val selectedTrackId: String? = null,
    val recallPauseSec: Int = 3,
    val speechRate: Float = 0.95f,
    val speakPolish: Boolean = true,
    val speakExample: Boolean = true,
    val repeatTermTwice: Boolean = true,
    val hideMeaningDuringRecall: Boolean = true,
    val sleepTimerMinutes: Int = 0
)

data class CommuteUiState(
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isTransientFocusPause: Boolean = false,
    val config: CommuteConfig = CommuteConfig(),
    val playlist: List<VocabEntryEntity> = emptyList(),
    val currentIndex: Int = 0,
    val stage: CommuteStage = CommuteStage.IDLE,
    val pauseRemainingMs: Long = 0L,
    val pauseTotalMs: Long = 3_000L,
    val spokenTextPreview: String = "",
    val completedCount: Int = 0,
    val sleepTimerRemainingMs: Long = 0L,
    val lastActionBadge: String = ""
) {
    val currentEntry: VocabEntryEntity?
        get() = playlist.getOrNull(currentIndex)
    val holdsAudioSession: Boolean
        get() = isPlaying && (!isPaused || isTransientFocusPause)
}

class CommuteSessionManager(
    private val context: Context,
    private val repository: LexiRepository,
    private val britishAudioPlayer: BritishAudioPlayer,
    private val ttsSpeaker: TtsSpeaker
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, _ -> })
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var pausedByTransientFocus: Boolean = false

    private val _state = MutableStateFlow(CommuteUiState())
    val state: StateFlow<CommuteUiState> = _state.asStateFlow()

    private var playbackJob: Job? = null
    private var startJob: Job? = null
    private var sleepTimerJob: Job? = null
    private val loadSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private var lastCommuteUkVoice: String = ""

    var onNotificationUpdate: ((CommuteUiState) -> Unit)? = null
    var onSessionStarting: (() -> Unit)? = null

    suspend fun ensurePlaylistLoaded() {
        if (_state.value.playlist.isEmpty()) {
            loadPlaylistInternal(
                mode = _state.value.config.playlistMode,
                trackId = _state.value.config.selectedTrackId,
                cancelStartJob = false
            )
        }
    }

    suspend fun loadPlaylist(mode: CommutePlaylistMode, trackId: String? = _state.value.config.selectedTrackId) {
        loadPlaylistInternal(mode = mode, trackId = trackId, cancelStartJob = true)
    }

    private suspend fun loadPlaylistInternal(
        mode: CommutePlaylistMode,
        trackId: String?,
        cancelStartJob: Boolean
    ) {
        val mySeq = loadSeq.incrementAndGet()
        val wasPlaying = _state.value.isPlaying && !_state.value.isPaused
        val hadPendingStart = startJob?.isActive == true
        if (cancelStartJob) {
            startJob?.cancel()
            startJob = null
        }
        playbackJob?.cancel()
        playbackJob = null
        if (wasPlaying || hadPendingStart || _state.value.holdsAudioSession) {
            britishAudioPlayer.stop()
        }
        val allRaw = run {
            try {
                repository.ensureSeeded()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
            }
            repository.getAllEntriesOnce()
        }
        val activeBand = try {
            repository.settingsFlow.first().profile.resolvedLevelBand()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            com.engapp.lexiflow.data.local.LevelBand.C1_C2
        }
        val tracks = if (mode == CommutePlaylistMode.BY_TRACK) {
            try {
                repository.tracksWithProgressFlow.first()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                emptyList()
            }
        } else emptyList()
        val crossRefs = if (mode == CommutePlaylistMode.BY_TRACK) {
            repository.allCrossRefsFlow.first()
        } else {
            emptyList()
        }
        if (mySeq != loadSeq.get()) return
        val effectiveTrackId = if (mode == CommutePlaylistMode.BY_TRACK) {
            val requestedValid = trackId?.takeIf { tid -> tracks.any { it.track.id == tid && activeBand.matchesTrack(it.track) } }
            requestedValid
                ?: tracks.firstOrNull { activeBand.matchesTrack(it.track) }?.track?.id
                ?: crossRefs.firstOrNull()?.trackId
        } else null
        val scopedFallback = allRaw.filter { activeBand.matchesEntry(it) }.ifEmpty { allRaw }
        val all = if (mode == CommutePlaylistMode.BY_TRACK) allRaw else scopedFallback
        val list = kotlinx.coroutines.withContext(Dispatchers.Default) {
            buildPlaylist(
                mode = mode,
                allEntries = all,
                seed = (System.currentTimeMillis() and 0x7FFFFFFFL).toInt(),
                trackId = effectiveTrackId,
                crossRefs = crossRefs,
                fallbackEntries = scopedFallback
            )
        }
        if (mySeq != loadSeq.get()) return
        if (list.isEmpty()) {
            pausedByTransientFocus = false
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            abandonAudioFocus()
            _state.value = _state.value.copy(
                config = _state.value.config.copy(
                    playlistMode = mode,
                    selectedTrackId = effectiveTrackId,
                    sleepTimerMinutes = 0
                ),
                playlist = emptyList(),
                currentIndex = 0,
                isPlaying = false,
                isPaused = false,
                isTransientFocusPause = false,
                sleepTimerRemainingMs = 0L,
                stage = CommuteStage.IDLE,
                lastActionBadge = ""
            )
            notifyService()
            stopForegroundServiceSafely()
            return
        }
        _state.value = _state.value.copy(
            config = _state.value.config.copy(playlistMode = mode, selectedTrackId = effectiveTrackId),
            playlist = list,
            currentIndex = 0,
            stage = CommuteStage.IDLE,
            lastActionBadge = ""
        )
        notifyService()
        when {
            wasPlaying && _state.value.isPlaying && !_state.value.isPaused -> restartLoopAtCurrent()
            hadPendingStart && !_state.value.isPlaying -> startOrResume()
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        val safeMin = minutes.coerceIn(0, 120)
        val totalMs = safeMin * 60_000L
        _state.value = _state.value.copy(
            config = _state.value.config.copy(sleepTimerMinutes = safeMin),
            sleepTimerRemainingMs = totalMs
        )
        if (safeMin > 0 && _state.value.isPlaying && !_state.value.isPaused) {
            ensureSleepTimerRunning()
        }
    }

    private fun ensureSleepTimerRunning() {
        val currentRemaining = _state.value.sleepTimerRemainingMs
        if (_state.value.config.sleepTimerMinutes <= 0 || currentRemaining <= 0L) return
        if (sleepTimerJob?.isActive == true) return
        sleepTimerJob = scope.launch {
            var lastTickMs = android.os.SystemClock.elapsedRealtime()
            while (_state.value.sleepTimerRemainingMs > 0L) {
                val sBefore = _state.value
                if (!sBefore.isPlaying) return@launch
                if (sBefore.isPaused) {
                    val resumed = _state.first { !it.isPlaying || !it.isPaused }
                    if (!resumed.isPlaying) return@launch
                    lastTickMs = android.os.SystemClock.elapsedRealtime()
                    continue
                }
                delay(1_000L)
                val nowMs = android.os.SystemClock.elapsedRealtime()
                val elapsed = (nowMs - lastTickMs).coerceAtLeast(0L)
                lastTickMs = nowMs
                val s = _state.value
                if (!s.isPlaying) return@launch
                if (s.isPaused) continue
                val remaining = (s.sleepTimerRemainingMs - elapsed).coerceAtLeast(0L)
                _state.value = s.copy(sleepTimerRemainingMs = remaining)
            }
            _state.value = _state.value.copy(
                config = _state.value.config.copy(sleepTimerMinutes = 0),
                sleepTimerRemainingMs = 0L
            )
            stopSession()
        }
    }

    fun markCurrentWordKnown() {
        val current = _state.value.currentEntry ?: return
        val badgeKey = "KNOWN:${current.term}"
        if (_state.value.lastActionBadge == badgeKey) return
        val expectedSeq = loadSeq.get()
        _state.value = _state.value.copy(lastActionBadge = badgeKey)
        scope.launch {
            try {
                repository.setKnowledgeState(current.id, KnowledgeState.KNOWN)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (_state.value.lastActionBadge == badgeKey) {
                    _state.value = _state.value.copy(lastActionBadge = "")
                }
                return@launch
            }
            if (loadSeq.get() != expectedSeq) return@launch
            val s = _state.value
            val removedIdx = s.playlist.indexOfFirst { it.id == current.id }
            val updatedList = s.playlist.filterNot { it.id == current.id }
            if (updatedList.isEmpty()) {
                _state.value = s.copy(playlist = emptyList(), currentIndex = 0, lastActionBadge = "")
                stopSession()
                return@launch
            }
            val adjustedIdx = if (removedIdx in 0 until s.currentIndex) s.currentIndex - 1 else s.currentIndex
            val safeIdx = adjustedIdx.coerceIn(0, updatedList.lastIndex)
            val wasCurrent = s.currentEntry?.id == current.id
            _state.value = s.copy(
                playlist = updatedList,
                currentIndex = safeIdx,
                stage = if (wasCurrent) CommuteStage.IDLE else s.stage,
                pauseRemainingMs = if (wasCurrent) 0L else s.pauseRemainingMs,
                spokenTextPreview = if (wasCurrent) "" else s.spokenTextPreview,
                lastActionBadge = if (wasCurrent) "" else s.lastActionBadge
            )
            notifyService()
            if (wasCurrent && _state.value.isPlaying && !_state.value.isPaused) {
                britishAudioPlayer.stop()
                restartLoopAtCurrent()
            }
        }
    }

    fun markCurrentWordHard() {
        val current = _state.value.currentEntry ?: return
        val badgeKey = "HARD:${current.term}"
        if (_state.value.lastActionBadge == badgeKey) return
        _state.value = _state.value.copy(lastActionBadge = badgeKey)
        scope.launch {
            try {
                if (current.knowledgeState != KnowledgeState.TO_LEARN) {
                    repository.queueWordsForSrsNoPoints(listOf(current.id))
                }
                repository.recordSrsReview(current.id, ReviewQuality.AGAIN)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (_state.value.lastActionBadge == badgeKey) {
                    _state.value = _state.value.copy(lastActionBadge = "")
                }
                return@launch
            }
            if (_state.value.currentEntry?.id != current.id) return@launch
            notifyService()
        }
    }

    fun updateConfig(transform: (CommuteConfig) -> CommuteConfig) {
        val updated = transform(_state.value.config)
        _state.value = _state.value.copy(
            config = updated,
            pauseTotalMs = updated.recallPauseSec * 1_000L
        )
    }

    fun isStarting(): Boolean = startJob?.isActive == true

    fun startOrResume() {
        pausedByTransientFocus = false
        onSessionStarting?.invoke()
        startJob?.cancel()
        startJob = scope.launch {
            ensurePlaylistLoaded()
            if (_state.value.playlist.isEmpty()) return@launch
            if (!requestAudioFocus()) {
                abandonAudioFocus()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isPaused = false,
                    isTransientFocusPause = false,
                    stage = CommuteStage.IDLE
                )
                stopForegroundServiceSafely()
                notifyService()
                return@launch
            }
            _state.value = _state.value.copy(
                isPlaying = true,
                isPaused = false,
                isTransientFocusPause = false
            )
            val startedFgs = startForegroundServiceSafely()
            if (!startedFgs) {
                abandonAudioFocus()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isPaused = false,
                    isTransientFocusPause = false,
                    stage = CommuteStage.IDLE
                )
                stopForegroundServiceSafely()
                return@launch
            }
            ensureSleepTimerRunning()
            restartLoopAtCurrent()
        }
    }

    fun pause(fromTransientFocusLoss: Boolean = false) {
        if (!_state.value.isPlaying && !isStarting()) return
        val wasNotPlaying = !_state.value.isPlaying
        if (!fromTransientFocusLoss) pausedByTransientFocus = false
        loadSeq.incrementAndGet()
        startJob?.cancel()
        startJob = null
        playbackJob?.cancel()
        playbackJob = null
        britishAudioPlayer.stop()
        if (!fromTransientFocusLoss || wasNotPlaying) {
            abandonAudioFocus()
        }
        if (wasNotPlaying) {
            _state.value = _state.value.copy(
                isPlaying = false,
                isPaused = false,
                isTransientFocusPause = false,
                stage = CommuteStage.IDLE,
                pauseRemainingMs = 0L
            )
            return
        }
        _state.value = _state.value.copy(
            isPlaying = true,
            isPaused = true,
            isTransientFocusPause = fromTransientFocusLoss,
            stage = CommuteStage.IDLE,
            pauseRemainingMs = 0L
        )
        notifyService()
    }

    fun togglePlayPause() {
        val s = _state.value
        if (s.isPlaying && !s.isPaused) pause() else startOrResume()
    }

    fun next() {
        val list = _state.value.playlist
        if (list.isEmpty()) return
        val nextIdx = (_state.value.currentIndex + 1) % list.size
        jumpTo(nextIdx)
    }

    fun previous() {
        val list = _state.value.playlist
        if (list.isEmpty()) return
        val prevIdx = if (_state.value.currentIndex <= 0) list.lastIndex else _state.value.currentIndex - 1
        jumpTo(prevIdx)
    }

    private fun jumpTo(index: Int) {
        playbackJob?.cancel()
        playbackJob = null
        britishAudioPlayer.stop()
        _state.value = _state.value.copy(
            currentIndex = index,
            stage = CommuteStage.IDLE,
            pauseRemainingMs = 0L,
            spokenTextPreview = "",
            lastActionBadge = ""
        )
        notifyService()
        if (_state.value.isPlaying && !_state.value.isPaused) {
            restartLoopAtCurrent()
        }
    }

    fun stopSession() {
        pausedByTransientFocus = false
        loadSeq.incrementAndGet()
        startJob?.cancel()
        startJob = null
        playbackJob?.cancel()
        playbackJob = null
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        britishAudioPlayer.stop()
        abandonAudioFocus()
        _state.value = _state.value.copy(
            isPlaying = false,
            isPaused = false,
            isTransientFocusPause = false,
            stage = CommuteStage.IDLE,
            pauseRemainingMs = 0L,
            spokenTextPreview = "",
            sleepTimerRemainingMs = 0L,
            config = _state.value.config.copy(sleepTimerMinutes = 0)
        )
        stopForegroundServiceSafely()
    }

    private fun restartLoopAtCurrent() {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            if (focusRequest == null && !requestAudioFocus()) {
                abandonAudioFocus()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isPaused = false,
                    stage = CommuteStage.IDLE
                )
                stopForegroundServiceSafely()
                notifyService()
                return@launch
            }
            try {
                var consecutiveErrors = 0
                while (_state.value.isPlaying && !_state.value.isPaused) {
                    try {
                        val current = _state.value.currentEntry ?: break
                        val cfg = _state.value.config
                        val appSettings = repository.settingsFlow.first()

                        val targetAccent = if (appSettings.accent.equals("US", ignoreCase = true)) "US" else "UK"
                        val cardVoiceName = when {
                            targetAccent == "US" -> appSettings.usVoiceName
                            appSettings.randomizeUkVoice && appSettings.ukVoiceName.isBlank() -> {
                                ttsSpeaker.pickNextUkVoiceName(lastCommuteUkVoice).also {
                                    if (it.isNotBlank()) lastCommuteUkVoice = it
                                }
                            }
                            else -> appSettings.ukVoiceName
                        }
                        val cardRandomize = cardVoiceName.isBlank() && targetAccent == "UK" && appSettings.randomizeUkVoice
                        val useNativeUkMp3 = targetAccent == "UK" && appSettings.preferNativeUkAudio

                        // 1. Speak term (optionally repeated twice)
                        updateStage(CommuteStage.SPEAKING_TERM, current.term)
                        britishAudioPlayer.speakAndAwait(
                            entry = current,
                            text = current.term,
                            accent = targetAccent,
                            speechRate = cfg.speechRate,
                            preferNativeUkMp3 = useNativeUkMp3,
                            preferredUkVoiceName = cardVoiceName,
                            manageAudioFocus = false,
                            randomizeUkVoice = cardRandomize
                        )
                        if (cfg.repeatTermTwice) {
                            delay(550L)
                            britishAudioPlayer.speakAndAwait(
                                entry = current,
                                text = current.term,
                                accent = targetAccent,
                                speechRate = cfg.speechRate,
                                preferNativeUkMp3 = useNativeUkMp3,
                                preferredUkVoiceName = cardVoiceName,
                                manageAudioFocus = false,
                                randomizeUkVoice = cardRandomize
                            )
                        }

                        // 2. Smooth countdown recall pause
                        val totalMs = (cfg.recallPauseSec.coerceIn(1, 10)) * 1_000L
                        var remaining = totalMs
                        _state.value = _state.value.copy(
                            stage = CommuteStage.RECALL_PAUSE,
                            pauseTotalMs = totalMs,
                            pauseRemainingMs = remaining,
                            spokenTextPreview = ""
                        )
                        notifyService()
                        while (remaining > 0L) {
                            val step = minOf(100L, remaining)
                            delay(step)
                            remaining -= step
                            _state.value = _state.value.copy(pauseRemainingMs = remaining)
                        }

                        // 3. Meaning & Polish equivalent
                        updateStage(CommuteStage.SPEAKING_MEANING, current.definitionEn)
                        britishAudioPlayer.speakAndAwait(
                            entry = null,
                            text = current.definitionEn,
                            accent = targetAccent,
                            speechRate = cfg.speechRate,
                            preferNativeUkMp3 = false,
                            preferredUkVoiceName = cardVoiceName,
                            manageAudioFocus = false,
                            randomizeUkVoice = cardRandomize
                        )
                        if (cfg.speakPolish && current.translationPl.isNotBlank()) {
                            updateStage(CommuteStage.SPEAKING_MEANING, current.translationPl)
                            ttsSpeaker.speakAndAwait(
                                text = current.translationPl.replace(";", ","),
                                accent = "PL",
                                speechRate = cfg.speechRate,
                                preferredUkVoiceName = appSettings.plVoiceName,
                                manageAudioFocus = false
                            )
                        }

                        // 4. Contextual example sentence
                        val example = current.examples().firstOrNull()?.sentence.orEmpty()
                        if (cfg.speakExample && example.isNotBlank()) {
                            updateStage(CommuteStage.SPEAKING_EXAMPLE, example)
                            britishAudioPlayer.speakAndAwait(
                                entry = null,
                                text = example,
                                accent = targetAccent,
                                speechRate = cfg.speechRate,
                                preferNativeUkMp3 = false,
                                preferredUkVoiceName = cardVoiceName,
                                manageAudioFocus = false,
                                randomizeUkVoice = cardRandomize
                            )
                        }

                        // 5. Reward + advance atomically before transition pause
                        repository.awardQuizPoints(5)
                        val list = _state.value.playlist
                        val nextIdx = if (list.isEmpty()) 0 else (_state.value.currentIndex + 1) % list.size
                        _state.value = _state.value.copy(
                            stage = CommuteStage.TRANSITION,
                            completedCount = _state.value.completedCount + 1,
                            spokenTextPreview = "",
                            currentIndex = nextIdx,
                            lastActionBadge = ""
                        )
                        consecutiveErrors = 0
                        notifyService()
                        delay(850L)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        consecutiveErrors++
                        if (consecutiveErrors >= 3) {
                            stopSession()
                            break
                        }
                        delay(1_000L)
                    }
                }
            } catch (_: CancellationException) {
                // Clean cancellation on pause / skip / stop
            }
        }
    }

    private fun updateStage(stage: CommuteStage, preview: String) {
        _state.value = _state.value.copy(
            stage = stage,
            pauseRemainingMs = 0L,
            spokenTextPreview = preview
        )
        notifyService()
    }

    private fun notifyService() {
        onNotificationUpdate?.invoke(_state.value)
    }

    private fun startForegroundServiceSafely(): Boolean = runCatching {
        val intent = android.content.Intent(context, AudioCommuteService::class.java).apply {
            action = AudioCommuteService.ACTION_START
        }
        ContextCompat.startForegroundService(context, intent)
        true
    }.getOrDefault(false)

    private fun stopForegroundServiceSafely() {
        runCatching {
            context.stopService(android.content.Intent(context, AudioCommuteService::class.java))
        }
    }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return true
        abandonAudioFocus()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener { change ->
                scope.launch {
                    when (change) {
                        AudioManager.AUDIOFOCUS_LOSS -> {
                            pausedByTransientFocus = false
                            if (_state.value.holdsAudioSession) pause()
                        }
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                            if (_state.value.isPlaying && !_state.value.isPaused) {
                                pausedByTransientFocus = true
                                pause(fromTransientFocusLoss = true)
                            }
                        }
                        AudioManager.AUDIOFOCUS_GAIN -> {
                            if (pausedByTransientFocus && _state.value.isPlaying && _state.value.isPaused) {
                                pausedByTransientFocus = false
                                onSessionStarting?.invoke()
                                val fgsOk = startForegroundServiceSafely()
                                if (!fgsOk) {
                                    abandonAudioFocus()
                                    _state.value = _state.value.copy(
                                        isPlaying = false,
                                        isPaused = false,
                                        isTransientFocusPause = false,
                                        stage = CommuteStage.IDLE
                                    )
                                    stopForegroundServiceSafely()
                                    notifyService()
                                    return@launch
                                }
                                _state.value = _state.value.copy(
                                    isPaused = false,
                                    isTransientFocusPause = false
                                )
                                ensureSleepTimerRunning()
                                notifyService()
                                restartLoopAtCurrent()
                            }
                        }
                    }
                }
            }
            .build()
        val res = am.requestAudioFocus(req)
        if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusRequest = req
            return true
        }
        return false
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { req -> runCatching { audioManager?.abandonAudioFocusRequest(req) } }
        focusRequest = null
    }

    companion object {
        fun buildPlaylist(
            mode: CommutePlaylistMode,
            allEntries: List<VocabEntryEntity>,
            nowMillis: Long = System.currentTimeMillis(),
            seed: Int = 42,
            trackId: String? = null,
            crossRefs: List<TrackWordCrossRef> = emptyList(),
            fallbackEntries: List<VocabEntryEntity> = allEntries
        ): List<VocabEntryEntity> {
            if (allEntries.isEmpty()) return emptyList()
            val tierOrder = compareBy<VocabEntryEntity> {
                if (it.cefrLevel.contains("B", ignoreCase = true)) 0 else 1
            }.thenBy { it.frequencyRank }.thenBy { it.id }
            return when (mode) {
                CommutePlaylistMode.TO_LEARN -> {
                    val toLearn = allEntries.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
                    if (toLearn.isEmpty()) {
                        allEntries.sortedWith(tierOrder).take(30)
                    } else {
                        val due = toLearn.filter { it.srsNextReviewAt <= nowMillis }.sortedBy { it.srsNextReviewAt }
                        val later = toLearn.filter { it.srsNextReviewAt > nowMillis }.sortedBy { it.srsNextReviewAt }
                        due + later
                    }
                }
                CommutePlaylistMode.HARDEST_LEECHES -> {
                    val leeches = allEntries.filter {
                it.knowledgeState == KnowledgeState.TO_LEARN &&
                    (SrsScheduler.isLeech(it.srsLapses, it.srsEaseFactor) || it.srsLapses > 0)
            }
                        .sortedWith(compareByDescending<VocabEntryEntity> { it.srsLapses }.thenBy { it.srsEaseFactor })
                    if (leeches.isNotEmpty()) leeches
                    else allEntries.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
                        .sortedBy { it.srsEaseFactor }
                        .ifEmpty { allEntries.sortedByDescending { it.cefrLevel }.take(30) }
                }
                CommutePlaylistMode.BY_TRACK -> {
                    val ids = if (trackId.isNullOrBlank()) emptySet()
                    else crossRefs.filter { it.trackId == trackId }.map { it.wordId }.toSet()
                    val filtered = if (ids.isEmpty()) emptyList() else allEntries.filter { it.id in ids }
                    if (filtered.isNotEmpty()) filtered.sortedWith(tierOrder)
                    else fallbackEntries.sortedWith(tierOrder).take(30)
                }
                CommutePlaylistMode.BAND_1 -> {
                    allEntries.sortedWith(tierOrder).take(100)
                }
                CommutePlaylistMode.IDIOMS_PHRASALS -> {
                    allEntries
                        .filter { it.entryType == EntryType.IDIOM || it.entryType == EntryType.PHRASAL_VERB }
                        .sortedWith(tierOrder)
                }
                CommutePlaylistMode.ALL_SHUFFLE -> {
                    allEntries.shuffled(Random(seed))
                }
            }
        }

        fun pickWidgetWord(
            allEntries: List<VocabEntryEntity>,
            offset: Int = 0,
            dayOfYear: Int = LocalDate.now().dayOfYear,
            nowMillis: Long = System.currentTimeMillis()
        ): VocabEntryEntity? {
            if (allEntries.isEmpty()) return null
            val due = allEntries.filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= nowMillis }
                .sortedBy { it.srsNextReviewAt }
            val toLearn = allEntries.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
                .sortedWith(compareBy<VocabEntryEntity> { it.frequencyRank }.thenBy { it.id })
            val bespoke = allEntries.filter { it.artAssetKey.isNotBlank() }
                .sortedWith(compareBy<VocabEntryEntity> { it.frequencyRank }.thenBy { it.id })
            val hasB = allEntries.any { it.cefrLevel.contains("B", ignoreCase = true) }
            val hasC = allEntries.any { it.cefrLevel.contains("C", ignoreCase = true) }
            val pool = when {
                due.isNotEmpty() -> due
                toLearn.isNotEmpty() -> toLearn
                hasB && hasC -> {
                    val bPool = allEntries.filter { it.cefrLevel.contains("B", ignoreCase = true) }
                        .sortedWith(compareBy<VocabEntryEntity> { it.frequencyRank }.thenBy { it.id })
                    val cPool = bespoke.filter { it.cefrLevel.contains("C", ignoreCase = true) }
                        .ifEmpty {
                            allEntries.filter { it.cefrLevel.contains("C", ignoreCase = true) }
                                .sortedWith(compareBy<VocabEntryEntity> { it.frequencyRank }.thenBy { it.id })
                        }
                    val interleaved = mutableListOf<VocabEntryEntity>()
                    val maxLen = maxOf(bPool.size, cPool.size)
                    for (i in 0 until maxLen) {
                        if (i < bPool.size) interleaved.add(bPool[i])
                        if (i < cPool.size) interleaved.add(cPool[i])
                    }
                    interleaved.distinctBy { it.id }
                }
                bespoke.isNotEmpty() -> bespoke
                else -> allEntries.sortedWith(compareBy<VocabEntryEntity> { it.frequencyRank }.thenBy { it.id })
            }
            val idx = Math.floorMod(dayOfYear + offset, pool.size)
            return pool[idx]
        }
    }
}

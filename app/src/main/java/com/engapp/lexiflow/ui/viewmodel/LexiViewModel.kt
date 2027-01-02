package com.engapp.lexiflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.engapp.lexiflow.AppContainer
import com.engapp.lexiflow.commute.CommuteConfig
import com.engapp.lexiflow.commute.CommutePlaylistMode
import com.engapp.lexiflow.commute.CommuteSessionManager
import com.engapp.lexiflow.commute.CommuteUiState
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeStats
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.RoleplayHistoryEntity
import com.engapp.lexiflow.data.local.SavedArticleEntity
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.TrackEntity
import com.engapp.lexiflow.data.local.TrackWithProgress
import com.engapp.lexiflow.data.local.TrackWordCrossRef
import com.engapp.lexiflow.data.local.UserProfile
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.WritingSubmissionEntity
import com.engapp.lexiflow.data.remote.AiWordEnrichment
import com.engapp.lexiflow.data.remote.ArticleWebFetcher
import com.engapp.lexiflow.data.remote.DictionaryLookupResult
import com.engapp.lexiflow.data.remote.WritingEvaluation
import com.engapp.lexiflow.domain.ArticleWordMatch
import com.engapp.lexiflow.domain.AudioCacheStats
import com.engapp.lexiflow.domain.BackupExportResult
import com.engapp.lexiflow.domain.BackupRestoreSummary
import com.engapp.lexiflow.domain.BritishAudioPlayer
import com.engapp.lexiflow.domain.CsvImportSummary
import com.engapp.lexiflow.domain.CustomWordEditDraft
import com.engapp.lexiflow.domain.LexiRepository
import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.ReviewUndoSnapshot
import com.engapp.lexiflow.domain.RoleplayEngine
import com.engapp.lexiflow.domain.RoleplayMessage
import com.engapp.lexiflow.domain.RoleplayScenario
import com.engapp.lexiflow.domain.ShadowingRecorder
import com.engapp.lexiflow.domain.ShadowingState
import com.engapp.lexiflow.domain.SpeechInputManager
import com.engapp.lexiflow.domain.SpeechInputState
import com.engapp.lexiflow.domain.TtsSpeaker
import com.engapp.lexiflow.domain.VoiceOption
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.ui.feedback.FeedbackEngine
import com.engapp.lexiflow.ui.i18n.AppLang
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

private val sharedVmGson = com.google.gson.Gson()

data class LookupUiState(
    val isLoading: Boolean = false,
    val dictResult: DictionaryLookupResult? = null,
    val aiResult: AiWordEnrichment? = null,
    val error: String? = null,
    val savedWordId: Long? = null
)

data class WritingUiState(
    val isAnalyzing: Boolean = false,
    val latestEvaluation: WritingEvaluation? = null,
    val error: String? = null
)

data class SettingsTestState(
    val isTesting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

sealed class BackupFeedbackState {
    data class Exported(
        val sizeKb: Int,
        val trackedWords: Int,
        val customWords: Int,
        val studyDays: Int,
        val viaShare: Boolean
    ) : BackupFeedbackState()

    data class Restored(
        val summary: BackupRestoreSummary
    ) : BackupFeedbackState()

    data class Error(
        val detail: String
    ) : BackupFeedbackState()
}

data class ArtBatchState(
    val isRunning: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
    val currentTerm: String = "",
    val lastSavedPath: String = "",
    val error: String? = null
)

data class AudioWarmupState(
    val isRunning: Boolean = false,
    val cached: Int = 0,
    val processed: Int = 0,
    val total: Int = 0,
    val mode: String = "",
    val message: String? = null
)

data class RoleplayUiState(
    val activeScenario: RoleplayScenario? = null,
    val missionWords: List<VocabEntryEntity> = emptyList(),
    val usedTerms: Set<String> = emptySet(),
    val messages: List<RoleplayMessage> = emptyList(),
    val turnNumber: Int = 0,
    val maxTurns: Int = 4,
    val isSending: Boolean = false,
    val isCompleted: Boolean = false,
    val sessionSummaryPl: String = "",
    val averageScore: Double = 0.0,
    val providerUsed: String = "",
    val autoSpeakPartner: Boolean = false,
    val srsSynced: Boolean = false,
    val error: String? = null,
    val lastFailedMessage: String? = null
)

data class IncomingIntentEvent(
    val readerText: String? = null,
    val readerUrl: String? = null,
    val openWordId: Long? = null,
    val startRoute: String? = null,
    val nonce: Long = nextNonce()
) {
    companion object {
        private val seq = java.util.concurrent.atomic.AtomicLong(0L)
        fun nextNonce(): Long = seq.incrementAndGet()
    }
}

data class ArticleFetchUiState(
    val isLoading: Boolean = false,
    val fetchedTitle: String = "",
    val fetchedBody: String = "",
    val sourceUrl: String = "",
    val error: String? = null
)

data class ArticleAudioState(
    val isPlaying: Boolean = false,
    val activeParagraphIndex: Int = -1,
    val totalParagraphs: Int = 0,
    val speed: Float = 1.0f
)

class LexiViewModel(
    private val repository: LexiRepository,
    val ttsSpeaker: TtsSpeaker,
    private val britishAudioPlayer: BritishAudioPlayer,
    private val articleWebFetcherProvider: () -> ArticleWebFetcher,
    private val commuteManager: CommuteSessionManager,
    private val speechInputManager: SpeechInputManager,
    private val shadowingRecorder: ShadowingRecorder,
    private val customArtDirProvider: () -> java.io.File,
    val feedbackEngine: FeedbackEngine,
    private val billingManager: com.engapp.lexiflow.billing.PlayBillingManager? = null
) : ViewModel() {
    private val articleWebFetcher: ArticleWebFetcher by lazy(articleWebFetcherProvider)
    private val customArtDir: java.io.File by lazy(customArtDirProvider)

    val commuteState: StateFlow<CommuteUiState> = commuteManager.state
    val speechInputState: StateFlow<SpeechInputState> = speechInputManager.state
    val shadowingState: StateFlow<ShadowingState> = shadowingRecorder.state

    val availableUkVoices: StateFlow<List<VoiceOption>> = ttsSpeaker.availableUkVoices
    val availableUsVoices: StateFlow<List<VoiceOption>> = ttsSpeaker.availableUsVoices
    val availablePlVoices: StateFlow<List<VoiceOption>> = ttsSpeaker.availablePlVoices
    val activeTtsEnginePackage: StateFlow<String> = ttsSpeaker.activeEnginePackage
    val activeTtsEngineLabel: StateFlow<String> = ttsSpeaker.activeEngineLabel
    val lastPlaybackSource: StateFlow<String?> = britishAudioPlayer.lastPlaybackSource
    private val _audioCacheStats = MutableStateFlow(AudioCacheStats())
    val audioCacheStats: StateFlow<AudioCacheStats> = _audioCacheStats.asStateFlow()

    fun refreshTtsVoices() {
        ttsSpeaker.refreshVoices()
        repository.retryKeystoreDecryptIfNeeded()
    }

    fun refreshAudioCacheStats() {
        viewModelScope.launch {
            _audioCacheStats.value = britishAudioPlayer.getCacheStats()
        }
    }

    fun clearUkAudioCache() {
        audioWarmupJob?.cancel()
        audioWarmupJob = null
        viewModelScope.launch {
            val removed = britishAudioPlayer.clearAudioCache()
            _audioCacheStats.value = britishAudioPlayer.getCacheStats()
            val mp3Pl = com.engapp.lexiflow.ui.i18n.plPlural(removed, "plik", "pliki", "plików")
            val mp3En = if (removed == 1) "file" else "files"
            _audioWarmupState.value = AudioWarmupState(
                isRunning = false,
                message = lang().pick(
                    "Usunięto $removed $mp3Pl MP3 z pamięci podręcznej.",
                    "Cleared $removed cached MP3 $mp3En."
                )
            )
        }
    }

    val persistedSettings: StateFlow<AppSettings?> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<AppSettings> = persistedSettings
        .map { it ?: AppSettings() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val settingsLoaded: StateFlow<Boolean> = persistedSettings
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val billingState: StateFlow<com.engapp.lexiflow.billing.BillingUiState> =
        billingManager?.state ?: MutableStateFlow(com.engapp.lexiflow.billing.BillingUiState()).asStateFlow()

    val proAccessState: StateFlow<com.engapp.lexiflow.domain.ProAccessState> = combine(
        settings,
        repository.minuteClockFlow
    ) { s, nowMs ->
        com.engapp.lexiflow.domain.TrialAndProPolicy.evaluate(
            isProUnlocked = s.proUnlocked,
            trialStartedAtMs = s.trialStartedAtMs,
            lastSeenAtMs = s.trialLastSeenAtMs,
            nowMs = nowMs
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        com.engapp.lexiflow.domain.ProAccessState.TrialActive(
            daysRemaining = com.engapp.lexiflow.domain.TrialAndProPolicy.TRIAL_DURATION_DAYS,
            hoursRemaining = com.engapp.lexiflow.domain.TrialAndProPolicy.TRIAL_DURATION_DAYS * 24,
            trialEndsAtMs = System.currentTimeMillis() + com.engapp.lexiflow.domain.TrialAndProPolicy.TRIAL_DURATION_MS
        )
    )

    val catalogLoaded: StateFlow<Boolean> = combine(
        repository.allEntriesFlow,
        repository.catalogReadyFlow
    ) { entries, ready -> ready || entries.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun launchProPurchase(activity: android.app.Activity) {
        billingManager?.launchPurchaseFlow(activity, lang())
    }

    fun restoreProPurchases() {
        billingManager?.refreshPurchases(userInitiated = true, lang = lang())
    }

    fun refreshBillingState() {
        billingManager?.refreshPurchases(userInitiated = false, lang = lang())
    }

    fun clearBillingMessage() {
        billingManager?.clearStatusMessage()
    }

    val stats: StateFlow<KnowledgeStats> = repository.knowledgeStatsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KnowledgeStats())

    val allEntries: StateFlow<List<VocabEntryEntity>> = repository.allEntriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val toLearnEntries: StateFlow<List<VocabEntryEntity>> = repository.toLearnFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unseenEntries: StateFlow<List<VocabEntryEntity>> = repository.unseenFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val idiomsAndPhrasals: StateFlow<List<VocabEntryEntity>> = repository.idiomsAndPhrasalsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tracksWithProgress: StateFlow<List<TrackWithProgress>> = repository.tracksWithProgressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeLevelBand: StateFlow<com.engapp.lexiflow.data.local.LevelBand> = settings
        .map { it.profile.resolvedLevelBand() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.engapp.lexiflow.data.local.LevelBand.C1_C2)

    val activeEntries: StateFlow<List<VocabEntryEntity>> = combine(
        allEntries,
        activeLevelBand
    ) { entries, band ->
        entries.filter { band.matchesEntry(it) }.ifEmpty { entries }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeTracksWithProgress: StateFlow<List<TrackWithProgress>> = combine(
        tracksWithProgress,
        activeLevelBand
    ) { tracks, band ->
        tracks.filter { band.matchesTrack(it.track) }.ifEmpty { tracks }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val writingHistory: StateFlow<List<WritingSubmissionEntity>> = repository.writingHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val studyLogs: StateFlow<List<StudyLogEntity>> = repository.studyLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allCrossRefsOrNull: StateFlow<List<TrackWordCrossRef>?> = repository.allCrossRefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val allCrossRefs: StateFlow<List<TrackWordCrossRef>> = allCrossRefsOrNull
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedArticles: StateFlow<List<SavedArticleEntity>> = repository.savedArticlesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val roleplayHistory: StateFlow<List<RoleplayHistoryEntity>> = repository.roleplayHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            persistedSettings.filterNotNull().collect { s ->
                feedbackEngine.hapticsEnabled = s.hapticsEnabled
                feedbackEngine.soundEffectsEnabled = s.soundEffectsEnabled
            }
        }
        viewModelScope.launch {
            commuteState.collect { c ->
                if (c.isPlaying && !c.isPaused) {
                    speakJob?.cancel()
                    speakJob = null
                    if (_articleAudioState.value.isPlaying) {
                        articleAudioJob?.cancel()
                        articleAudioJob = null
                        _articleAudioState.value = _articleAudioState.value.copy(
                            isPlaying = false,
                            activeParagraphIndex = -1
                        )
                    }
                }
            }
        }
    }

    private val _articleAudioState = MutableStateFlow(ArticleAudioState())
    val articleAudioState: StateFlow<ArticleAudioState> = _articleAudioState.asStateFlow()
    private var articleAudioJob: kotlinx.coroutines.Job? = null

    private val _lookupState = MutableStateFlow(LookupUiState())
    val lookupState: StateFlow<LookupUiState> = _lookupState.asStateFlow()
    private var lookupJob: kotlinx.coroutines.Job? = null

    private val _writingState = MutableStateFlow(WritingUiState())
    val writingState: StateFlow<WritingUiState> = _writingState.asStateFlow()

    private val _settingsTestState = MutableStateFlow(SettingsTestState())
    val settingsTestState: StateFlow<SettingsTestState> = _settingsTestState.asStateFlow()

    data class AiDraftOverlay(
        val activeProvider: com.engapp.lexiflow.data.local.AiProvider? = null,
        val editedKeys: Map<com.engapp.lexiflow.data.local.AiProvider, String> = emptyMap(),
        val editedModels: Map<com.engapp.lexiflow.data.local.AiProvider, String> = emptyMap(),
        val customBaseUrl: String? = null,
        val version: Int = 0
    ) {
        fun applyTo(base: com.engapp.lexiflow.data.local.AppSettings): com.engapp.lexiflow.data.local.AppSettings =
            base.copy(
                activeProvider = activeProvider ?: base.activeProvider,
                geminiApiKey = editedKeys[com.engapp.lexiflow.data.local.AiProvider.GEMINI] ?: base.geminiApiKey,
                geminiModel = editedModels[com.engapp.lexiflow.data.local.AiProvider.GEMINI] ?: base.geminiModel,
                claudeApiKey = editedKeys[com.engapp.lexiflow.data.local.AiProvider.CLAUDE] ?: base.claudeApiKey,
                claudeModel = editedModels[com.engapp.lexiflow.data.local.AiProvider.CLAUDE] ?: base.claudeModel,
                openAiApiKey = editedKeys[com.engapp.lexiflow.data.local.AiProvider.OPENAI] ?: base.openAiApiKey,
                openAiModel = editedModels[com.engapp.lexiflow.data.local.AiProvider.OPENAI] ?: base.openAiModel,
                customBaseUrl = customBaseUrl ?: base.customBaseUrl,
                customApiKey = editedKeys[com.engapp.lexiflow.data.local.AiProvider.CUSTOM] ?: base.customApiKey,
                customModel = editedModels[com.engapp.lexiflow.data.local.AiProvider.CUSTOM] ?: base.customModel
            )
    }

    private val _aiDraftOverlay = MutableStateFlow(AiDraftOverlay())
    val aiDraftOverlay: StateFlow<AiDraftOverlay> = _aiDraftOverlay.asStateFlow()

    fun updateAiDraftProvider(provider: com.engapp.lexiflow.data.local.AiProvider) {
        val cur = _aiDraftOverlay.value
        _aiDraftOverlay.value = cur.copy(activeProvider = provider, version = cur.version + 1)
    }

    fun updateAiDraftKey(provider: com.engapp.lexiflow.data.local.AiProvider, key: String) {
        val cur = _aiDraftOverlay.value
        _aiDraftOverlay.value = cur.copy(editedKeys = cur.editedKeys + (provider to key), version = cur.version + 1)
    }

    fun updateAiDraftModel(provider: com.engapp.lexiflow.data.local.AiProvider, model: String) {
        val cur = _aiDraftOverlay.value
        _aiDraftOverlay.value = cur.copy(editedModels = cur.editedModels + (provider to model), version = cur.version + 1)
    }

    fun updateAiDraftCustomBaseUrl(url: String) {
        val cur = _aiDraftOverlay.value
        _aiDraftOverlay.value = cur.copy(customBaseUrl = url, version = cur.version + 1)
    }

    private val _aiEnrichDetailState = MutableStateFlow<String?>(null)
    val aiEnrichDetailState: StateFlow<String?> = _aiEnrichDetailState.asStateFlow()
    private var enrichDetailJob: kotlinx.coroutines.Job? = null
    private var enrichDetailWordId: Long = -1L

    private val _customArtState = MutableStateFlow<String?>(null)
    val customArtState: StateFlow<String?> = _customArtState.asStateFlow()
    private var customArtJob: kotlinx.coroutines.Job? = null
    private var customArtWordId: Long = -1L

    private val _backupFeedback = MutableStateFlow<BackupFeedbackState?>(null)
    val backupFeedback: StateFlow<BackupFeedbackState?> = _backupFeedback.asStateFlow()

    private val _artBatchState = MutableStateFlow(ArtBatchState())
    val artBatchState: StateFlow<ArtBatchState> = _artBatchState.asStateFlow()

    private val _audioWarmupState = MutableStateFlow(AudioWarmupState())
    val audioWarmupState: StateFlow<AudioWarmupState> = _audioWarmupState.asStateFlow()

    private val _incomingEvent = MutableStateFlow<IncomingIntentEvent?>(null)
    val incomingEvent: StateFlow<IncomingIntentEvent?> = _incomingEvent.asStateFlow()

    private val _articleFetchState = MutableStateFlow(ArticleFetchUiState())
    val articleFetchState: StateFlow<ArticleFetchUiState> = _articleFetchState.asStateFlow()

    private val _roleplayState = MutableStateFlow(RoleplayUiState())
    val roleplayState: StateFlow<RoleplayUiState> = _roleplayState.asStateFlow()
    private var roleplayJob: kotlinx.coroutines.Job? = null
    private var roleplaySessionToken: Long = 0L

    private var batchArtJob: kotlinx.coroutines.Job? = null
    private var audioWarmupJob: kotlinx.coroutines.Job? = null
    private var speakJob: kotlinx.coroutines.Job? = null
    private var articleFetchJob: kotlinx.coroutines.Job? = null
    private var testAiJob: kotlinx.coroutines.Job? = null
    private val autoArtTriggered = mutableSetOf<Long>()

    fun observeEntryById(wordId: Long): Flow<VocabEntryEntity?> = repository.observeEntryById(wordId)
    fun observeTrackById(trackId: String): Flow<TrackEntity?> = repository.observeTrackById(trackId)
    fun observeEntriesForTrack(trackId: String): Flow<List<VocabEntryEntity>> = repository.observeEntriesForTrack(trackId)
    fun observeTrackIdsForWord(wordId: Long): Flow<List<String>> = repository.observeTrackIdsForWord(wordId)

    private fun pauseCommuteIfActive() {
        val c = commuteState.value
        if (c.holdsAudioSession) {
            commuteManager.pause()
        } else if (commuteManager.isStarting()) {
            commuteManager.stopSession()
        }
    }

    fun speak(
        text: String,
        accentOverride: String? = null,
        entry: VocabEntryEntity? = null,
        slow: Boolean = false,
        speechRateOverride: Float? = null,
        ukVoiceOverride: String? = null,
        voiceOverride: String? = null,
        randomizeOverride: Boolean? = null
    ) {
        pauseCommuteIfActive()
        stopArticleNarration()
        val current = settings.value
        val targetAccent = accentOverride ?: current.accent
        val rate = speechRateOverride ?: current.speechRate
        val resolvedVoice = voiceOverride ?: ukVoiceOverride ?: when {
            targetAccent.equals("US", ignoreCase = true) -> current.usVoiceName
            targetAccent.equals("PL", ignoreCase = true) -> current.plVoiceName
            else -> current.ukVoiceName
        }
        val shouldRandomize = randomizeOverride
            ?: (targetAccent.equals("UK", ignoreCase = true) && voiceOverride == null && ukVoiceOverride == null && current.randomizeUkVoice)
        speakJob?.cancel()
        speakJob = viewModelScope.launch {
            britishAudioPlayer.speakWordOrPhrase(
                entry = entry,
                text = text,
                accent = targetAccent,
                speechRate = rate,
                slow = slow,
                preferNativeUkMp3 = current.preferNativeUkAudio,
                preferredUkVoiceName = resolvedVoice,
                randomizeUkVoice = shouldRandomize
            )
        }
    }

    fun setKnowledgeState(wordId: Long, state: String) {
        viewModelScope.launch { repository.setKnowledgeState(wordId, state) }
    }

    fun undoTriageDecision(snapshot: com.engapp.lexiflow.domain.TriageUndoSnapshot) {
        viewModelScope.launch {
            repository.undoTriageDecision(
                wordId = snapshot.wordId,
                previousState = snapshot.previousState,
                previousNextReviewAt = snapshot.previousNextReviewAt,
                previousIntervalDays = snapshot.previousIntervalDays,
                previousRepetitions = snapshot.previousRepetitions,
                pointsDelta = snapshot.awardedPointsDelta,
                wordsLearnedDelta = snapshot.awardedWordsLearnedDelta,
                recordedEpochDay = snapshot.recordedEpochDay
            )
        }
    }

    fun queueMissedForSrs(wordIds: List<Long>) {
        if (wordIds.isEmpty()) return
        viewModelScope.launch { repository.queueWordsForSrsNoPoints(wordIds) }
    }

    fun recordSrsReview(
        wordId: Long,
        quality: ReviewQuality,
        nowMillis: Long = System.currentTimeMillis(),
        fuzzSeed: Long = nowMillis + wordId * 31L,
        recordedEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        viewModelScope.launch {
            repository.recordSrsReview(
                wordId = wordId,
                quality = quality,
                nowMillis = nowMillis,
                fuzzSeed = fuzzSeed,
                recordedEpochDay = recordedEpochDay
            )
        }
    }

    fun undoSrsReview(snapshot: ReviewUndoSnapshot) {
        viewModelScope.launch {
            repository.undoSrsReview(
                previousEntry = snapshot.previousEntry,
                pointsDelta = snapshot.pointsDelta,
                wasPromotedToKnown = snapshot.promotedToKnown,
                recordedEpochDay = snapshot.recordedEpochDay
            )
        }
    }

    fun rescheduleWordDueNow(wordId: Long) {
        viewModelScope.launch { repository.rescheduleWordDueNow(wordId) }
    }

    fun resetWordSrs(wordId: Long) {
        viewModelScope.launch { repository.resetWordSrs(wordId) }
    }

    fun clearLookupState() {
        lookupJob?.cancel()
        lookupJob = null
        _lookupState.value = LookupUiState()
    }

    private fun lang(): AppLang = settings.value.resolvedLang()

    fun lookupOnline(term: String) {
        if (term.isBlank()) return
        lookupJob?.cancel()
        _lookupState.value = LookupUiState(isLoading = true)
        lookupJob = viewModelScope.launch {
            repository.lookupOnline(term)
                .onSuccess { res ->
                    _lookupState.value = LookupUiState(dictResult = res)
                }
                .onFailure { err ->
                    _lookupState.value = LookupUiState(
                        error = err.message ?: lang().pick("Błąd wyszukiwania online.", "Online lookup failed.")
                    )
                }
        }
    }

    fun enrichWithAi(term: String) {
        if (term.isBlank()) return
        lookupJob?.cancel()
        _lookupState.value = _lookupState.value.copy(isLoading = true, error = null)
        lookupJob = viewModelScope.launch {
            repository.enrichWithAi(term)
                .onSuccess { enriched ->
                    _lookupState.value = _lookupState.value.copy(isLoading = false, aiResult = enriched, error = null)
                }
                .onFailure { err ->
                    _lookupState.value = _lookupState.value.copy(
                        isLoading = false,
                        error = err.message ?: lang().pick("Błąd wzbogacania AI.", "AI enrichment failed.")
                    )
                }
        }
    }

    private fun defaultTrackIdFor(entryType: String, cefrLevel: String): String {
        val isB = cefrLevel.contains("B", ignoreCase = true) ||
            (!cefrLevel.contains("C", ignoreCase = true) && activeLevelBand.value == com.engapp.lexiflow.data.local.LevelBand.B1_B2)
        return when (entryType) {
            EntryType.IDIOM -> if (isB) "b1_b2_idioms" else "native_idioms"
            EntryType.PHRASAL_VERB -> if (isB) "b1_b2_phrasals" else "phrasal_mastery"
            else -> if (isB) "b1_b2_core" else "cpe_core"
        }
    }

    private fun defaultCefrForActiveBand(): String =
        if (activeLevelBand.value == com.engapp.lexiflow.data.local.LevelBand.B1_B2) "B2" else "C1"

    fun saveDictionaryResult(result: DictionaryLookupResult, translationPl: String, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val cefr = defaultCefrForActiveBand()
            val id = repository.addCustomWord(
                term = result.term,
                partOfSpeech = result.partOfSpeech,
                cefrLevel = cefr,
                registerTag = "Neutral",
                entryType = EntryType.WORD,
                definitionEn = result.definitionEn,
                translationPl = translationPl.ifBlank { lang().pick("(do uzupełnienia)", "(to be added)") },
                phoneticUk = result.phonetic,
                phoneticUs = result.phonetic,
                audioUkUrl = result.audioUkUrl,
                examples = result.examples,
                synonyms = result.synonyms,
                addToSrs = true,
                trackId = defaultTrackIdFor(EntryType.WORD, cefr)
            )
            _lookupState.value = _lookupState.value.copy(savedWordId = id)
            onSaved(id)
        }
    }

    fun saveAiEnrichment(
        enriched: AiWordEnrichment,
        extraExample: ExampleSentence? = null,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.saveAiEnrichment(enriched, addToSrs = true, extraExample = extraExample)
            _lookupState.value = _lookupState.value.copy(savedWordId = id)
            onSaved(id)
        }
    }

    fun dispatchIncomingEvent(event: IncomingIntentEvent) {
        _incomingEvent.value = event
    }

    fun consumeIncomingEvent() {
        _incomingEvent.value = null
    }

    fun fetchArticleFromUrl(url: String) {
        if (url.isBlank()) return
        articleFetchJob?.cancel()
        _articleFetchState.value = ArticleFetchUiState(isLoading = true, sourceUrl = url.trim())
        articleFetchJob = viewModelScope.launch {
            articleWebFetcher.fetchArticle(url, lang())
                .onSuccess { fetched ->
                    _articleFetchState.value = ArticleFetchUiState(
                        isLoading = false,
                        fetchedTitle = fetched.title,
                        fetchedBody = fetched.body,
                        sourceUrl = fetched.sourceUrl
                    )
                }
                .onFailure { err ->
                    _articleFetchState.value = ArticleFetchUiState(
                        isLoading = false,
                        sourceUrl = url.trim(),
                        error = err.message ?: lang().pick("Nie udało się załadować artykułu.", "Failed to load article.")
                    )
                }
        }
    }

    fun clearArticleFetchState() {
        articleFetchJob?.cancel()
        articleFetchJob = null
        _articleFetchState.value = ArticleFetchUiState()
    }

    fun appendArticleSentenceToWord(wordId: Long, sentence: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val added = repository.appendCustomExample(wordId, "Article", sentence)
            onResult(added)
        }
    }

    fun addAllArticleMatchesToSrs(
        matches: List<ArticleWordMatch>,
        sentenceByWordId: Map<Long, String>,
        onDone: (Int) -> Unit = {}
    ) {
        val ids = matches.map { it.entry.id }.distinct()
        viewModelScope.launch {
            val added = repository.addBulkToLearnWithContext(ids, sentenceByWordId)
            onDone(added)
        }
    }

    fun saveCustomWordWithArticleContext(
        term: String,
        defEn: String,
        translationPl: String,
        phoneticUk: String,
        partOfSpeech: String,
        audioUkUrl: String,
        articleSentence: String,
        onSaved: (Long) -> Unit = {}
    ) {
        if (term.isBlank()) return
        viewModelScope.launch {
            val examples = if (articleSentence.isNotBlank()) {
                listOf(ExampleSentence("Article", articleSentence.trim()))
            } else emptyList()
            val entryType = if (term.trim().contains(' ')) EntryType.PHRASAL_VERB else EntryType.WORD
            val cefr = defaultCefrForActiveBand()
            val id = repository.addCustomWord(
                term = term.trim(),
                partOfSpeech = partOfSpeech.ifBlank { "word" },
                cefrLevel = cefr,
                registerTag = "Article",
                entryType = entryType,
                definitionEn = defEn.ifBlank { lang().pick("Dodano z Czytnika artykułów.", "Added from Article Reader.") },
                translationPl = translationPl.ifBlank { lang().pick("(do uzupełnienia)", "(to be added)") },
                phoneticUk = phoneticUk,
                phoneticUs = phoneticUk,
                audioUkUrl = audioUkUrl,
                examples = examples,
                addToSrs = true,
                trackId = defaultTrackIdFor(entryType, cefr)
            )
            onSaved(id)
        }
    }

    fun addCustomWord(
        term: String,
        partOfSpeech: String,
        cefrLevel: String,
        registerTag: String,
        entryType: String,
        definitionEn: String,
        translationPl: String,
        example: String,
        nuanceNote: String,
        onDone: (Long) -> Unit = {}
    ) {
        if (term.isBlank()) return
        viewModelScope.launch {
            val examples = if (example.isNotBlank()) listOf(ExampleSentence("Custom", example.trim())) else emptyList()
            val id = repository.addCustomWord(
                term = term,
                partOfSpeech = partOfSpeech,
                cefrLevel = cefrLevel,
                registerTag = registerTag,
                entryType = entryType,
                definitionEn = definitionEn,
                translationPl = translationPl,
                nuanceNote = nuanceNote,
                examples = examples,
                addToSrs = true,
                trackId = defaultTrackIdFor(entryType, cefrLevel)
            )
            onDone(id)
        }
    }

    fun deleteCustomWord(wordId: Long) {
        viewModelScope.launch { repository.deleteCustomWord(wordId) }
    }

    fun updateCustomWord(
        wordId: Long,
        draft: CustomWordEditDraft,
        onResult: (Result<VocabEntryEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            onResult(repository.updateCustomWord(wordId, draft))
        }
    }

    fun addPersonalExample(
        wordId: Long,
        sentence: String,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onResult(repository.appendCustomExample(wordId, "Custom", sentence))
        }
    }

    fun removeExampleFromWord(wordId: Long, sentence: String) {
        viewModelScope.launch {
            repository.removeExample(wordId, sentence)
        }
    }

    fun deleteWritingSubmission(id: Long) {
        viewModelScope.launch {
            repository.deleteWritingSubmission(id)
        }
    }

    fun generateMoreExamplesForWord(wordId: Long) {
        if (enrichDetailJob?.isActive == true && enrichDetailWordId == wordId) return
        enrichDetailJob?.cancel()
        enrichDetailWordId = wordId
        _aiEnrichDetailState.value = lang().pick("Generowanie przykładów zdań...", "Generating fresh examples...")
        val job = viewModelScope.launch {
            repository.appendAiExamples(wordId)
                .onSuccess { added ->
                    if (enrichDetailWordId == wordId) {
                        val exPl = com.engapp.lexiflow.ui.i18n.plPlural(added, "nowy przykład", "nowe przykłady", "nowych przykładów")
                        val exEn = if (added == 1) "fresh AI example" else "fresh AI examples"
                        _aiEnrichDetailState.value = lang().pick(
                            "Dodano $added $exPl AI.",
                            "Added $added $exEn."
                        )
                    }
                }
                .onFailure { err ->
                    if (enrichDetailWordId == wordId) {
                        _aiEnrichDetailState.value = err.message ?: lang().pick(
                            "Nie udało się wygenerować przykładów.",
                            "Failed to generate examples."
                        )
                    }
                }
        }
        enrichDetailJob = job
    }

    fun clearAiEnrichDetailState() {
        enrichDetailJob?.cancel()
        enrichDetailWordId = -1L
        _aiEnrichDetailState.value = null
    }

    fun awardQuizPoints(points: Int = 20) {
        viewModelScope.launch { repository.awardQuizPoints(points) }
    }

    private suspend fun safeTransformSettings(
        transform: (AppSettings) -> AppSettings
    ): AppSettings? = try {
        repository.transformSettings(transform)
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: java.io.IOException) {
        null
    }

    fun recordQuizArenaResult(modeKey: String, score: Int, pointsEarned: Int): Boolean {
        val snapshot = settings.value
        val prevBest = snapshot.quizBestScoresMap()[modeKey] ?: 0
        val isNewRecord = score > prevBest && score > 0
        viewModelScope.launch {
            safeTransformSettings { current ->
                val existing = current.quizBestScoresMap().toMutableMap()
                val currentBest = existing[modeKey] ?: 0
                if (score > currentBest && score > 0) {
                    existing[modeKey] = score
                }
                current.copy(
                    quizBestScoresJson = sharedVmGson.toJson(existing),
                    totalQuizzesCompleted = current.totalQuizzesCompleted + 1
                )
            }
            if (pointsEarned > 0) {
                repository.awardQuizPoints(pointsEarned)
            }
        }
        return isNewRecord
    }

    fun addWordsToSrsQueue(wordIds: List<Long>) {
        val unique = wordIds.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            repository.rescheduleWordsDueNow(unique)
        }
    }

    fun generateCustom3dArt(wordId: Long) {
        if (customArtJob?.isActive == true && customArtWordId == wordId) return
        customArtJob?.cancel()
        customArtWordId = wordId
        _customArtState.value = lang().pick("Generowanie grafiki 3D...", "Generating 3D stylized art...")
        val job = viewModelScope.launch {
            repository.generateCustom3dIllustration(wordId, customArtDir)
                .onSuccess {
                    if (customArtWordId == wordId) {
                        _customArtState.value = lang().pick(
                            "Zapisano własną ilustrację 3D!",
                            "Custom 3D illustration saved!"
                        )
                    }
                }
                .onFailure { err ->
                    if (customArtWordId == wordId) {
                        _customArtState.value = err.message ?: lang().pick(
                            "Nie udało się wygenerować grafiki.",
                            "Image generation failed."
                        )
                    }
                }
        }
        customArtJob = job
    }

    fun clearCustomArtState() {
        customArtJob?.cancel()
        customArtWordId = -1L
        _customArtState.value = null
    }

    fun autoGenerateArtIfNeeded(wordId: Long) {
        val currentSettings = settings.value
        if (!currentSettings.autoGenerateArt || !currentSettings.hasActiveKey()) return
        if (currentSettings.activeProvider != com.engapp.lexiflow.data.local.AiProvider.GEMINI &&
            currentSettings.activeProvider != com.engapp.lexiflow.data.local.AiProvider.OPENAI
        ) return
        val entry = allEntries.value.firstOrNull { it.id == wordId } ?: return
        if (entry.artAssetKey.isNotBlank() || entry.customImagePath.isNotBlank()) return
        if (!autoArtTriggered.add(wordId)) return

        viewModelScope.launch {
            repository.generateCustom3dIllustration(wordId, customArtDir)
        }
    }

    fun startBatchArtGeneration(onlyToLearn: Boolean, limit: Int = 25) {
        if (_artBatchState.value.isRunning) return
        val currentSettings = settings.value
        if (!currentSettings.hasActiveKey()) {
            _artBatchState.value = ArtBatchState(
                error = lang().pick(
                    "Najpierw skonfiguruj klucz API Gemini lub OpenAI w Ustawieniach.",
                    "Configure a Gemini or OpenAI API key in Settings first."
                )
            )
            return
        }
        val scopedPool = activeEntries.value.ifEmpty { allEntries.value }
        val candidates = scopedPool
            .filter { e ->
                e.artAssetKey.isBlank() && e.customImagePath.isBlank() &&
                    (!onlyToLearn || e.knowledgeState == com.engapp.lexiflow.data.local.KnowledgeState.TO_LEARN)
            }
            .sortedWith(
                compareBy<VocabEntryEntity> {
                    if (it.cefrLevel.contains("B", ignoreCase = true)) 0 else 1
                }.thenBy { it.frequencyRank }.thenBy { it.id }
            )
            .let { list -> if (limit > 0) list.take(limit) else list }

        if (candidates.isEmpty()) {
            _artBatchState.value = ArtBatchState(
                error = if (onlyToLearn) {
                    lang().pick(
                        "Wszystkie słowa „Do nauki” mają już dedykowaną grafikę 3D!",
                        "All 'To Learn' words already have unique 3D art!"
                    )
                } else {
                    lang().pick(
                        "Wszystkie hasła mają już dedykowaną grafikę 3D!",
                        "All entries already have unique 3D art!"
                    )
                }
            )
            return
        }

        batchArtJob = viewModelScope.launch {
            _artBatchState.value = ArtBatchState(
                isRunning = true,
                completed = 0,
                total = candidates.size,
                currentTerm = candidates.first().term
            )
            var done = 0
            var lastPath = ""
            var lastError: String? = null
            try {
                for (item in candidates) {
                    _artBatchState.value = ArtBatchState(
                        isRunning = true,
                        completed = done,
                        total = candidates.size,
                        currentTerm = item.term,
                        lastSavedPath = lastPath,
                        error = lastError
                    )
                    val res = repository.generateCustom3dIllustration(item.id, customArtDir)
                    if (res.isSuccess) {
                        done++
                        lastPath = res.getOrNull().orEmpty()
                        lastError = null
                    } else {
                        lastError = "${item.term}: ${res.exceptionOrNull()?.message ?: "failed"}"
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t.message ?: lang().pick("Błąd generowania grafik 3D.", "3D art generation error.")
            } finally {
                _artBatchState.value = ArtBatchState(
                    isRunning = false,
                    completed = done,
                    total = candidates.size,
                    currentTerm = "",
                    lastSavedPath = lastPath,
                    error = lastError
                )
            }
        }
    }

    fun cancelBatchArtGeneration() {
        batchArtJob?.cancel()
        batchArtJob = null
        _artBatchState.value = _artBatchState.value.copy(isRunning = false, currentTerm = "")
    }

    fun warmUpBritishAudio(limit: Int = 40, onlyToLearn: Boolean = false) {
        if (_audioWarmupState.value.isRunning) return
        val mode = if (onlyToLearn) "TO_LEARN" else "TOP"
        _audioWarmupState.value = AudioWarmupState(isRunning = true, total = limit, mode = mode)
        audioWarmupJob?.cancel()
        audioWarmupJob = viewModelScope.launch {
            var lastTotal = limit
            try {
                val result = repository.preCacheUkAudioBatch(
                    audioPlayer = britishAudioPlayer,
                    limit = limit,
                    onlyToLearn = onlyToLearn
                ) { c, p, t, term ->
                    lastTotal = t
                    _audioWarmupState.value = AudioWarmupState(
                        isRunning = true,
                        cached = c,
                        processed = p,
                        total = t,
                        mode = mode,
                        message = lang().pick("Buforowanie: $term", "Caching: $term")
                    )
                }
                lastTotal = result.totalCandidates
                _audioWarmupState.value = AudioWarmupState(
                    isRunning = false,
                    cached = result.cached,
                    processed = result.processed,
                    total = result.totalCandidates,
                    mode = "",
                    message = when {
                        result.totalCandidates == 0 && onlyToLearn -> lang().pick(
                            "Brak pojedynczych słówek w kolejce „Do nauki”.",
                            "No single-word items in your 'To Learn' queue."
                        )
                        result.cached == 0 && result.totalCandidates > 0 -> lang().pick(
                            "Nie znaleziono nagrań MP3 dla ${result.totalCandidates} sprawdzonych słówek (brak sieci lub niedostępne w słowniku).",
                            "No MP3 recordings available for the ${result.totalCandidates} checked words (offline or unavailable)."
                        )
                        else -> lang().pick(
                            "Zapisano offline ${result.cached} z ${result.totalCandidates} brytyjskich nagrań MP3.",
                            "Cached ${result.cached} of ${result.totalCandidates} native British MP3 recordings offline."
                        )
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _audioWarmupState.value = AudioWarmupState(
                    isRunning = false,
                    total = lastTotal,
                    mode = "",
                    message = t.message ?: lang().pick("Błąd buforowania audio.", "Audio caching failed.")
                )
            } finally {
                _audioCacheStats.value = britishAudioPlayer.getCacheStats()
            }
        }
    }

    fun clearDetailBanner() {
        _aiEnrichDetailState.value = null
        _customArtState.value = null
    }

    fun setActiveLevelBand(band: com.engapp.lexiflow.data.local.LevelBand) {
        viewModelScope.launch {
            clearActiveSrsCache()
            repository.setActiveLevelBand(band)
            commuteManager.loadPlaylist(
                commuteState.value.config.playlistMode,
                commuteState.value.config.selectedTrackId
            )
        }
    }

    fun createCustomTrack(title: String, description: String, levelRange: String = activeLevelBand.value.badge) {
        if (title.isBlank()) return
        viewModelScope.launch { repository.createCustomTrack(title, description, levelRange) }
    }

    fun deleteCustomTrack(trackId: String) {
        viewModelScope.launch { repository.deleteCustomTrack(trackId) }
    }

    fun toggleWordInTrack(trackId: String, wordId: Long, include: Boolean) {
        viewModelScope.launch { repository.toggleWordInTrack(trackId, wordId, include) }
    }

    fun bulkImportToTrack(trackId: String, rawText: String, autoFetch: Boolean, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val count = try {
                repository.bulkImportToTrack(trackId, rawText, autoFetch)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                0
            }
            onDone(count)
        }
    }

    fun analyzeWriting(targetWord: VocabEntryEntity?, userSentence: String) {
        if (_writingState.value.isAnalyzing) return
        if (userSentence.isBlank()) {
            _writingState.value = WritingUiState(error = lang().pick("Najpierw napisz zdanie.", "Write a sentence first."))
            return
        }
        _writingState.value = WritingUiState(isAnalyzing = true)
        viewModelScope.launch {
            try {
                val evaluation = repository.evaluateAndSaveWriting(targetWord, userSentence)
                _writingState.value = WritingUiState(latestEvaluation = evaluation)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _writingState.value = WritingUiState(
                    error = t.message ?: lang().pick("Nie udało się przeanalizować zdania.", "Could not evaluate sentence.")
                )
            }
        }
    }

    fun clearWritingResult() {
        _writingState.value = WritingUiState()
    }

    fun saveSettings(updated: AppSettings, allowApiKeyOverwrite: Boolean = false) {
        viewModelScope.launch {
            try {
                repository.saveSettings(updated, allowApiKeyOverwrite = allowApiKeyOverwrite)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: com.engapp.lexiflow.data.local.KeystoreEncryptionException) {
                _settingsTestState.value = SettingsTestState(
                    isTesting = false,
                    message = lang().pick(
                        "Nie udało się zaszyfrować klucza API (błąd Android Keystore).",
                        "Could not encrypt API key (Android Keystore error)."
                    ),
                    isError = true
                )
            }
        }
    }

    fun saveAllAiConfigs(
        draft: com.engapp.lexiflow.data.local.AppSettings,
        dirtyKeyProviders: Set<com.engapp.lexiflow.data.local.AiProvider> = emptySet(),
        draftVersion: Int? = null,
        showSavedFeedback: Boolean = false,
        onResult: (Boolean) -> Unit = {}
    ) {
        val overlaySnap = _aiDraftOverlay.value
        viewModelScope.launch {
            try {
                val saved = repository.updateAllAiConfigs(
                    draft = draft,
                    dirtyKeyProviders = dirtyKeyProviders,
                    activeProviderOverride = overlaySnap.activeProvider,
                    dirtyModelProviders = overlaySnap.editedModels.keys,
                    dirtyCustomBaseUrl = overlaySnap.customBaseUrl != null
                )
                // Wait briefly until persistedSettings reflects the saved snapshot to avoid a 1-frame flicker
                kotlinx.coroutines.withTimeoutOrNull(1_500L) {
                    persistedSettings.filterNotNull().first { p ->
                        p.activeProvider == saved.activeProvider &&
                            p.geminiModel == saved.geminiModel &&
                            p.claudeModel == saved.claudeModel &&
                            p.openAiModel == saved.openAiModel &&
                            p.customModel == saved.customModel &&
                            p.customBaseUrl == saved.customBaseUrl &&
                            p.geminiApiKey == saved.geminiApiKey &&
                            p.claudeApiKey == saved.claudeApiKey &&
                            p.openAiApiKey == saved.openAiApiKey &&
                            p.customApiKey == saved.customApiKey
                    }
                }
                val cur = _aiDraftOverlay.value
                if (draftVersion == null || cur.version == draftVersion) {
                    _aiDraftOverlay.value = AiDraftOverlay(version = cur.version)
                }
                if (showSavedFeedback) {
                    _settingsTestState.value = SettingsTestState(
                        isTesting = false,
                        message = lang().pick("Zapisano konfigurację AI.", "AI configuration saved."),
                        isError = false
                    )
                }
                onResult(true)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: com.engapp.lexiflow.data.local.KeystoreEncryptionException) {
                _settingsTestState.value = SettingsTestState(
                    isTesting = false,
                    message = lang().pick(
                        "Nie udało się zaszyfrować klucza API w Android Keystore.",
                        "Could not encrypt API key in Android Keystore."
                    ),
                    isError = true
                )
                onResult(false)
            } catch (t: Throwable) {
                _settingsTestState.value = SettingsTestState(
                    isTesting = false,
                    message = t.message ?: lang().pick(
                        "Nie udało się zapisać konfiguracji AI.",
                        "Could not save AI configuration."
                    ),
                    isError = true
                )
                onResult(false)
            }
        }
    }

    fun saveAiConfig(
        provider: com.engapp.lexiflow.data.local.AiProvider,
        apiKey: String,
        model: String,
        customBaseUrl: String?,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.updateAiProviderConfig(provider, apiKey, model, customBaseUrl)
                onResult(true)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: com.engapp.lexiflow.data.local.KeystoreEncryptionException) {
                _settingsTestState.value = SettingsTestState(
                    isTesting = false,
                    message = lang().pick(
                        "Nie udało się zaszyfrować klucza API (błąd Android Keystore).",
                        "Could not encrypt API key (Android Keystore error)."
                    ),
                    isError = true
                )
                onResult(false)
            }
        }
    }

    fun updateSettingsField(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            try {
                safeTransformSettings(transform)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: com.engapp.lexiflow.data.local.KeystoreEncryptionException) {
                _settingsTestState.value = SettingsTestState(
                    isTesting = false,
                    message = lang().pick(
                        "Nie udało się zaszyfrować klucza API (błąd Android Keystore).",
                        "Could not encrypt API key (Android Keystore error)."
                    ),
                    isError = true
                )
            }
        }
    }

    fun setAppLanguage(lang: AppLang) {
        viewModelScope.launch {
            safeTransformSettings { it.copy(appLanguage = lang.code) }
        }
    }

    fun setTextScale(scale: Float) {
        val clamped = com.engapp.lexiflow.ui.theme.TextScalePreset.clamp(scale)
        viewModelScope.launch {
            safeTransformSettings { it.copy(textScale = clamped) }
        }
    }

    fun cycleTextScale(): com.engapp.lexiflow.ui.theme.TextScalePreset {
        val next = com.engapp.lexiflow.ui.theme.TextScalePreset.next(settings.value.textScale)
        viewModelScope.launch {
            safeTransformSettings { it.copy(textScale = next.scale) }
        }
        return next
    }

    fun saveProfile(
        profile: UserProfile,
        accent: String? = null,
        dailyPointGoal: Int? = null,
        appLanguage: String? = null
    ) {
        val prevBand = activeLevelBand.value
        val cleanProfile = ProfileCatalog.sanitizeProfile(profile)
        val newBand = cleanProfile.resolvedLevelBand()
        viewModelScope.launch {
            safeTransformSettings { current ->
                current.copy(
                    profile = cleanProfile,
                    accent = accent ?: current.accent,
                    dailyPointGoal = dailyPointGoal ?: current.dailyPointGoal,
                    appLanguage = appLanguage ?: current.appLanguage
                )
            }
            if (newBand != prevBand) {
                clearActiveSrsCache()
                commuteManager.loadPlaylist(
                    commuteState.value.config.playlistMode,
                    commuteState.value.config.selectedTrackId
                )
            }
        }
    }

    fun testAiConnection(candidate: AppSettings) {
        testAiJob?.cancel()
        _settingsTestState.value = SettingsTestState(isTesting = true)
        testAiJob = viewModelScope.launch {
            repository.testAiConnection(candidate)
                .onSuccess { msg ->
                    _settingsTestState.value = SettingsTestState(isTesting = false, message = msg, isError = false)
                }
                .onFailure { err ->
                    _settingsTestState.value = SettingsTestState(
                        isTesting = false,
                        message = err.message ?: lang().pick("Połączenie nie powiodło się.", "Connection failed."),
                        isError = true
                    )
                }
        }
    }

    fun clearSettingsTest() {
        testAiJob?.cancel()
        testAiJob = null
        _settingsTestState.value = SettingsTestState()
    }

    suspend fun buildBackupExport(): BackupExportResult = repository.exportBackupV4()

    fun reportBackupExported(result: BackupExportResult, viaShare: Boolean) {
        val kb = ((result.sizeBytes + 512) / 1024).coerceAtLeast(1)
        _backupFeedback.value = BackupFeedbackState.Exported(
            sizeKb = kb,
            trackedWords = result.trackedWordsCount,
            customWords = result.customWordsCount,
            studyDays = result.studyDaysCount,
            viaShare = viaShare
        )
    }

    fun reportBackupError(detail: String) {
        _backupFeedback.value = BackupFeedbackState.Error(detail)
    }

    fun exportBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val result = repository.exportBackupV4()
                reportBackupExported(result, viaShare = false)
                onReady(result.json)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                reportBackupError(t.message ?: lang().pick("Błąd eksportu kopii zapasowej.", "Backup export failed."))
            }
        }
    }

    fun importBackup(rawJson: String) {
        viewModelScope.launch {
            repository.importBackupDetailed(rawJson)
                .onSuccess { summary ->
                    clearActiveSrsCache()
                    commuteManager.loadPlaylist(
                        commuteState.value.config.playlistMode,
                        commuteState.value.config.selectedTrackId
                    )
                    _backupFeedback.value = BackupFeedbackState.Restored(summary)
                }
                .onFailure { err ->
                    _backupFeedback.value = BackupFeedbackState.Error(
                        err.message ?: lang().pick("Nieprawidłowy plik kopii zapasowej.", "Invalid backup file.")
                    )
                }
        }
    }

    fun clearBackupFeedback() {
        _backupFeedback.value = null
    }

    fun commuteStartOrResume() {
        speakJob?.cancel()
        speakJob = null
        stopArticleNarration()
        commuteManager.startOrResume()
    }
    fun commutePause() = commuteManager.pause()
    fun commuteTogglePlayPause() {
        val s = commuteState.value
        if (s.isPlaying && !s.isPaused) commutePause() else commuteStartOrResume()
    }
    fun commuteNext() = commuteManager.next()
    fun commutePrevious() = commuteManager.previous()
    fun commuteStop() = commuteManager.stopSession()
    fun commuteSetPlaylist(mode: CommutePlaylistMode, trackId: String? = null) {
        viewModelScope.launch { commuteManager.loadPlaylist(mode, trackId) }
    }
    fun commuteSetSleepTimer(minutes: Int) = commuteManager.setSleepTimer(minutes)
    fun commuteMarkCurrentKnown() = commuteManager.markCurrentWordKnown()
    fun commuteMarkCurrentHard() = commuteManager.markCurrentWordHard()
    fun commuteUpdateConfig(transform: (CommuteConfig) -> CommuteConfig) = commuteManager.updateConfig(transform)

    fun startRoleplaySession(scenario: RoleplayScenario, customMissionWords: List<VocabEntryEntity> = emptyList()) {
        roleplayJob?.cancel()
        roleplayJob = null
        roleplaySessionToken++
        val mission = if (customMissionWords.isNotEmpty()) {
            customMissionWords.distinctBy { it.id }.take(4)
        } else {
            val scenarioBand = when (scenario.levelBand) {
                "B1–B2" -> com.engapp.lexiflow.data.local.LevelBand.B1_B2
                "C1–C2" -> com.engapp.lexiflow.data.local.LevelBand.C1_C2
                else -> activeLevelBand.value
            }
            val scopedAll = allEntries.value.filter { scenarioBand.matchesEntry(it) }.ifEmpty { activeEntries.value.ifEmpty { allEntries.value } }
            val scopedToLearn = toLearnEntries.value.filter { scenarioBand.matchesEntry(it) }
            RoleplayEngine.pickMissionWords(
                toLearn = scopedToLearn,
                allEntries = scopedAll,
                scenario = scenario,
                count = 4,
                seed = (System.currentTimeMillis() % 10_000L).toInt()
            )
        }
        val opening = RoleplayMessage(
            id = "p_0",
            fromUser = false,
            text = scenario.openingLineEn
        )
        val autoSpeak = _roleplayState.value.autoSpeakPartner
        _roleplayState.value = RoleplayUiState(
            activeScenario = scenario,
            missionWords = mission,
            messages = listOf(opening),
            autoSpeakPartner = autoSpeak
        )
        if (autoSpeak) {
            speak(scenario.openingLineEn)
        }
    }

    fun startCustomRoleplaySession(
        title: String,
        roleTitle: String,
        registerBadge: String,
        setting: String,
        missionWords: List<VocabEntryEntity> = emptyList()
    ) {
        val customScenario = RoleplayEngine.createCustomScenario(
            title = title,
            roleTitle = roleTitle,
            registerBadge = registerBadge,
            setting = setting,
            levelBand = activeLevelBand.value.badge
        )
        startRoleplaySession(customScenario, missionWords)
    }

    fun deleteRoleplayHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteRoleplayHistory(id) }
    }

    private suspend fun persistRoleplayHistory(state: RoleplayUiState, scenario: RoleplayScenario, summary: String, avgScore: Double, turns: Int) {
        if (turns <= 0) return
        repository.saveRoleplayHistory(
            RoleplayHistoryEntity(
                scenarioId = scenario.id,
                scenarioTitle = scenario.title,
                roleTitle = scenario.roleTitle,
                registerBadge = scenario.registerBadge,
                isCustomScenario = scenario.isCustom,
                missionWordsJson = encodeStrings(state.missionWords.map { it.term }),
                usedWordsJson = encodeStrings(state.usedTerms.toList()),
                transcriptJson = RoleplayEngine.encodeTranscript(state.messages),
                turnsCompleted = turns,
                averageScore = avgScore,
                summaryText = summary,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    fun sendRoleplayMessage(rawText: String) {
        val text = rawText.trim()
        val s = _roleplayState.value
        val scenario = s.activeScenario ?: return
        if (text.isBlank() || s.isSending || s.isCompleted) return

        val nextTurn = s.turnNumber + 1
        val uniqueSuffix = System.nanoTime()
        val userMsgId = "u_${nextTurn}_$uniqueSuffix"
        val userMsg = RoleplayMessage(id = userMsgId, fromUser = true, text = text)
        val historyWithUser = s.messages + userMsg
        val token = roleplaySessionToken

        _roleplayState.value = s.copy(
            messages = historyWithUser,
            isSending = true,
            error = null,
            lastFailedMessage = null
        )

        roleplayJob?.cancel()
        roleplayJob = viewModelScope.launch {
            try {
                val result = repository.runRoleplayTurn(
                    scenario = scenario,
                    missionWords = s.missionWords,
                    alreadyUsedTerms = s.usedTerms,
                    history = s.messages,
                    userMessage = text,
                    turnNumber = nextTurn,
                    maxTurns = s.maxTurns
                )
                if (token != roleplaySessionToken || _roleplayState.value.isCompleted) return@launch
                val updatedUsed = s.usedTerms + result.newlyUsedTargets
                val updatedMessages = historyWithUser.map { m ->
                    if (m.id == userMsgId) m.copy(
                        microFeedbackPl = result.microFeedbackPl,
                        c2Upgrade = result.c2RewriteSuggestion,
                        usedTargets = result.newlyUsedTargets,
                        turnScore = result.turnScore
                    ) else m
                } + RoleplayMessage(
                    id = "p_${nextTurn}_$uniqueSuffix",
                    fromUser = false,
                    text = result.partnerReplyEn
                )

                val userScores = updatedMessages.filter { it.fromUser && it.turnScore > 0 }.map { it.turnScore }
                val avg = if (userScores.isNotEmpty()) userScores.average() else 0.0
                val finished = nextTurn >= s.maxTurns

                _roleplayState.value = _roleplayState.value.copy(
                    usedTerms = updatedUsed,
                    messages = updatedMessages,
                    turnNumber = nextTurn,
                    isSending = false,
                    isCompleted = finished,
                    averageScore = avg,
                    providerUsed = result.providerUsed,
                    sessionSummaryPl = if (finished) {
                        result.sessionSummaryPl.ifBlank {
                            settings.value.resolvedLang().pick(
                                "Ukończono scenę „${scenario.title}”! Wykorzystano ${updatedUsed.size}/${s.missionWords.size} słów z misji.",
                                "Completed “${scenario.title}”! Used ${updatedUsed.size}/${s.missionWords.size} mission words."
                            )
                        }
                    } else ""
                )

                if (finished) {
                    val finalSummary = _roleplayState.value.sessionSummaryPl
                    repository.awardQuizPoints(35 + updatedUsed.size * 10)
                    persistRoleplayHistory(_roleplayState.value, scenario, finalSummary, avg, nextTurn)
                    feedbackEngine.levelUp()
                } else {
                    feedbackEngine.click()
                }
                if (_roleplayState.value.autoSpeakPartner) {
                    speak(result.partnerReplyEn)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (token == roleplaySessionToken) {
                    val cur = _roleplayState.value
                    _roleplayState.value = cur.copy(
                        messages = cur.messages.filterNot { it.id == userMsgId },
                        isSending = false,
                        error = t.message ?: lang().pick("Nie udało się przetworzyć odpowiedzi.", "Failed to process reply."),
                        lastFailedMessage = text
                    )
                }
            }
        }
    }

    fun clearRoleplayError() {
        _roleplayState.value = _roleplayState.value.copy(error = null)
    }

    fun finishRoleplayEarly() {
        val s = _roleplayState.value
        val scenario = s.activeScenario ?: return
        if (s.isCompleted) return
        roleplayJob?.cancel()
        roleplayJob = null
        roleplaySessionToken++
        val userScores = s.messages.filter { it.fromUser && it.turnScore > 0 }.map { it.turnScore }
        val avg = if (userScores.isNotEmpty()) userScores.average() else 0.0
        val summary = settings.value.resolvedLang().pick(
            "Zakończono dialog „${scenario.title}”. Wykorzystano ${s.usedTerms.size}/${s.missionWords.size} słów z misji.",
            "Finished “${scenario.title}” dialogue. Used ${s.usedTerms.size}/${s.missionWords.size} mission words."
        )
        val updatedState = s.copy(
            isCompleted = true,
            isSending = false,
            averageScore = avg,
            sessionSummaryPl = summary
        )
        _roleplayState.value = updatedState
        if (s.turnNumber > 0) {
            viewModelScope.launch {
                repository.awardQuizPoints(15 + s.usedTerms.size * 10)
                persistRoleplayHistory(updatedState, scenario, summary, avg, s.turnNumber)
            }
        }
    }

    fun toggleRoleplayAutoSpeak() {
        _roleplayState.value = _roleplayState.value.copy(autoSpeakPartner = !_roleplayState.value.autoSpeakPartner)
    }

    fun syncRoleplayMissionToSrs() {
        val s = _roleplayState.value
        if (s.srsSynced) return
        val usedIds = s.missionWords.filter { it.term in s.usedTerms }.map { it.id }
        if (usedIds.isEmpty()) return
        _roleplayState.value = s.copy(srsSynced = true)
        viewModelScope.launch {
            repository.markMissionWordsPractised(usedIds)
        }
    }

    fun resetRoleplay() {
        roleplayJob?.cancel()
        roleplayJob = null
        roleplaySessionToken++
        _roleplayState.value = RoleplayUiState(autoSpeakPartner = _roleplayState.value.autoSpeakPartner)
    }

    fun isSpeechRecognitionAvailable(): Boolean = speechInputManager.isAvailable()

    fun startSpeechListening(sessionId: String, localeTag: String = "en-GB") {
        pauseCommuteIfActive()
        stopArticleNarration()
        speakJob?.cancel()
        speakJob = null
        britishAudioPlayer.stop()
        shadowingRecorder.stopAll()
        speechInputManager.startListening(sessionId = sessionId, localeTag = localeTag, lang = lang())
    }

    fun stopSpeechListening() = speechInputManager.stopListening()

    fun cancelSpeechListening() = speechInputManager.cancel()

    fun clearSpeechResult() = speechInputManager.clearResult()

    fun toggleShadowingRecording(ownerKey: String) {
        if (shadowingRecorder.state.value.isRecording) {
            shadowingRecorder.stopRecording(lang())
        } else {
            pauseCommuteIfActive()
            stopArticleNarration()
            speakJob?.cancel()
            speakJob = null
            britishAudioPlayer.stop()
            speechInputManager.cancel()
            shadowingRecorder.startRecording(ownerKey = ownerKey, lang = lang())
        }
    }

    fun playShadowingUserRecording(ownerKey: String) {
        pauseCommuteIfActive()
        stopArticleNarration()
        speakJob?.cancel()
        speakJob = null
        speechInputManager.cancel()
        shadowingRecorder.playUserRecording(ownerKey = ownerKey, lang = lang())
    }

    fun compareShadowingWithNative(
        ownerKey: String,
        entry: VocabEntryEntity?,
        text: String,
        slow: Boolean = false
    ) {
        pauseCommuteIfActive()
        stopArticleNarration()
        speakJob?.cancel()
        speakJob = null
        val current = settings.value
        val targetAccent = if (current.accent.equals("US", ignoreCase = true)) "US" else "UK"
        val resolvedVoice = if (targetAccent == "US") current.usVoiceName else current.ukVoiceName
        val shouldRandomize = targetAccent == "UK" && current.randomizeUkVoice && current.ukVoiceName.isBlank()
        speechInputManager.cancel()
        shadowingRecorder.compareWithNative(
            ownerKey = ownerKey,
            entry = entry,
            text = text,
            accent = targetAccent,
            speechRate = current.speechRate,
            slow = slow,
            preferNativeUkMp3 = targetAccent == "UK" && current.preferNativeUkAudio,
            preferredUkVoiceName = resolvedVoice,
            lang = current.resolvedLang(),
            randomizeUkVoice = shouldRandomize
        )
    }

    fun stopVoiceSession() {
        speakJob?.cancel()
        speakJob = null
        stopArticleNarration()
        speechInputManager.cancel()
        shadowingRecorder.stopAll()
    }

    fun toggleFavorite(wordId: Long) {
        viewModelScope.launch { repository.toggleFavorite(wordId) }
    }

    fun saveUserNote(wordId: Long, note: String) {
        viewModelScope.launch { repository.updateUserNote(wordId, note) }
    }

    fun saveArticleToLibrary(
        title: String,
        source: String,
        sourceUrl: String,
        body: String,
        onSaved: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.saveArticle(title, source, sourceUrl, body)
            if (id > 0L) onSaved(id)
        }
    }

    fun toggleArticleRead(articleId: Long, isRead: Boolean) {
        viewModelScope.launch { repository.toggleArticleRead(articleId, isRead) }
    }

    fun syncQuizCorrectToSrs(wordIds: List<Long>, onDone: (Int) -> Unit = {}) {
        if (wordIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.syncQuizCorrectWordsToSrs(wordIds)
            onDone(count)
        }
    }

    fun completeDailyChallenge(basePoints: Int, onDone: (bonusAwarded: Boolean) -> Unit = {}) {
        val today = LocalDate.now().toEpochDay()
        viewModelScope.launch {
            var awardedBonus = false
            safeTransformSettings { current ->
                if (current.lastDailyChallengeDay < today) {
                    awardedBonus = true
                    current.copy(lastDailyChallengeDay = today)
                } else {
                    current
                }
            }
            val total = basePoints + if (awardedBonus) 50 else 0
            if (total > 0) repository.awardQuizPoints(total)
            if (awardedBonus) feedbackEngine.levelUp() else feedbackEngine.success()
            onDone(awardedBonus)
        }
    }

    suspend fun exportCsvText(onlyToLearn: Boolean = true): Pair<String, Int> =
        repository.exportCsvText(onlyToLearn)

    fun importCsvText(rawText: String, onDone: (CsvImportSummary) -> Unit) {
        viewModelScope.launch {
            val summary = try {
                repository.importCsvText(rawText)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                CsvImportSummary(inserted = 0, skippedExisting = 0, skippedInvalid = 0)
            }
            onDone(summary)
        }
    }

    fun deleteSavedArticle(articleId: Long) {
        viewModelScope.launch { repository.deleteSavedArticle(articleId) }
    }

    fun startArticleNarration(
        paragraphs: List<String>,
        startIndex: Int = 0,
        speed: Float = _articleAudioState.value.speed
    ) {
        if (paragraphs.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, paragraphs.lastIndex)
        if (paragraphs.drop(safeStart).none { it.isNotBlank() }) return
        val clampedSpeed = speed.coerceIn(0.75f, 1.3f)
        articleAudioJob?.cancel()
        speakJob?.cancel()
        speakJob = null
        pauseCommuteIfActive()
        speechInputManager.cancel()
        shadowingRecorder.stopAll()
        britishAudioPlayer.stop()
        val launchedJob = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val myJob = coroutineContext[kotlinx.coroutines.Job]
            _articleAudioState.value = ArticleAudioState(
                isPlaying = true,
                activeParagraphIndex = safeStart,
                totalParagraphs = paragraphs.size,
                speed = clampedSpeed
            )
            try {
                val appSettings = settings.value
                for (idx in safeStart until paragraphs.size) {
                    val text = paragraphs[idx].trim()
                    if (text.isEmpty()) continue
                    _articleAudioState.value = ArticleAudioState(
                        isPlaying = true,
                        activeParagraphIndex = idx,
                        totalParagraphs = paragraphs.size,
                        speed = clampedSpeed
                    )
                    val articleAccent = if (appSettings.accent.equals("US", ignoreCase = true)) "US" else "UK"
                    val articleVoice = if (articleAccent == "US") appSettings.usVoiceName else appSettings.ukVoiceName
                    britishAudioPlayer.speakAndAwait(
                        entry = null,
                        text = text,
                        accent = articleAccent,
                        speechRate = clampedSpeed,
                        slow = false,
                        preferNativeUkMp3 = false,
                        preferredUkVoiceName = articleVoice,
                        manageAudioFocus = true,
                        randomizeUkVoice = (articleAccent == "UK" && appSettings.randomizeUkVoice && appSettings.ukVoiceName.isBlank())
                    )
                    if (idx < paragraphs.lastIndex) {
                        kotlinx.coroutines.delay(350L)
                    }
                }
            } finally {
                if (articleAudioJob === myJob) {
                    _articleAudioState.value = ArticleAudioState(
                        isPlaying = false,
                        activeParagraphIndex = -1,
                        totalParagraphs = paragraphs.size,
                        speed = clampedSpeed
                    )
                }
            }
        }
        articleAudioJob = launchedJob
        launchedJob.start()
    }

    fun setArticleNarrationSpeed(paragraphs: List<String>, newSpeed: Float) {
        val clamped = newSpeed.coerceIn(0.75f, 1.3f)
        val cur = _articleAudioState.value
        if (cur.isPlaying && cur.activeParagraphIndex >= 0 && paragraphs.isNotEmpty()) {
            startArticleNarration(paragraphs, cur.activeParagraphIndex, clamped)
        } else {
            _articleAudioState.value = cur.copy(speed = clamped)
        }
    }

    fun stopArticleNarration() {
        val wasActive = articleAudioJob != null || _articleAudioState.value.isPlaying
        articleAudioJob?.cancel()
        articleAudioJob = null
        if (wasActive) {
            britishAudioPlayer.stop()
        }
        _articleAudioState.value = _articleAudioState.value.copy(
            isPlaying = false,
            activeParagraphIndex = -1
        )
    }

    data class ActiveSrsCache(
        val key: String,
        val initialQueue: List<VocabEntryEntity>,
        val session: com.engapp.lexiflow.domain.ReviewSessionState,
        val selectedMode: com.engapp.lexiflow.domain.PracticeMode,
        val lastUndo: ReviewUndoSnapshot?
    )

    var activeSrsCache: ActiveSrsCache? = null

    fun clearActiveSrsCache(key: String? = null) {
        if (key == null || activeSrsCache?.key == key) {
            activeSrsCache = null
        }
    }

    override fun onCleared() {
        audioWarmupJob?.cancel()
        audioWarmupJob = null
        stopVoiceSession()
        super.onCleared()
    }

    class Factory(
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LexiViewModel(
                container.repository,
                container.ttsSpeaker,
                container.britishAudioPlayer,
                { container.articleWebFetcher },
                container.commuteManager,
                container.speechInputManager,
                container.shadowingRecorder,
                { container.customArtDir },
                container.feedbackEngine,
                container.billingManager
            ) as T
        }
    }
}

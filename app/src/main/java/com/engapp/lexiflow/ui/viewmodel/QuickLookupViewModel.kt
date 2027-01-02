package com.engapp.lexiflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.engapp.lexiflow.AppContainer
import com.engapp.lexiflow.commute.CommuteSessionManager
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.remote.AiWordEnrichment
import com.engapp.lexiflow.data.remote.DictionaryLookupResult
import com.engapp.lexiflow.domain.BritishAudioPlayer
import com.engapp.lexiflow.domain.LexiRepository
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QuickLookupViewModel(
    private val repository: LexiRepository,
    private val britishAudioPlayer: BritishAudioPlayer,
    private val commuteManager: CommuteSessionManager? = null
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val proAccessState: StateFlow<com.engapp.lexiflow.domain.ProAccessState> = settings
        .map { s ->
            com.engapp.lexiflow.domain.TrialAndProPolicy.evaluate(
                isProUnlocked = s.proUnlocked,
                trialStartedAtMs = s.trialStartedAtMs,
                lastSeenAtMs = s.trialLastSeenAtMs
            )
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            com.engapp.lexiflow.domain.ProAccessState.TrialActive(
                daysRemaining = com.engapp.lexiflow.domain.TrialAndProPolicy.TRIAL_DURATION_DAYS,
                hoursRemaining = com.engapp.lexiflow.domain.TrialAndProPolicy.TRIAL_DURATION_DAYS * 24,
                trialEndsAtMs = System.currentTimeMillis() + com.engapp.lexiflow.domain.TrialAndProPolicy.TRIAL_DURATION_MS
            )
        )

    val allEntriesOrNull: StateFlow<List<VocabEntryEntity>?> = repository.allEntriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val allEntries: StateFlow<List<VocabEntryEntity>> = repository.allEntriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            try {
                repository.ensureSeeded()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Throwable) {
            }
        }
    }

    private val _lookupState = MutableStateFlow(LookupUiState())
    val lookupState: StateFlow<LookupUiState> = _lookupState.asStateFlow()

    private var lookupJob: Job? = null
    private var speakJob: Job? = null

    private fun lang(): AppLang = settings.value.resolvedLang()

    fun clearLookupState() {
        lookupJob?.cancel()
        lookupJob = null
        _lookupState.value = LookupUiState()
    }

    fun lookupOnline(term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        lookupJob?.cancel()
        _lookupState.value = LookupUiState(isLoading = true)
        lookupJob = viewModelScope.launch {
            repository.lookupOnline(clean)
                .onSuccess { dict ->
                    _lookupState.value = LookupUiState(isLoading = false, dictResult = dict)
                }
                .onFailure { err ->
                    _lookupState.value = LookupUiState(
                        isLoading = false,
                        error = err.message ?: lang().pick("Nie znaleziono hasła.", "Lookup failed.")
                    )
                }
        }
    }

    fun enrichWithAi(term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        lookupJob?.cancel()
        val current = _lookupState.value
        _lookupState.value = current.copy(isLoading = true, error = null)
        lookupJob = viewModelScope.launch {
            repository.enrichWithAi(clean)
                .onSuccess { ai ->
                    _lookupState.value = _lookupState.value.copy(
                        isLoading = false,
                        aiResult = ai,
                        error = null
                    )
                }
                .onFailure { err ->
                    _lookupState.value = _lookupState.value.copy(
                        isLoading = false,
                        error = err.message ?: lang().pick("Błąd wzbogacania AI.", "AI enrichment failed.")
                    )
                }
        }
    }

    fun setKnowledgeState(wordId: Long, state: String) {
        viewModelScope.launch {
            repository.setKnowledgeState(wordId, state)
        }
    }

    private fun defaultCefrForActiveBand(): String =
        if (settings.value.profile.resolvedLevelBand() == LevelBand.B1_B2) "B2" else "C1"

    fun saveDictionaryResult(result: DictionaryLookupResult, polishTranslation: String, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val cefr = defaultCefrForActiveBand()
            val id = repository.addCustomWord(
                term = result.term,
                partOfSpeech = result.partOfSpeech,
                cefrLevel = cefr,
                registerTag = "Neutral",
                entryType = EntryType.WORD,
                definitionEn = result.definitionEn,
                translationPl = polishTranslation.ifBlank { lang().pick("(do uzupełnienia)", "(to be added)") },
                phoneticUk = result.phonetic,
                phoneticUs = result.phonetic,
                audioUkUrl = result.audioUkUrl,
                examples = result.examples,
                synonyms = result.synonyms,
                addToSrs = true,
                trackId = defaultTrackIdFor(EntryType.WORD, cefr)
            )
            _lookupState.value = _lookupState.value.copy(savedWordId = id)
            if (id > 0L) onSaved(id)
        }
    }

    fun saveAiEnrichment(result: AiWordEnrichment, extraExample: ExampleSentence? = null, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveAiEnrichment(result, addToSrs = true, extraExample = extraExample)
            _lookupState.value = _lookupState.value.copy(savedWordId = id)
            if (id > 0L) onSaved(id)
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
            if (id > 0L) onSaved(id)
        }
    }

    fun speak(text: String, accent: String? = null, slow: Boolean = false, entry: VocabEntryEntity? = null) {
        val current = settings.value
        val resolvedAccent = if ((accent ?: current.accent).equals("US", ignoreCase = true)) "US" else "UK"
        val voice = if (resolvedAccent == "US") current.usVoiceName else current.ukVoiceName
        speakJob?.cancel()
        commuteManager?.let { cm ->
            if (cm.state.value.isPlaying || cm.state.value.holdsAudioSession) {
                cm.pause()
            } else if (cm.isStarting()) {
                cm.stopSession()
            }
        }
        speakJob = viewModelScope.launch {
            britishAudioPlayer.speakWordOrPhrase(
                entry = entry,
                text = text,
                accent = resolvedAccent,
                speechRate = current.speechRate,
                slow = slow,
                preferNativeUkMp3 = current.preferNativeUkAudio,
                preferredUkVoiceName = voice,
                randomizeUkVoice = (resolvedAccent == "UK" && current.randomizeUkVoice && current.ukVoiceName.isBlank())
            )
        }
    }

    companion object {
        internal fun defaultTrackIdFor(entryType: String, cefr: String): String {
            val isB = cefr.contains("B", ignoreCase = true)
            return when (entryType) {
                EntryType.IDIOM -> if (isB) "b1_b2_idioms" else "native_idioms"
                EntryType.PHRASAL_VERB -> if (isB) "b1_b2_phrasals" else "phrasal_mastery"
                else -> if (isB) "b1_b2_core" else "cpe_core"
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return QuickLookupViewModel(
                repository = container.repository,
                britishAudioPlayer = container.britishAudioPlayer,
                commuteManager = container.commuteManager
            ) as T
        }
    }
}

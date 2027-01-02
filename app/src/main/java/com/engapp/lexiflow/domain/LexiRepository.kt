package com.engapp.lexiflow.domain

import androidx.core.graphics.scale
import androidx.room.withTransaction
import com.engapp.lexiflow.data.local.AiProvider
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.BackupPayload
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.KnowledgeStats
import com.engapp.lexiflow.data.local.LexiFlowDao
import com.engapp.lexiflow.data.local.LexiFlowDatabase
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.RoleplayHistoryEntity
import com.engapp.lexiflow.data.local.SavedArticleEntity
import com.engapp.lexiflow.data.local.SeedImporter
import com.engapp.lexiflow.data.local.SettingsStore
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.TrackEntity
import com.engapp.lexiflow.data.local.TrackWithProgress
import com.engapp.lexiflow.data.local.TrackWordCrossRef
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.WritingSubmissionEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.remote.AiService
import com.engapp.lexiflow.data.remote.AiWordEnrichment
import com.engapp.lexiflow.data.remote.DictionaryLookupResult
import com.engapp.lexiflow.data.remote.FreeDictionaryClient
import com.engapp.lexiflow.data.remote.WritingEvaluation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

class LexiRepository(
    private val database: LexiFlowDatabase,
    private val dao: LexiFlowDao,
    private val seedImporter: SeedImporter,
    private val settingsStore: SettingsStore,
    private val freeDictionaryClient: FreeDictionaryClient,
    private val aiService: AiService,
    private val onDataMutated: () -> Unit = {},
    private val onSettingsUpdated: (AppSettings) -> Unit = {}
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val clockPulseFlow = MutableStateFlow(System.currentTimeMillis())

    private val minuteTickerFlow: Flow<Long> = flow {
        while (currentCoroutineContext().isActive) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    val minuteClockFlow: Flow<Long> = combine(clockPulseFlow, minuteTickerFlow) { pulse, tick ->
        maxOf(pulse, tick)
    }

    fun refreshTimeDependentStats() {
        clockPulseFlow.value = System.currentTimeMillis()
    }

    private val _catalogReadyFlow = MutableStateFlow(false)
    val catalogReadyFlow: StateFlow<Boolean> = _catalogReadyFlow.asStateFlow()

    suspend fun ensureSeeded() {
        seedImporter.syncSeedCatalog()
        _catalogReadyFlow.value = true
    }

    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow
    val allEntriesFlow: Flow<List<VocabEntryEntity>> = dao.observeAllEntries()
        .shareIn(repoScope, SharingStarted.WhileSubscribed(5_000L, replayExpirationMillis = 0L), replay = 1)

    suspend fun getAllEntriesOnce(): List<VocabEntryEntity> = withContext(Dispatchers.IO) {
        dao.getAllEntriesOnce()
    }
    val toLearnFlow: Flow<List<VocabEntryEntity>> = dao.observeToLearnEntries()
    val unseenFlow: Flow<List<VocabEntryEntity>> = dao.observeUnseenEntries()
    val idiomsAndPhrasalsFlow: Flow<List<VocabEntryEntity>> = dao.observeIdiomsAndPhrasals()
    val writingHistoryFlow: Flow<List<WritingSubmissionEntity>> = dao.observeWritingSubmissions()
    val studyLogsFlow: Flow<List<StudyLogEntity>> = dao.observeStudyLogs()
    val allCrossRefsFlow: Flow<List<TrackWordCrossRef>> = dao.observeAllCrossRefs()
    val savedArticlesFlow: Flow<List<SavedArticleEntity>> = dao.observeSavedArticles()
    val roleplayHistoryFlow: Flow<List<RoleplayHistoryEntity>> = dao.observeRoleplayHistory()

    fun observeDueEntries(nowMillis: Long = System.currentTimeMillis()): Flow<List<VocabEntryEntity>> =
        dao.observeDueEntries(nowMillis)

    fun observeEntryById(wordId: Long): Flow<VocabEntryEntity?> = dao.observeEntryById(wordId)
    fun observeTrackById(trackId: String): Flow<TrackEntity?> = dao.observeTrackById(trackId)
    fun observeEntriesForTrack(trackId: String): Flow<List<VocabEntryEntity>> = dao.observeEntriesForTrack(trackId)
    fun observeTrackIdsForWord(wordId: Long): Flow<List<String>> = dao.observeTrackIdsForWord(wordId)

    val knowledgeStatsFlow: Flow<KnowledgeStats> = combine(
        allEntriesFlow,
        studyLogsFlow,
        settingsFlow.map { it.dailyPointGoal to it.profile.resolvedLevelBand() }.distinctUntilChanged(),
        combine(clockPulseFlow, minuteTickerFlow) { pulse, tick -> maxOf(pulse, tick) }
    ) { entries, logs, (dailyPointGoal, activeBand), clockNow ->
        val scopedEntries = entries.filter { activeBand.matchesEntry(it) }.ifEmpty { entries }
        val now = maxOf(clockNow, System.currentTimeMillis())
        val todayEpoch = LocalDate.now().toEpochDay()
        val known = scopedEntries.count { it.knowledgeState == KnowledgeState.KNOWN }
        val toLearn = scopedEntries.count { it.knowledgeState == KnowledgeState.TO_LEARN }
        val unseen = scopedEntries.count { it.knowledgeState == KnowledgeState.UNSEEN }
        val dueNow = scopedEntries.count { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= now }
        val todayLog = logs.firstOrNull { it.epochDay == todayEpoch }
        KnowledgeStats(
            total = scopedEntries.size,
            known = known,
            toLearn = toLearn,
            unseen = unseen,
            dueNow = dueNow,
            todayReviews = todayLog?.reviewsDone ?: 0,
            todayWriting = todayLog?.writingDone ?: 0,
            todayPoints = todayLog?.pointsEarned ?: 0,
            totalPoints = logs.sumOf { it.pointsEarned },
            dailyPointGoal = dailyPointGoal,
            streakDays = calculateStreak(logs, todayEpoch)
        )
    }.flowOn(Dispatchers.Default)

    val tracksWithProgressFlow: Flow<List<TrackWithProgress>> = combine(
        dao.observeAllTracks(),
        allCrossRefsFlow,
        allEntriesFlow
    ) { tracks, crossRefs, entries ->
        val entryMap = entries.associateBy { it.id }
        val grouped = crossRefs.groupBy { it.trackId }
        tracks.map { track ->
            val words = grouped[track.id].orEmpty().mapNotNull { entryMap[it.wordId] }
            TrackWithProgress(
                track = track,
                totalCount = words.size,
                knownCount = words.count { it.knowledgeState == KnowledgeState.KNOWN },
                learningCount = words.count { it.knowledgeState == KnowledgeState.TO_LEARN }
            )
        }
    }.flowOn(Dispatchers.Default)

    suspend fun saveSettings(settings: AppSettings, allowApiKeyOverwrite: Boolean = false) {
        settingsStore.updateSettings(settings, allowApiKeyOverwrite = allowApiKeyOverwrite)
        onSettingsUpdated(settings)
    }

    suspend fun transformSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        val updated = settingsStore.transformSettings(transform)
        onSettingsUpdated(updated)
        return updated
    }

    fun retryKeystoreDecryptIfNeeded() = settingsStore.retryKeystoreDecryptIfNeeded()

    suspend fun updateAllAiConfigs(
        draft: AppSettings,
        dirtyKeyProviders: Set<AiProvider> = emptySet(),
        activeProviderOverride: AiProvider? = null,
        dirtyModelProviders: Set<AiProvider>? = null,
        dirtyCustomBaseUrl: Boolean? = null
    ): AppSettings {
        val updated = settingsStore.updateAllAiConfigs(
            draft = draft,
            dirtyKeyProviders = dirtyKeyProviders,
            activeProviderOverride = activeProviderOverride,
            dirtyModelProviders = dirtyModelProviders,
            dirtyCustomBaseUrl = dirtyCustomBaseUrl
        )
        onSettingsUpdated(updated)
        return updated
    }

    suspend fun updateAiProviderConfig(
        provider: AiProvider,
        apiKey: String,
        model: String,
        customBaseUrl: String?
    ): AppSettings {
        val updated = settingsStore.updateAiProviderConfig(provider, apiKey, model, customBaseUrl)
        onSettingsUpdated(updated)
        return updated
    }

    suspend fun setKnowledgeState(wordId: Long, newState: String) {
        var changed = false
        database.withTransaction {
            val entry = dao.getEntryById(wordId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            val updated = when (newState) {
                KnowledgeState.TO_LEARN -> {
                    if (entry.knowledgeState != KnowledgeState.TO_LEARN) {
                        incrementTodayLog(pointsDelta = 10)
                    }
                    entry.copy(
                        knowledgeState = KnowledgeState.TO_LEARN,
                        srsNextReviewAt = if (entry.srsNextReviewAt <= 0L || entry.knowledgeState != KnowledgeState.TO_LEARN) now else entry.srsNextReviewAt
                    )
                }
                KnowledgeState.KNOWN -> {
                    incrementTodayLog(
                        wordsLearnedDelta = if (entry.knowledgeState != KnowledgeState.KNOWN) 1 else 0,
                        pointsDelta = if (entry.knowledgeState != KnowledgeState.KNOWN) 10 else 0
                    )
                    entry.copy(knowledgeState = KnowledgeState.KNOWN)
                }
                else -> entry.copy(
                    knowledgeState = KnowledgeState.UNSEEN,
                    srsIntervalDays = 0,
                    srsRepetitions = 0,
                    srsNextReviewAt = 0L
                )
            }
            dao.updateEntry(updated)
            changed = true
        }
        if (changed) onDataMutated()
    }

    suspend fun undoTriageDecision(
        wordId: Long,
        previousState: String,
        previousNextReviewAt: Long,
        previousIntervalDays: Int,
        previousRepetitions: Int,
        pointsDelta: Int,
        wordsLearnedDelta: Int,
        recordedEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        var changed = false
        database.withTransaction {
            val entry = dao.getEntryById(wordId) ?: return@withTransaction
            val restored = entry.copy(
                knowledgeState = previousState,
                srsNextReviewAt = previousNextReviewAt,
                srsIntervalDays = previousIntervalDays,
                srsRepetitions = previousRepetitions
            )
            dao.updateEntry(restored)
            if (pointsDelta > 0 || wordsLearnedDelta > 0) {
                val log = dao.getStudyLog(recordedEpochDay)
                if (log != null) {
                    dao.upsertStudyLog(
                        log.copy(
                            pointsEarned = (log.pointsEarned - pointsDelta).coerceAtLeast(0),
                            wordsLearned = (log.wordsLearned - wordsLearnedDelta).coerceAtLeast(0)
                        )
                    )
                }
            }
            changed = true
        }
        if (changed) onDataMutated()
    }

    private suspend fun getEntriesByIdsChunked(ids: List<Long>): Map<Long, VocabEntryEntity> {
        val unique = ids.distinct()
        if (unique.isEmpty()) return emptyMap()
        val map = LinkedHashMap<Long, VocabEntryEntity>(unique.size)
        unique.chunked(500).forEach { chunk ->
            dao.getEntriesByIds(chunk).forEach { map[it.id] = it }
        }
        return map
    }

    suspend fun queueWordsForSrsNoPoints(wordIds: List<Long>) {
        if (wordIds.isEmpty()) return
        var changed = false
        database.withTransaction {
            val now = System.currentTimeMillis()
            val entryMap = getEntriesByIdsChunked(wordIds)
            val toUpdate = mutableListOf<VocabEntryEntity>()
            wordIds.distinct().forEach { id ->
                val entry = entryMap[id] ?: return@forEach
                toUpdate.add(
                    entry.copy(
                        knowledgeState = KnowledgeState.TO_LEARN,
                        srsNextReviewAt = if (entry.srsNextReviewAt <= 0L || entry.knowledgeState != KnowledgeState.TO_LEARN) now else entry.srsNextReviewAt
                    )
                )
            }
            if (toUpdate.isNotEmpty()) {
                dao.updateEntries(toUpdate)
                changed = true
            }
        }
        if (changed) onDataMutated()
    }

    suspend fun recordSrsReview(
        wordId: Long,
        quality: ReviewQuality,
        nowMillis: Long = System.currentTimeMillis(),
        fuzzSeed: Long = nowMillis + wordId * 31L,
        recordedEpochDay: Long = LocalDate.now().toEpochDay()
    ): VocabEntryEntity? {
        var updated: VocabEntryEntity? = null
        database.withTransaction {
            val entry = dao.getEntryById(wordId) ?: return@withTransaction
            val currentState = SrsState(
                easeFactor = entry.srsEaseFactor,
                intervalDays = entry.srsIntervalDays,
                repetitions = entry.srsRepetitions,
                lapses = entry.srsLapses,
                nextReviewAt = entry.srsNextReviewAt
            )
            val wasKnown = entry.knowledgeState == KnowledgeState.KNOWN
            val next = SrsScheduler.schedule(
                current = currentState,
                quality = quality,
                nowMillis = nowMillis,
                applyFuzz = true,
                fuzzSeed = fuzzSeed
            )
            val stayKnown = wasKnown && (quality == ReviewQuality.GOOD || quality == ReviewQuality.EASY)
            val promotedToKnown = stayKnown || (next.repetitions >= 4 && next.intervalDays >= 21)
            val saved = entry.copy(
                knowledgeState = if (promotedToKnown) KnowledgeState.KNOWN else KnowledgeState.TO_LEARN,
                srsEaseFactor = next.easeFactor,
                srsIntervalDays = next.intervalDays,
                srsRepetitions = next.repetitions,
                srsLapses = next.lapses,
                srsNextReviewAt = next.nextReviewAt
            )
            dao.updateEntry(saved)
            val points = when (quality) {
                ReviewQuality.AGAIN -> 5
                ReviewQuality.HARD -> 10
                ReviewQuality.GOOD -> 15
                ReviewQuality.EASY -> 20
            }
            incrementTodayLog(
                epochDay = recordedEpochDay,
                reviewsDelta = 1,
                wordsLearnedDelta = if (promotedToKnown && entry.knowledgeState != KnowledgeState.KNOWN) 1 else 0,
                pointsDelta = points
            )
            updated = saved
        }
        if (updated != null) onDataMutated()
        return updated
    }

    suspend fun undoSrsReview(
        previousEntry: VocabEntryEntity,
        pointsDelta: Int,
        wasPromotedToKnown: Boolean,
        recordedEpochDay: Long = LocalDate.now().toEpochDay()
    ) {
        var changed = false
        database.withTransaction {
            val current = dao.getEntryById(previousEntry.id) ?: return@withTransaction
            dao.updateEntry(
                current.copy(
                    knowledgeState = previousEntry.knowledgeState,
                    srsEaseFactor = previousEntry.srsEaseFactor,
                    srsIntervalDays = previousEntry.srsIntervalDays,
                    srsRepetitions = previousEntry.srsRepetitions,
                    srsLapses = previousEntry.srsLapses,
                    srsNextReviewAt = previousEntry.srsNextReviewAt
                )
            )
            val log = dao.getStudyLog(recordedEpochDay)
            if (log != null) {
                dao.upsertStudyLog(
                    log.copy(
                        reviewsDone = (log.reviewsDone - 1).coerceAtLeast(0),
                        wordsLearned = (log.wordsLearned - if (wasPromotedToKnown) 1 else 0).coerceAtLeast(0),
                        pointsEarned = (log.pointsEarned - pointsDelta).coerceAtLeast(0)
                    )
                )
            }
            changed = true
        }
        if (changed) onDataMutated()
    }

    suspend fun rescheduleWordDueNow(wordId: Long) {
        rescheduleWordsDueNow(listOf(wordId))
    }

    suspend fun rescheduleWordsDueNow(wordIds: List<Long>) {
        val unique = wordIds.distinct()
        if (unique.isEmpty()) return
        var changed = false
        database.withTransaction {
            val now = System.currentTimeMillis()
            val entryMap = getEntriesByIdsChunked(unique)
            val updates = mutableListOf<VocabEntryEntity>()
            for (id in unique) {
                val entry = entryMap[id] ?: continue
                updates.add(
                    entry.copy(
                        knowledgeState = KnowledgeState.TO_LEARN,
                        srsNextReviewAt = now
                    )
                )
            }
            if (updates.isNotEmpty()) {
                dao.updateEntries(updates)
                changed = true
            }
        }
        if (changed) onDataMutated()
    }

    suspend fun resetWordSrs(wordId: Long) {
        var changed = false
        database.withTransaction {
            val entry = dao.getEntryById(wordId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            dao.updateEntry(
                entry.copy(
                    knowledgeState = KnowledgeState.TO_LEARN,
                    srsEaseFactor = 2.5,
                    srsIntervalDays = 0,
                    srsRepetitions = 0,
                    srsLapses = 0,
                    srsNextReviewAt = now
                )
            )
            changed = true
        }
        if (changed) onDataMutated()
    }

    suspend fun addCustomWord(
        term: String,
        partOfSpeech: String,
        cefrLevel: String,
        registerTag: String,
        entryType: String,
        definitionEn: String,
        translationPl: String,
        nuanceNote: String = "",
        phoneticUk: String = "",
        phoneticUs: String = "",
        audioUkUrl: String = "",
        collocations: List<String> = emptyList(),
        examples: List<ExampleSentence> = emptyList(),
        synonyms: List<String> = emptyList(),
        etymology: String = "",
        visualScene: String = "prism",
        visualMetaphor: String = "",
        addToSrs: Boolean = true,
        trackId: String? = null
    ): Long {
        val cleanTerm = term.trim()
        val now = System.currentTimeMillis()
        val defaultCefr = if (settingsFlow.first().profile.resolvedLevelBand() == com.engapp.lexiflow.data.local.LevelBand.B1_B2) "B2" else "C1"
        val wordId = database.withTransaction {
            val existing = dao.getEntryByTerm(cleanTerm)
            val id = if (existing != null) {
                if (addToSrs && existing.knowledgeState == KnowledgeState.UNSEEN) {
                    dao.updateEntry(
                        existing.copy(
                            knowledgeState = KnowledgeState.TO_LEARN,
                            srsNextReviewAt = if (existing.srsNextReviewAt <= 0L) now else existing.srsNextReviewAt
                        )
                    )
                }
                existing.id
            } else {
                dao.upsertEntry(
                    VocabEntryEntity(
                        term = cleanTerm,
                        phoneticUk = phoneticUk,
                        phoneticUs = phoneticUs,
                        audioUkUrl = audioUkUrl.takeIf { BackupCodec.isValidSyntacticPublicHttpsUrl(it) }.orEmpty(),
                        partOfSpeech = partOfSpeech.ifBlank { "noun" },
                        cefrLevel = cefrLevel.ifBlank { defaultCefr },
                        registerTag = registerTag.ifBlank { "Neutral" },
                        entryType = entryType,
                        definitionEn = definitionEn.ifBlank { "Custom vocabulary item." },
                        translationPl = translationPl.ifBlank { cleanTerm },
                        nuanceNote = nuanceNote,
                        collocationsJson = encodeStrings(collocations),
                        examplesJson = encodeExamples(examples),
                        synonymsJson = encodeStrings(synonyms),
                        etymology = etymology,
                        visualScene = visualScene.ifBlank { "prism" },
                        visualMetaphor = visualMetaphor,
                        knowledgeState = if (addToSrs) KnowledgeState.TO_LEARN else KnowledgeState.UNSEEN,
                        srsNextReviewAt = if (addToSrs) now else 0L,
                        isCustom = true,
                        createdAt = now
                    )
                )
            }
            if (!trackId.isNullOrBlank()) {
                val targetTrack = dao.getAllTracksOnce().firstOrNull { it.id == trackId }
                if (targetTrack != null) {
                    val canAssign = existing == null || existing.isCustom || !targetTrack.isBuiltIn
                    if (canAssign) {
                        dao.insertCrossRef(TrackWordCrossRef(trackId = trackId, wordId = id))
                    }
                }
            }
            id
        }
        onDataMutated()
        return wordId
    }

    suspend fun saveAiEnrichment(
        enriched: AiWordEnrichment,
        addToSrs: Boolean = true,
        extraExample: ExampleSentence? = null
    ): Long {
        val cleanTerm = enriched.term.trim()
        val entryType = when {
            enriched.partOfSpeech.contains("idiom", ignoreCase = true) -> EntryType.IDIOM
            enriched.partOfSpeech.contains("phrasal", ignoreCase = true) -> EntryType.PHRASAL_VERB
            else -> EntryType.WORD
        }
        val combinedExamples = if (extraExample != null && extraExample.sentence.isNotBlank()) {
            (listOf(extraExample) + enriched.examples).distinctBy { it.sentence.trim().lowercase() }
        } else {
            enriched.examples
        }
        val savedId = database.withTransaction {
            val existing = dao.getEntryByTerm(cleanTerm)
            if (existing != null) {
                val updated = existing.copy(
                    knowledgeState = if (addToSrs && existing.knowledgeState == KnowledgeState.UNSEEN) KnowledgeState.TO_LEARN else existing.knowledgeState,
                    srsNextReviewAt = if (addToSrs && existing.knowledgeState == KnowledgeState.UNSEEN) System.currentTimeMillis() else existing.srsNextReviewAt,
                    phoneticUk = enriched.phoneticUk.ifBlank { existing.phoneticUk },
                    phoneticUs = enriched.phoneticUs.ifBlank { existing.phoneticUs },
                    definitionEn = enriched.definitionEn.ifBlank { existing.definitionEn },
                    translationPl = enriched.translationPl.ifBlank { existing.translationPl },
                    nuanceNote = enriched.nuanceNote.ifBlank { existing.nuanceNote },
                    collocationsJson = if (enriched.collocations.isNotEmpty()) encodeStrings(enriched.collocations) else existing.collocationsJson,
                    examplesJson = if (combinedExamples.isNotEmpty()) {
                        encodeExamples((combinedExamples + existing.examples()).distinctBy { it.sentence.trim().lowercase() })
                    } else existing.examplesJson,
                    synonymsJson = if (enriched.synonyms.isNotEmpty()) encodeStrings(enriched.synonyms) else existing.synonymsJson,
                    etymology = enriched.etymology.ifBlank { existing.etymology }
                )
                dao.updateEntry(updated)
                existing.id
            } else {
                val now = System.currentTimeMillis()
                val activeBand = settingsFlow.first().profile.resolvedLevelBand()
                val defaultCefr = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) "B2" else "C1"
                val newId = dao.upsertEntry(
                    VocabEntryEntity(
                        term = cleanTerm,
                        phoneticUk = enriched.phoneticUk,
                        phoneticUs = enriched.phoneticUs,
                        partOfSpeech = enriched.partOfSpeech.ifBlank { "noun" },
                        cefrLevel = enriched.cefrLevel.ifBlank { defaultCefr },
                        registerTag = enriched.registerTag.ifBlank { "Neutral" },
                        entryType = entryType,
                        definitionEn = enriched.definitionEn.ifBlank { "Custom vocabulary item." },
                        translationPl = enriched.translationPl.ifBlank { cleanTerm },
                        nuanceNote = enriched.nuanceNote,
                        collocationsJson = encodeStrings(enriched.collocations),
                        examplesJson = encodeExamples(combinedExamples),
                        synonymsJson = encodeStrings(enriched.synonyms),
                        etymology = enriched.etymology,
                        visualScene = "prism",
                        knowledgeState = if (addToSrs) KnowledgeState.TO_LEARN else KnowledgeState.UNSEEN,
                        srsNextReviewAt = if (addToSrs) now else 0L,
                        isCustom = true,
                        createdAt = now
                    )
                )
                val isB = enriched.cefrLevel.contains("B", ignoreCase = true)
                val trackId = when (entryType) {
                    EntryType.IDIOM -> if (isB) "b1_b2_idioms" else "native_idioms"
                    EntryType.PHRASAL_VERB -> if (isB) "b1_b2_phrasals" else "phrasal_mastery"
                    else -> if (isB) "b1_b2_core" else "cpe_core"
                }
                dao.insertCrossRef(TrackWordCrossRef(trackId = trackId, wordId = newId))
                newId
            }
        }
        onDataMutated()
        return savedId
    }

    suspend fun appendCustomExample(
        wordId: Long,
        contextLabel: String,
        sentence: String
    ): Boolean {
        val updated = database.withTransaction {
            val entry = dao.getEntryById(wordId) ?: return@withTransaction false
            val next = CustomEntryEditor.appendPersonalExample(entry, sentence, contextLabel) ?: return@withTransaction false
            dao.updateEntry(next)
            true
        }
        if (updated) onDataMutated()
        return updated
    }

    suspend fun addBulkToLearnWithContext(
        wordIds: List<Long>,
        sentenceByWordId: Map<Long, String>
    ): Int {
        if (wordIds.isEmpty()) return 0
        var newlyQueued = 0
        var changed = false
        database.withTransaction {
            val now = System.currentTimeMillis()
            val entryMap = getEntriesByIdsChunked(wordIds)
            val toUpdate = mutableListOf<VocabEntryEntity>()

            for (id in wordIds.distinct()) {
                val entry = entryMap[id] ?: continue
                val articleSentence = sentenceByWordId[id]?.trim().orEmpty()
                val existingEx = entry.examples()
                val mergedExamples = if (articleSentence.length >= 6 &&
                    existingEx.none { it.sentence.trim().equals(articleSentence, ignoreCase = true) }
                ) {
                    listOf(ExampleSentence("Article", articleSentence)) + existingEx
                } else {
                    existingEx
                }

                if (entry.knowledgeState == KnowledgeState.UNSEEN) {
                    newlyQueued++
                    toUpdate.add(
                        entry.copy(
                            knowledgeState = KnowledgeState.TO_LEARN,
                            srsNextReviewAt = now,
                            examplesJson = encodeExamples(mergedExamples)
                        )
                    )
                } else if (mergedExamples.size > existingEx.size) {
                    toUpdate.add(entry.copy(examplesJson = encodeExamples(mergedExamples)))
                }
            }

            if (toUpdate.isNotEmpty()) {
                dao.updateEntries(toUpdate)
                changed = true
            }
            if (newlyQueued > 0) {
                incrementTodayLog(pointsDelta = (newlyQueued * 5).coerceAtMost(50))
                changed = true
            }
        }
        if (changed) {
            onDataMutated()
        }
        return newlyQueued
    }

    suspend fun deleteCustomWord(wordId: Long) {
        var deletedPath = ""
        var deleted = false
        database.withTransaction {
            val entry = dao.getEntryById(wordId) ?: return@withTransaction
            if (entry.isCustom) {
                deletedPath = entry.customImagePath
                dao.deleteCrossRefsForWord(wordId)
                dao.deleteEntry(wordId)
                deleted = true
            }
        }
        if (deletedPath.isNotBlank()) {
            runCatching { java.io.File(deletedPath).delete() }
        }
        if (deleted) onDataMutated()
    }

    suspend fun updateCustomWord(wordId: Long, draft: CustomWordEditDraft): Result<VocabEntryEntity> {
        val result = database.withTransaction {
            val existing = dao.getEntryById(wordId)
                ?: return@withTransaction Result.failure(IllegalArgumentException("Entry not found."))
            if (!existing.isCustom) {
                return@withTransaction Result.failure(IllegalArgumentException("Only custom entries can be edited."))
            }
            val conflicting = dao.getEntryByTerm(draft.term.trim())
            val existingLower = if (conflicting != null && conflicting.id != existing.id) {
                setOf(conflicting.term.trim().lowercase())
            } else {
                emptySet()
            }
            when (CustomEntryEditor.validate(draft, existingLower, existing.term)) {
                EditValidationError.EMPTY_TERM ->
                    return@withTransaction Result.failure(IllegalArgumentException("EMPTY_TERM"))
                EditValidationError.EMPTY_MEANING ->
                    return@withTransaction Result.failure(IllegalArgumentException("EMPTY_MEANING"))
                EditValidationError.DUPLICATE_TERM ->
                    return@withTransaction Result.failure(IllegalArgumentException("DUPLICATE_TERM"))
                null -> Unit
            }
            val updated = CustomEntryEditor.applyEdit(existing, draft)
            try {
                dao.updateEntry(updated)
                Result.success(updated)
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                Result.failure(IllegalArgumentException("DUPLICATE_TERM", e))
            }
        }
        if (result.isSuccess) onDataMutated()
        return result
    }

    suspend fun removeExample(wordId: Long, sentence: String): Boolean {
        val removed = database.withTransaction {
            val existing = dao.getEntryById(wordId) ?: return@withTransaction false
            val updated = CustomEntryEditor.removeExample(existing, sentence) ?: return@withTransaction false
            dao.updateEntry(updated)
            true
        }
        if (removed) onDataMutated()
        return removed
    }

    suspend fun deleteWritingSubmission(id: Long) {
        dao.deleteWritingSubmission(id)
    }

    suspend fun toggleFavorite(wordId: Long): Boolean = database.withTransaction {
        val entry = dao.getEntryById(wordId) ?: return@withTransaction false
        val next = !entry.isFavorite
        dao.updateFavorite(wordId, next)
        next
    }

    suspend fun updateUserNote(wordId: Long, note: String) {
        dao.updateUserNote(wordId, note.trim().take(500))
    }

    suspend fun saveArticle(
        title: String,
        source: String,
        sourceUrl: String,
        body: String
    ): Long {
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) return -1L
        return database.withTransaction {
            val existing = dao.getAllSavedArticlesOnce()
                .firstOrNull { it.body.trim() == cleanBody }
            if (existing != null) {
                existing.id
            } else {
                dao.insertSavedArticle(
                    SavedArticleEntity(
                        title = title.trim().ifBlank { "Saved Article" },
                        source = source.trim(),
                        sourceUrl = sourceUrl.trim(),
                        body = cleanBody,
                        isRead = false,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun toggleArticleRead(articleId: Long, isRead: Boolean) {
        dao.updateArticleRead(articleId, isRead)
    }

    suspend fun deleteSavedArticle(articleId: Long) {
        dao.deleteSavedArticle(articleId)
    }

    suspend fun saveRoleplayHistory(item: RoleplayHistoryEntity): Long =
        dao.insertRoleplayHistory(item)

    suspend fun deleteRoleplayHistory(id: Long) {
        dao.deleteRoleplayHistory(id)
    }

    suspend fun syncQuizCorrectWordsToSrs(wordIds: List<Long>): Int {
        if (wordIds.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val toUpdate = mutableListOf<VocabEntryEntity>()
        database.withTransaction {
            val entryMap = getEntriesByIdsChunked(wordIds)
            for (id in wordIds.distinct()) {
                val entry = entryMap[id] ?: continue
                if (entry.knowledgeState != KnowledgeState.TO_LEARN) continue
                val currentState = SrsState(
                    easeFactor = entry.srsEaseFactor,
                    intervalDays = entry.srsIntervalDays,
                    repetitions = entry.srsRepetitions,
                    lapses = entry.srsLapses,
                    nextReviewAt = entry.srsNextReviewAt
                )
                // Light SRS nudge: only advance if due or still in early repetitions
                if (entry.srsNextReviewAt <= now + SrsScheduler.ONE_DAY_MS || entry.srsRepetitions < 2) {
                    val next = SrsScheduler.schedule(
                        current = currentState,
                        quality = ReviewQuality.GOOD,
                        nowMillis = now,
                        applyFuzz = true,
                        fuzzSeed = now + id * 17L
                    )
                    val promotedToKnown = next.repetitions >= 4 && next.intervalDays >= 21
                    toUpdate.add(
                        entry.copy(
                            knowledgeState = if (promotedToKnown) KnowledgeState.KNOWN else KnowledgeState.TO_LEARN,
                            srsEaseFactor = next.easeFactor,
                            srsIntervalDays = next.intervalDays,
                            srsRepetitions = next.repetitions,
                            srsLapses = next.lapses,
                            srsNextReviewAt = next.nextReviewAt
                        )
                    )
                }
            }
            if (toUpdate.isNotEmpty()) dao.updateEntries(toUpdate)
        }
        if (toUpdate.isNotEmpty()) onDataMutated()
        return toUpdate.size
    }

    suspend fun exportCsvText(onlyToLearn: Boolean = true): Pair<String, Int> = withContext(Dispatchers.IO) {
        val s = settingsFlow.first()
        val activeBand = s.profile.resolvedLevelBand()
        val all = dao.getAllEntriesOnce()
        val scoped = all.filter { activeBand.matchesEntry(it) }.ifEmpty { all }
        val chosen = if (onlyToLearn) {
            scoped.filter { it.knowledgeState == KnowledgeState.TO_LEARN }.ifEmpty { scoped.take(100) }
        } else {
            scoped
        }
        CsvVocabCodec.exportToCsv(chosen, accent = s.accent) to chosen.size
    }

    suspend fun importCsvText(rawText: String): CsvImportSummary = withContext(Dispatchers.IO) {
        val activeBand = settingsFlow.first().profile.resolvedLevelBand()
        val defaultCefr = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) "B2" else "C1"
        val parsed = CsvVocabCodec.parseCsvOrTsvDetailed(rawText, defaultCefr = defaultCefr)
        val rows = parsed.rows
        if (rows.isEmpty()) return@withContext CsvImportSummary(0, 0, parsed.skippedInvalid)
        var inserted = 0
        var skippedExisting = 0
        val skippedInvalid = parsed.skippedInvalid
        database.withTransaction {
            val existingTerms = dao.getAllEntriesOnce()
                .map { it.term.trim().lowercase() }
                .toMutableSet()
            val now = System.currentTimeMillis()
            val candidates = mutableListOf<VocabEntryEntity>()

            for (row in rows) {
                val key = row.term.trim().lowercase()
                if (key.isEmpty() || key in existingTerms) {
                    skippedExisting++
                    continue
                }
                val examples = if (row.exampleSentence.isNotBlank()) {
                    listOf(ExampleSentence("Custom", row.exampleSentence))
                } else emptyList()
                val entryType = if (row.term.contains(' ')) EntryType.PHRASAL_VERB else EntryType.WORD
                candidates.add(
                    VocabEntryEntity(
                        term = row.term.trim(),
                        phoneticUk = row.phoneticUk.ifBlank { row.phoneticUs },
                        phoneticUs = row.phoneticUs.ifBlank { row.phoneticUk },
                        partOfSpeech = "word",
                        cefrLevel = row.cefrLevel.ifBlank { defaultCefr },
                        registerTag = "Neutral",
                        entryType = entryType,
                        definitionEn = row.definitionEn.ifBlank { "Imported from CSV/Anki deck." },
                        translationPl = row.translationPl.ifBlank { row.term.trim() },
                        collocationsJson = encodeStrings(row.collocations),
                        examplesJson = encodeExamples(examples),
                        userNote = row.userNote,
                        knowledgeState = KnowledgeState.TO_LEARN,
                        srsNextReviewAt = now,
                        isCustom = true,
                        createdAt = now
                    )
                )
                existingTerms.add(key)
            }
            if (candidates.isNotEmpty()) {
                val results = dao.insertEntriesIgnore(candidates)
                results.forEach { id -> if (id == -1L) skippedExisting++ else inserted++ }
            }
        }
        if (inserted > 0) onDataMutated()
        CsvImportSummary(inserted, skippedExisting, skippedInvalid)
    }

    suspend fun setActiveLevelBand(band: com.engapp.lexiflow.data.local.LevelBand) {
        val allowedIds = dao.getAllTracksOnce()
            .filter { band.matchesTrack(it) }
            .map { it.id }
            .toSet()
        transformSettings { current ->
            val prunedFocus = current.profile.focusTrackIds.filter { it in allowedIds }
            val nextFocus = prunedFocus.ifEmpty {
                ProfileCatalog.suggestedTrackIdsFor(current.profile.learningGoal, band)
            }
            val clean = ProfileCatalog.sanitizeProfile(
                current.profile.copy(
                    activeLevelBand = band.key,
                    focusTrackIds = nextFocus
                )
            )
            current.copy(profile = clean)
        }
        onDataMutated()
    }

    suspend fun createCustomTrack(title: String, description: String, levelRange: String = "B1–C2"): String {
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val lang = settingsFlow.first().resolvedLang()
        dao.upsertTrack(
            TrackEntity(
                id = id,
                title = title.trim(),
                description = description.trim().ifBlank {
                    lang.pick("Osobista kolekcja słownictwa", "Personal vocabulary collection")
                },
                levelRange = levelRange,
                iconName = "bookmark",
                isBuiltIn = false
            )
        )
        return id
    }

    suspend fun deleteCustomTrack(trackId: String) {
        database.withTransaction {
            dao.deleteCrossRefsForCustomTrack(trackId)
            dao.deleteCustomTrack(trackId)
        }
        onDataMutated()
    }

    suspend fun toggleWordInTrack(trackId: String, wordId: Long, include: Boolean) {
        if (include) {
            dao.insertCrossRef(TrackWordCrossRef(trackId, wordId))
        } else {
            dao.deleteCrossRef(trackId, wordId)
        }
    }

    suspend fun bulkImportToTrack(
        trackId: String,
        rawText: String,
        autoFetchDefinitions: Boolean
    ): Int = withContext(Dispatchers.IO) {
        val initialSettings = settingsFlow.first()
        val lang = initialSettings.resolvedLang()
        val activeBand = initialSettings.profile.resolvedLevelBand()
        val defaultCefr = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) "B2" else "C1"
        val targetTrack = dao.getAllTracksOnce().firstOrNull { it.id == trackId } ?: return@withContext 0
        val allowBuiltInLink = !targetTrack.isBuiltIn

        val terms = rawText
            .split(Regex("[\\n,;]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        if (terms.isEmpty()) return@withContext 0

        data class PreparedWord(
            val term: String,
            val existing: VocabEntryEntity?,
            val defEn: String = "",
            val phonetic: String = "",
            val pos: String = "noun",
            val examples: List<ExampleSentence> = emptyList(),
            val synonyms: List<String> = emptyList()
        )

        val existingMap = dao.getAllEntriesOnce().associateBy { it.term.trim().lowercase() }
        var fetchBudget = if (autoFetchDefinitions) 20 else 0
        val prepared = mutableListOf<PreparedWord>()
        for (term in terms) {
            currentCoroutineContext().ensureActive()
            val existing = existingMap[term.lowercase()]
            if (existing != null) {
                prepared.add(PreparedWord(term = term, existing = existing))
                continue
            }
            var defEn = lang.pick(
                "Dodano przez import masowy — użyj Edytuj lub AI, aby uzupełnić definicję.",
                "Added via bulk import — tap Edit or AI enrich to add full nuance."
            )
            var phonetic = ""
            var pos = "noun"
            var examples = emptyList<ExampleSentence>()
            var synonyms = emptyList<String>()

            if (fetchBudget > 0) {
                fetchBudget--
                freeDictionaryClient.lookup(term, lang).onSuccess { res ->
                    defEn = res.definitionEn
                    phonetic = res.phonetic
                    pos = res.partOfSpeech
                    examples = res.examples
                    synonyms = res.synonyms
                }
            }
            prepared.add(
                PreparedWord(
                    term = term,
                    existing = null,
                    defEn = defEn,
                    phonetic = phonetic,
                    pos = pos,
                    examples = examples,
                    synonyms = synonyms
                )
            )
        }

        var importedCount = 0
        database.withTransaction {
            val liveTrack = dao.getAllTracksOnce().firstOrNull { it.id == trackId } ?: return@withTransaction
            val liveAllowBuiltInLink = !liveTrack.isBuiltIn
            val now = System.currentTimeMillis()
            for (item in prepared) {
                val liveExisting = dao.getEntryByTerm(item.term)
                if (liveExisting != null) {
                    if (liveAllowBuiltInLink || liveExisting.isCustom) {
                        dao.insertCrossRef(TrackWordCrossRef(trackId = trackId, wordId = liveExisting.id))
                        importedCount++
                    }
                    continue
                }
                val entry = VocabEntryEntity(
                    term = item.term,
                    phoneticUk = item.phonetic,
                    phoneticUs = item.phonetic,
                    partOfSpeech = item.pos,
                    cefrLevel = defaultCefr,
                    registerTag = "Neutral",
                    entryType = if (item.term.contains(" ")) EntryType.PHRASAL_VERB else EntryType.WORD,
                    definitionEn = item.defEn,
                    translationPl = lang.pick("(do uzupełnienia)", "(to be added)"),
                    examplesJson = encodeExamples(item.examples),
                    synonymsJson = encodeStrings(item.synonyms),
                    knowledgeState = KnowledgeState.TO_LEARN,
                    srsNextReviewAt = now,
                    isCustom = true
                )
                val insertedId = dao.insertEntryIgnore(entry)
                if (insertedId > 0L) {
                    dao.insertCrossRef(TrackWordCrossRef(trackId = trackId, wordId = insertedId))
                    importedCount++
                } else {
                    val found = dao.getEntryByTerm(item.term)
                    if (found != null && (liveAllowBuiltInLink || found.isCustom)) {
                        dao.insertCrossRef(TrackWordCrossRef(trackId = trackId, wordId = found.id))
                        importedCount++
                    }
                }
            }
        }
        if (importedCount > 0) onDataMutated()
        importedCount
    }

    suspend fun lookupOnline(term: String): Result<DictionaryLookupResult> {
        val lang = settingsFlow.first().resolvedLang()
        return freeDictionaryClient.lookup(term, lang)
    }

    suspend fun enrichWithAi(term: String): Result<AiWordEnrichment> {
        val settings = settingsFlow.first()
        return aiService.enrichWord(term, settings)
    }

    suspend fun appendAiExamples(wordId: Long): Result<Int> {
        val settings = settingsFlow.first()
        val lang = settings.resolvedLang()
        val entry = dao.getEntryById(wordId) ?: return Result.failure(
            IllegalArgumentException(lang.pick("Nie znaleziono hasła.", "Word not found."))
        )
        val fresh = aiService.generateMoreExamples(entry.term, entry.definitionEn, settings)
            .getOrElse { return Result.failure(it) }
        return try {
            val labeled = fresh.map { ex ->
                val cleanLabel = ex.contextLabel.trim().ifBlank { "Context" }
                val finalLabel = if (cleanLabel.startsWith("AI", ignoreCase = true)) cleanLabel else "AI · $cleanLabel"
                ex.copy(contextLabel = finalLabel)
            }
            // Re-fetch inside transaction so concurrent edits during the AI call are never clobbered
            val added = database.withTransaction {
                val latest = dao.getEntryById(wordId) ?: return@withTransaction 0
                val beforeCount = latest.examples().size
                val combined = (latest.examples() + labeled).distinctBy { it.sentence.trim().lowercase() }
                dao.updateEntry(latest.copy(examplesJson = encodeExamples(combined)))
                (combined.size - beforeCount).coerceAtLeast(0)
            }
            if (added > 0) onDataMutated()
            Result.success(added)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun evaluateAndSaveWriting(
        targetWord: VocabEntryEntity?,
        userSentence: String
    ): WritingEvaluation {
        val settings = settingsFlow.first()
        val evaluation = aiService.evaluateSentence(
            targetTerm = targetWord?.term.orEmpty(),
            definitionHint = targetWord?.definitionEn.orEmpty(),
            userSentence = userSentence,
            settings = settings
        )
        database.withTransaction {
            dao.insertWritingSubmission(
                WritingSubmissionEntity(
                    targetWordId = targetWord?.id,
                    targetTerm = targetWord?.term.orEmpty(),
                    userSentence = userSentence.trim(),
                    correctedSentence = evaluation.correctedSentence,
                    c2UpgradeSentence = evaluation.c2UpgradeSentence,
                    feedbackPl = evaluation.feedbackPl,
                    collocationTipsJson = encodeStrings(evaluation.collocationTips),
                    scoreGrammar = evaluation.scoreGrammar,
                    scoreNaturalness = evaluation.scoreNaturalness,
                    scoreRegister = evaluation.scoreRegister,
                    usedTargetCorrectly = evaluation.usedTargetCorrectly,
                    providerUsed = evaluation.providerUsed,
                    createdAt = System.currentTimeMillis()
                )
            )
            incrementTodayLog(writingDelta = 1, pointsDelta = 25)
        }
        onDataMutated()
        return evaluation
    }

    suspend fun awardQuizPoints(points: Int = 20) {
        database.withTransaction {
            incrementTodayLog(pointsDelta = points)
        }
        onDataMutated()
    }

    suspend fun runRoleplayTurn(
        scenario: RoleplayScenario,
        missionWords: List<VocabEntryEntity>,
        alreadyUsedTerms: Set<String>,
        history: List<RoleplayMessage>,
        userMessage: String,
        turnNumber: Int,
        maxTurns: Int
    ): RoleplayTurnResult {
        val settings = settingsFlow.first()
        return aiService.generateRoleplayTurn(
            scenario = scenario,
            missionWords = missionWords,
            alreadyUsedTerms = alreadyUsedTerms,
            history = history,
            userMessage = userMessage,
            turnNumber = turnNumber,
            maxTurns = maxTurns,
            settings = settings
        )
    }

    suspend fun markMissionWordsPractised(wordIds: List<Long>): Int {
        val unique = wordIds.distinct()
        if (unique.isEmpty()) return 0
        var count = 0
        database.withTransaction {
            val now = System.currentTimeMillis()
            val todayEpoch = LocalDate.now().toEpochDay()
            val entryMap = getEntriesByIdsChunked(unique)
            var totalPoints = 0
            var newlyLearned = 0
            for (id in unique) {
                val entry = entryMap[id] ?: continue
                val baseEntry = if (entry.knowledgeState == KnowledgeState.UNSEEN) {
                    entry.copy(knowledgeState = KnowledgeState.TO_LEARN, srsNextReviewAt = now)
                } else {
                    entry
                }
                val wasKnown = baseEntry.knowledgeState == KnowledgeState.KNOWN
                val next = SrsScheduler.schedule(
                    current = SrsState(
                        easeFactor = baseEntry.srsEaseFactor,
                        intervalDays = baseEntry.srsIntervalDays,
                        repetitions = baseEntry.srsRepetitions,
                        lapses = baseEntry.srsLapses,
                        nextReviewAt = baseEntry.srsNextReviewAt
                    ),
                    quality = ReviewQuality.GOOD,
                    nowMillis = now,
                    applyFuzz = true,
                    fuzzSeed = (baseEntry.id * 31L) + todayEpoch
                )
                val stayKnown = wasKnown
                val promotedToKnown = stayKnown || (next.repetitions >= 4 && next.intervalDays >= 21)
                if (promotedToKnown && !wasKnown) newlyLearned++
                dao.updateEntry(
                    baseEntry.copy(
                        knowledgeState = if (promotedToKnown) KnowledgeState.KNOWN else KnowledgeState.TO_LEARN,
                        srsEaseFactor = next.easeFactor,
                        srsIntervalDays = next.intervalDays,
                        srsRepetitions = next.repetitions,
                        srsLapses = next.lapses,
                        srsNextReviewAt = next.nextReviewAt
                    )
                )
                totalPoints += 15
                count++
            }
            if (count > 0) {
                incrementTodayLog(
                    epochDay = todayEpoch,
                    reviewsDelta = count,
                    wordsLearnedDelta = newlyLearned,
                    pointsDelta = totalPoints
                )
            }
        }
        if (count > 0) onDataMutated()
        return count
    }

    suspend fun generateCustom3dIllustration(
        wordId: Long,
        outputDir: java.io.File
    ): Result<String> = withContext(Dispatchers.IO) {
        val settings = settingsFlow.first()
        val lang = settings.resolvedLang()
        val entry = dao.getEntryById(wordId) ?: return@withContext Result.failure(
            IllegalArgumentException(lang.pick("Nie znaleziono hasła.", "Word not found."))
        )
        val bytes = aiService.generateIllustrationBytes(
            term = entry.term,
            definition = entry.definitionEn,
            metaphor = entry.visualMetaphor,
            imagePrompt = entry.imagePrompt,
            settings = settings
        ).getOrElse { return@withContext Result.failure(it) }
        try {
            outputDir.mkdirs()
            val file = java.io.File(outputDir, "word_${wordId}_${System.currentTimeMillis()}.webp")
            val compressed = compressToSquareWebp(bytes, 512, 82)
            file.writeBytes(compressed ?: bytes)
            val previousPath = try {
                database.withTransaction {
                    val fresh = dao.getEntryById(wordId)
                        ?: throw IllegalStateException("Word deleted during art generation.")
                    val old = fresh.customImagePath
                    dao.updateCustomImagePath(wordId, file.absolutePath)
                    old
                }
            } catch (t: Throwable) {
                runCatching { file.delete() }
                throw t
            }
            if (previousPath.isNotBlank() && previousPath != file.absolutePath) {
                runCatching { java.io.File(previousPath).delete() }
            }
            onDataMutated()
            Result.success(file.absolutePath)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun compressToSquareWebp(rawBytes: ByteArray, sizePx: Int, quality: Int): ByteArray? = runCatching {
        val decoded = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
        val side = minOf(decoded.width, decoded.height)
        val x = (decoded.width - side) / 2
        val y = (decoded.height - side) / 2
        val cropped = android.graphics.Bitmap.createBitmap(decoded, x, y, side, side)
        val scaled = if (side != sizePx) {
            cropped.scale(sizePx, sizePx)
        } else cropped
        val out = java.io.ByteArrayOutputStream()
        val fmt = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.graphics.Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            android.graphics.Bitmap.CompressFormat.WEBP
        }
        scaled.compress(fmt, quality, out)
        if (scaled !== cropped) scaled.recycle()
        if (cropped !== decoded) cropped.recycle()
        decoded.recycle()
        out.toByteArray()
    }.getOrNull()

    data class AudioWarmupResult(
        val cached: Int,
        val processed: Int,
        val totalCandidates: Int
    )

    suspend fun preCacheUkAudioBatch(
        audioPlayer: BritishAudioPlayer,
        limit: Int = 40,
        onlyToLearn: Boolean = false,
        onProgress: (cached: Int, processed: Int, total: Int, term: String) -> Unit = { _, _, _, _ -> }
    ): AudioWarmupResult = withContext(Dispatchers.IO) {
        val activeBand = settingsFlow.first().profile.resolvedLevelBand()
        val all = dao.getAllEntriesOnce()
        val scoped = all.filter { activeBand.matchesEntry(it) }.ifEmpty { all }
        val basePool = if (onlyToLearn) {
            scoped.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
        } else {
            scoped
        }
        val candidates = basePool
            .filter { !it.term.contains(' ') && it.term.length <= 32 }
            .sortedWith(
                if (onlyToLearn) {
                    compareBy<VocabEntryEntity> { it.srsNextReviewAt }
                        .thenBy { it.frequencyRank }
                        .thenBy { it.id }
                } else {
                    compareBy<VocabEntryEntity> {
                        if (it.cefrLevel.contains("B", ignoreCase = true)) 0 else 1
                    }.thenBy { it.frequencyRank }.thenBy { it.id }
                }
            )
            .take(limit)
        var cached = 0
        var processed = 0
        candidates.forEach { entry ->
            if (audioPlayer.warmUpUkAudio(entry)) cached++
            processed++
            onProgress(cached, processed, candidates.size, entry.term)
        }
        AudioWarmupResult(cached = cached, processed = processed, totalCandidates = candidates.size)
    }

    suspend fun testAiConnection(settings: AppSettings): Result<String> =
        aiService.testConnection(settings)

    suspend fun exportBackupV4(): BackupExportResult = withContext(Dispatchers.IO) {
        val currentSettings = settingsFlow.first()
        data class Snapshot(
            val entries: List<VocabEntryEntity>,
            val tracks: List<TrackEntity>,
            val crossRefs: List<TrackWordCrossRef>,
            val writing: List<WritingSubmissionEntity>,
            val logs: List<StudyLogEntity>,
            val articles: List<SavedArticleEntity>,
            val roleplays: List<RoleplayHistoryEntity>
        )
        val snap = database.withTransaction {
            Snapshot(
                entries = dao.getAllEntriesOnce(),
                tracks = dao.getAllTracksOnce(),
                crossRefs = dao.getAllCrossRefsOnce(),
                writing = dao.getAllWritingSubmissionsOnce(),
                logs = dao.getAllStudyLogsOnce(),
                articles = dao.getAllSavedArticlesOnce(),
                roleplays = dao.getAllRoleplayHistoryOnce()
            )
        }
        BackupCodec.buildBackupV4(
            entries = snap.entries,
            tracks = snap.tracks,
            crossRefs = snap.crossRefs,
            writingSubmissions = snap.writing,
            studyLogs = snap.logs,
            settings = currentSettings,
            savedArticles = snap.articles,
            roleplayHistory = snap.roleplays
        )
    }

    suspend fun exportBackupJson(): String = exportBackupV4().json

    suspend fun importBackupDetailed(rawJson: String): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val payload = BackupCodec.parseAndValidate(rawJson).getOrThrow()
            ensureSeeded()

            var progressRestored = 0
            var customWordsRestored = 0
            var writingRestored = 0

            database.withTransaction {
                if (BackupCodec.isV4Payload(payload)) {
                    if (payload.customTracks.isNotEmpty()) {
                        val existingBuiltInTrackIds = dao.getAllTracksOnce()
                            .filter { it.isBuiltIn }
                            .map { it.id }
                            .toSet()
                        val safeCustomTracks = payload.customTracks
                            .filter { it.id.isNotBlank() && it.id !in existingBuiltInTrackIds }
                            .map { it.copy(isBuiltIn = false) }
                        if (safeCustomTracks.isNotEmpty()) {
                            dao.upsertTracks(safeCustomTracks)
                        }
                    }

                    val existingByTerm = dao.getAllEntriesOnce()
                        .associateBy { it.term.trim().lowercase() }
                        .toMutableMap()

                    val toUpdate = mutableListOf<VocabEntryEntity>()
                    for (snap in payload.wordProgress) {
                        val key = snap.term.trim().lowercase()
                        if (key.isEmpty()) continue
                        val existing = existingByTerm[key] ?: continue
                        val merged = BackupCodec.mergeProgressOntoEntry(existing, snap)
                        toUpdate.add(merged)
                        existingByTerm[key] = merged
                        progressRestored++
                    }
                    if (toUpdate.isNotEmpty()) {
                        dao.updateEntries(toUpdate)
                    }

                    for (custom in payload.customEntries) {
                        val key = custom.term.trim().lowercase()
                        if (key.isEmpty()) continue
                        val existing = existingByTerm[key]
                        if (existing != null && !existing.isCustom) {
                            // Never overwrite a built-in catalog entry; merge progress & examples via BackupCodec
                            val merged = BackupCodec.mergeProgressOntoEntry(
                                existing = existing,
                                snap = com.engapp.lexiflow.data.local.WordProgressSnapshot(
                                    term = custom.term,
                                    knowledgeState = custom.knowledgeState,
                                    srsEaseFactor = custom.srsEaseFactor,
                                    srsIntervalDays = custom.srsIntervalDays,
                                    srsRepetitions = custom.srsRepetitions,
                                    srsLapses = custom.srsLapses,
                                    srsNextReviewAt = custom.srsNextReviewAt,
                                    customExamples = custom.examples(),
                                    isFavorite = custom.isFavorite,
                                    userNote = custom.userNote
                                )
                            )
                            dao.updateEntry(merged)
                            existingByTerm[key] = merged
                            progressRestored++
                        } else {
                            val normalized = if (existing != null) {
                                val merged = BackupCodec.mergeProgressOntoEntry(
                                    existing = existing,
                                    snap = com.engapp.lexiflow.data.local.WordProgressSnapshot(
                                        term = custom.term,
                                        knowledgeState = custom.knowledgeState,
                                        srsEaseFactor = custom.srsEaseFactor,
                                        srsIntervalDays = custom.srsIntervalDays,
                                        srsRepetitions = custom.srsRepetitions,
                                        srsLapses = custom.srsLapses,
                                        srsNextReviewAt = custom.srsNextReviewAt,
                                        customExamples = custom.examples(),
                                        isFavorite = custom.isFavorite,
                                        userNote = custom.userNote
                                    )
                                )
                                merged.copy(
                                    id = existing.id,
                                    isCustom = true,
                                    customImagePath = existing.customImagePath,
                                    definitionEn = existing.definitionEn.ifBlank { custom.definitionEn },
                                    translationPl = existing.translationPl.ifBlank { custom.translationPl },
                                    phoneticUk = existing.phoneticUk.ifBlank { custom.phoneticUk }
                                )
                            } else {
                                custom.copy(id = 0L, isCustom = true, customImagePath = "")
                            }
                            val savedId = if (existing != null) {
                                dao.updateEntry(normalized)
                                existing.id
                            } else {
                                dao.upsertEntry(normalized)
                            }
                            existingByTerm[key] = normalized.copy(id = savedId)
                            customWordsRestored++
                        }
                    }

                    if (payload.trackMemberships.isNotEmpty()) {
                        val validTrackIds = dao.getAllTracksOnce().map { it.id }.toSet()
                        val termToId = dao.getAllEntriesOnce()
                            .associate { it.term.trim().lowercase() to it.id }
                        val refs = payload.trackMemberships.mapNotNull { m ->
                            if (m.trackId !in validTrackIds) return@mapNotNull null
                            val wordId = termToId[m.term.trim().lowercase()] ?: return@mapNotNull null
                            TrackWordCrossRef(trackId = m.trackId, wordId = wordId)
                        }
                        if (refs.isNotEmpty()) {
                            dao.insertCrossRefs(refs)
                        }
                    }
                } else {
                    // Legacy v1-v3 compatibility (never REPLACE built-ins, which breaks cross-refs)
                    if (payload.tracks.isNotEmpty()) {
                        val existingTrackIds = dao.getAllTracksOnce().filter { it.isBuiltIn }.map { it.id }.toSet()
                        val safeTracks = payload.tracks.filter { it.id !in existingTrackIds }
                        if (safeTracks.isNotEmpty()) {
                            dao.upsertTracks(safeTracks.map { it.copy(isBuiltIn = false) })
                        }
                    }
                    if (payload.entries.isNotEmpty()) {
                        val existingByTerm = dao.getAllEntriesOnce()
                            .associateBy { it.term.trim().lowercase() }
                            .toMutableMap()
                        val queuedInsertTerms = mutableSetOf<String>()
                        val toUpdate = mutableListOf<VocabEntryEntity>()
                        val toInsert = mutableListOf<VocabEntryEntity>()
                        for (incoming in payload.entries) {
                            val key = incoming.term.trim().lowercase()
                            val existing = existingByTerm[key]
                            if (existing != null) {
                                val snap = com.engapp.lexiflow.data.local.WordProgressSnapshot(
                                    term = incoming.term,
                                    knowledgeState = incoming.knowledgeState,
                                    srsEaseFactor = incoming.srsEaseFactor,
                                    srsIntervalDays = incoming.srsIntervalDays,
                                    srsRepetitions = incoming.srsRepetitions,
                                    srsLapses = incoming.srsLapses,
                                    srsNextReviewAt = incoming.srsNextReviewAt,
                                    customExamples = incoming.examples(),
                                    isFavorite = incoming.isFavorite,
                                    userNote = incoming.userNote
                                )
                                val merged = BackupCodec.mergeProgressOntoEntry(existing, snap)
                                toUpdate.add(merged)
                                existingByTerm[key] = merged
                                progressRestored++
                            } else if (queuedInsertTerms.add(key)) {
                                toInsert.add(incoming.copy(id = 0L, isCustom = true, customImagePath = ""))
                            }
                        }
                        if (toUpdate.isNotEmpty()) dao.updateEntries(toUpdate)
                        if (toInsert.isNotEmpty()) {
                            val rowIds = dao.insertEntriesIgnore(toInsert)
                            customWordsRestored += rowIds.count { it > 0L }
                        }
                    }
                    if (payload.crossRefs.isNotEmpty()) {
                        val validTrackIds = dao.getAllTracksOnce().map { it.id }.toSet()
                        val oldIdToTerm = payload.entries.associate { it.id to it.term.trim().lowercase() }
                        val termToNewId = dao.getAllEntriesOnce().associate { it.term.trim().lowercase() to it.id }
                        val remappedRefs = payload.crossRefs.mapNotNull { ref ->
                            if (ref.trackId !in validTrackIds) return@mapNotNull null
                            val term = oldIdToTerm[ref.wordId] ?: return@mapNotNull null
                            val newId = termToNewId[term] ?: return@mapNotNull null
                            TrackWordCrossRef(trackId = ref.trackId, wordId = newId)
                        }
                        if (remappedRefs.isNotEmpty()) dao.insertCrossRefs(remappedRefs)
                    }
                }

                if (payload.writingSubmissions.isNotEmpty()) {
                    val termToId = dao.getAllEntriesOnce()
                        .associate { it.term.trim().lowercase() to it.id }
                    val existingKeys = dao.getAllWritingSubmissionsOnce()
                        .map { it.createdAt to it.userSentence.trim() }
                        .toMutableSet()
                    val remapped = payload.writingSubmissions.mapNotNull { sub ->
                        val dedupKey = sub.createdAt to sub.userSentence.trim()
                        if (sub.userSentence.isBlank() || !existingKeys.add(dedupKey)) null
                        else sub.copy(
                            id = 0L,
                            targetWordId = termToId[sub.targetTerm.trim().lowercase()]
                        )
                    }
                    if (remapped.isNotEmpty()) {
                        dao.upsertWritingSubmissions(remapped)
                        writingRestored = remapped.size
                    }
                }
                if (payload.studyLogs.isNotEmpty()) {
                    val existingByDay = dao.getAllStudyLogsOnce().associateBy { it.epochDay }.toMutableMap()
                    val mergedLogs = payload.studyLogs.map { incoming ->
                        val prev = existingByDay[incoming.epochDay]
                        val merged = if (prev != null) {
                            incoming.copy(
                                reviewsDone = maxOf(prev.reviewsDone, incoming.reviewsDone),
                                wordsLearned = maxOf(prev.wordsLearned, incoming.wordsLearned),
                                writingDone = maxOf(prev.writingDone, incoming.writingDone),
                                pointsEarned = maxOf(prev.pointsEarned, incoming.pointsEarned)
                            )
                        } else {
                            incoming
                        }
                        existingByDay[incoming.epochDay] = merged
                        merged
                    }
                    dao.upsertStudyLogs(mergedLogs)
                }
                if (payload.savedArticles.isNotEmpty()) {
                    val existingBodies = dao.getAllSavedArticlesOnce()
                        .map { it.body.trim() }
                        .toMutableSet()
                    val freshArticles = payload.savedArticles.filter { art ->
                        val cleanBody = art.body.trim()
                        cleanBody.isNotBlank() && existingBodies.add(cleanBody)
                    }.map { it.copy(id = 0L, body = it.body.trim()) }
                    if (freshArticles.isNotEmpty()) {
                        dao.upsertSavedArticles(freshArticles)
                    }
                }
                if (payload.roleplayHistory.isNotEmpty()) {
                    val existingKeys = dao.getAllRoleplayHistoryOnce()
                        .map { it.createdAt to it.scenarioTitle.trim() }
                        .toMutableSet()
                    val freshHistory = payload.roleplayHistory.filter { rp ->
                        val key = rp.createdAt to rp.scenarioTitle.trim()
                        rp.scenarioTitle.isNotBlank() && existingKeys.add(key)
                    }.map { it.copy(id = 0L) }
                    if (freshHistory.isNotEmpty()) {
                        dao.upsertRoleplayHistory(freshHistory)
                    }
                }
            }

            var settingsRestored = false
            val mergedSettings = if (BackupCodec.preview(payload).hasSettings) {
                try {
                    var candidateRestored = false
                    val saved = settingsStore.transformSettings { current ->
                        val (next, restored) = BackupCodec.mergeSettings(current, payload)
                        candidateRestored = restored
                        if (restored) next else current
                    }
                    settingsRestored = candidateRestored
                    saved
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    settingsRestored = false
                    settingsFlow.first()
                }
            } else {
                settingsFlow.first()
            }
            if (settingsRestored) {
                onSettingsUpdated(mergedSettings)
            }

            onDataMutated()

            Result.success(
                BackupRestoreSummary(
                    progressRestored = progressRestored,
                    customWordsRestored = customWordsRestored,
                    studyDaysRestored = payload.studyLogs.size,
                    writingRestored = writingRestored,
                    settingsRestored = settingsRestored,
                    version = payload.version
                )
            )
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> =
        importBackupDetailed(rawJson).map { it.progressRestored + it.customWordsRestored }

    private suspend fun incrementTodayLog(
        epochDay: Long = LocalDate.now().toEpochDay(),
        reviewsDelta: Int = 0,
        wordsLearnedDelta: Int = 0,
        writingDelta: Int = 0,
        pointsDelta: Int = 0
    ) {
        if (reviewsDelta == 0 && wordsLearnedDelta == 0 && writingDelta == 0 && pointsDelta == 0) return
        val current = dao.getStudyLog(epochDay) ?: StudyLogEntity(epochDay = epochDay)
        dao.upsertStudyLog(
            current.copy(
                reviewsDone = current.reviewsDone + reviewsDelta,
                wordsLearned = current.wordsLearned + wordsLearnedDelta,
                writingDone = current.writingDone + writingDelta,
                pointsEarned = current.pointsEarned + pointsDelta
            )
        )
    }

    companion object {
        fun calculateStreak(logs: List<StudyLogEntity>, todayEpochDay: Long): Int {
            val activeDays = logs
                .filter { it.reviewsDone > 0 || it.wordsLearned > 0 || it.writingDone > 0 || it.pointsEarned > 0 }
                .map { it.epochDay }
                .toSet()
            if (activeDays.isEmpty()) return 0

            var cursor = if (todayEpochDay in activeDays) {
                todayEpochDay
            } else if ((todayEpochDay - 1) in activeDays) {
                todayEpochDay - 1
            } else {
                return 0
            }

            var streak = 0
            while (cursor in activeDays) {
                streak++
                cursor--
            }
            return streak
        }
    }
}

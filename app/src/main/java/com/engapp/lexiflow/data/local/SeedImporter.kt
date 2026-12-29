package com.engapp.lexiflow.data.local

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SeedFile(
    val tracks: List<SeedTrack> = emptyList(),
    val entries: List<SeedEntry> = emptyList()
)

data class SeedTrack(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val levelRange: String = "C1–C2",
    val iconName: String = "auto_awesome",
    val isBuiltIn: Boolean = true
)

data class SeedEntry(
    val term: String = "",
    val phoneticUk: String = "",
    val phoneticUs: String = "",
    val partOfSpeech: String = "noun",
    val cefrLevel: String = "C1",
    val registerTag: String = "Neutral",
    val entryType: String = EntryType.WORD,
    val definitionEn: String = "",
    val translationPl: String = "",
    val nuanceNote: String = "",
    val collocations: List<String> = emptyList(),
    val examples: List<ExampleSentence> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val etymology: String = "",
    val trackIds: List<String> = emptyList(),
    val visualScene: String = "prism",
    val visualMetaphor: String = "",
    val artAssetKey: String = "",
    val frequencyRank: Int = 9999,
    val wordFamily: String = "",
    val polishTrap: String = "",
    val imagePrompt: String = ""
)

class SeedImporter(
    private val context: Context,
    private val database: LexiFlowDatabase
) {
    private val dao = database.dao()
    private val gson by lazy { Gson() }
    private val prefs by lazy {
        context.getSharedPreferences("lexiflow_seed_meta", Context.MODE_PRIVATE)
    }
    private val syncMutex = Mutex()

    suspend fun syncSeedCatalog() = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val syncedVersion = prefs.getInt(KEY_SEED_VERSION, 0)
            val existingCount = dao.getEntryCount()
            if (syncedVersion >= SEED_VERSION && existingCount >= MIN_EXPECTED_ENTRIES) {
                return@withLock
            }

            syncSeedCatalogUnlocked()
        }
    }

    private suspend fun syncSeedCatalogUnlocked() {
        val loadedSeeds = SEED_FILES.mapNotNull { fileName ->
            runCatching {
                context.assets.open(fileName).bufferedReader(Charsets.UTF_8).use { reader ->
                    gson.fromJson(reader, SeedFile::class.java)
                }
            }.getOrNull()
        }
        if (!areAllSeedsValid(SEED_FILES.size, loadedSeeds)) return

        val allTracks = loadedSeeds
            .flatMap { it.tracks }
            .distinctBy { it.id }

        val seenSeedTerms = mutableSetOf<String>()
        val allSeedEntries = mutableListOf<SeedEntry>()
        for (seed in loadedSeeds) {
            for (entry in seed.entries) {
                val key = entry.term.trim().lowercase()
                if (key.isNotEmpty() && seenSeedTerms.add(key)) {
                    allSeedEntries.add(entry)
                }
            }
        }

        database.withTransaction {
            val trackEntities = allTracks.map {
                TrackEntity(
                    id = it.id,
                    title = it.title,
                    description = it.description,
                    levelRange = it.levelRange,
                    iconName = it.iconName,
                    isBuiltIn = it.isBuiltIn
                )
            }
            dao.upsertTracks(trackEntities)

            // Batch-load all existing entries ONCE to eliminate N+1 term lookups
            val builtInTrackIds = allTracks.map { it.id }.toSet()
            val existingList = dao.getAllEntriesOnce()
            val existingMap = existingList
                .associateBy { it.term.trim().lowercase() }
                .toMutableMap()

            val toInsert = mutableListOf<VocabEntryEntity>()
            val toUpdate = mutableListOf<VocabEntryEntity>()
            val migratedProgressByTarget = mutableMapOf<String, VocabEntryEntity>()
            val now = System.currentTimeMillis()

            // Prune obsolete built-in entries removed/renamed in newer seed versions
            val obsoleteBuiltIns = existingList.filter {
                !it.isCustom && it.term.trim().lowercase() !in seenSeedTerms
            }
            for (old in obsoleteBuiltIns) {
                val oldKey = old.term.trim().lowercase()
                val hasUserState = old.knowledgeState != KnowledgeState.UNSEEN ||
                    old.isFavorite ||
                    old.userNote.isNotBlank() ||
                    old.customImagePath.isNotBlank() ||
                    old.srsRepetitions > 0 ||
                    old.srsLapses > 0
                if (!hasUserState) {
                    dao.deleteCrossRefsForWord(old.id)
                    dao.deleteEntry(old.id)
                    existingMap.remove(oldKey)
                } else {
                    val replacementKey = RETIRED_TERM_MIGRATIONS[oldKey]
                    if (replacementKey != null && replacementKey in seenSeedTerms) {
                        migratedProgressByTarget[replacementKey] = old
                        dao.deleteCrossRefsForWord(old.id)
                        dao.deleteEntry(old.id)
                        existingMap.remove(oldKey)
                    } else {
                        val promoted = old.copy(isCustom = true)
                        toUpdate.add(promoted)
                        existingMap[oldKey] = promoted
                    }
                }
            }

            fun mergeUserExamples(
                seedExamples: List<ExampleSentence>,
                oldEntity: VocabEntryEntity
            ): List<ExampleSentence> {
                val userExamples = oldEntity.examples().filter { ex ->
                    ex.contextLabel in USER_EXAMPLE_LABELS ||
                        ex.contextLabel.startsWith("AI", ignoreCase = true)
                }
                return if (userExamples.isEmpty()) {
                    seedExamples
                } else {
                    (seedExamples + userExamples).distinctBy { it.sentence.trim().lowercase() }
                }
            }

            for ((index, entry) in allSeedEntries.withIndex()) {
                val cleanTerm = entry.term.trim()
                val key = cleanTerm.lowercase()
                val existing = existingMap[key]
                val migrated = migratedProgressByTarget[key]
                val effectiveRank = if (entry.frequencyRank in 1..9000) entry.frequencyRank else index + 1
                val seedCollocsJson = encodeStrings(entry.collocations)
                val seedExamplesJson = encodeExamples(entry.examples)
                val seedSynonymsJson = encodeStrings(entry.synonyms)

                if (existing == null) {
                    val newExamplesJson = if (migrated != null) {
                        encodeExamples(mergeUserExamples(entry.examples, migrated))
                    } else {
                        seedExamplesJson
                    }
                    toInsert.add(
                        VocabEntryEntity(
                            term = cleanTerm,
                            phoneticUk = entry.phoneticUk,
                            phoneticUs = entry.phoneticUs,
                            partOfSpeech = entry.partOfSpeech,
                            cefrLevel = entry.cefrLevel,
                            registerTag = entry.registerTag,
                            entryType = entry.entryType,
                            definitionEn = entry.definitionEn,
                            translationPl = entry.translationPl,
                            nuanceNote = entry.nuanceNote,
                            collocationsJson = seedCollocsJson,
                            examplesJson = newExamplesJson,
                            synonymsJson = seedSynonymsJson,
                            etymology = entry.etymology,
                            knowledgeState = migrated?.knowledgeState ?: KnowledgeState.UNSEEN,
                            srsEaseFactor = migrated?.srsEaseFactor ?: 2.5,
                            srsIntervalDays = migrated?.srsIntervalDays ?: 0,
                            srsRepetitions = migrated?.srsRepetitions ?: 0,
                            srsNextReviewAt = migrated?.srsNextReviewAt ?: 0L,
                            srsLapses = migrated?.srsLapses ?: 0,
                            isFavorite = migrated?.isFavorite ?: false,
                            userNote = migrated?.userNote.orEmpty(),
                            customImagePath = migrated?.customImagePath.orEmpty(),
                            audioUkUrl = migrated?.audioUkUrl.orEmpty(),
                            visualScene = entry.visualScene.ifBlank { "prism" },
                            visualMetaphor = entry.visualMetaphor,
                            artAssetKey = entry.artAssetKey,
                            frequencyRank = effectiveRank,
                            wordFamily = entry.wordFamily,
                            polishTrap = entry.polishTrap,
                            imagePrompt = entry.imagePrompt,
                            isCustom = false,
                            createdAt = now + index
                        )
                    )
                } else if (!existing.isCustom) {
                    // Preserve user progress/SRS/customImagePath/audioUkUrl/user examples while cleanly updating seed content
                    val updatedExamplesJson = if (existing.examplesJson == seedExamplesJson && migrated == null) {
                        seedExamplesJson
                    } else {
                        val mergedWithExisting = if (existing.examplesJson != seedExamplesJson) {
                            mergeUserExamples(entry.examples, existing)
                        } else {
                            entry.examples
                        }
                        val mergedAll = if (migrated != null) {
                            val migratedUser = migrated.examples().filter { ex ->
                                ex.contextLabel in USER_EXAMPLE_LABELS ||
                                    ex.contextLabel.startsWith("AI", ignoreCase = true)
                            }
                            if (migratedUser.isEmpty()) mergedWithExisting
                            else (mergedWithExisting + migratedUser).distinctBy { it.sentence.trim().lowercase() }
                        } else {
                            mergedWithExisting
                        }
                        val encoded = encodeExamples(mergedAll)
                        if (encoded == existing.examplesJson) existing.examplesJson else encoded
                    }
                    val useMigratedProgress = migrated != null && existing.knowledgeState == KnowledgeState.UNSEEN
                    val updated = existing.copy(
                        phoneticUk = entry.phoneticUk.ifBlank { existing.phoneticUk },
                        phoneticUs = entry.phoneticUs.ifBlank { existing.phoneticUs },
                        partOfSpeech = entry.partOfSpeech.ifBlank { existing.partOfSpeech },
                        entryType = entry.entryType.ifBlank { existing.entryType },
                        cefrLevel = entry.cefrLevel.ifBlank { existing.cefrLevel },
                        registerTag = entry.registerTag.ifBlank { existing.registerTag },
                        definitionEn = entry.definitionEn.ifBlank { existing.definitionEn },
                        translationPl = entry.translationPl.ifBlank { existing.translationPl },
                        nuanceNote = entry.nuanceNote.ifBlank { existing.nuanceNote },
                        collocationsJson = seedCollocsJson,
                        examplesJson = updatedExamplesJson,
                        synonymsJson = seedSynonymsJson,
                        etymology = entry.etymology.ifBlank { existing.etymology },
                        visualScene = entry.visualScene.ifBlank { existing.visualScene },
                        visualMetaphor = entry.visualMetaphor.ifBlank { existing.visualMetaphor },
                        artAssetKey = entry.artAssetKey.ifBlank { existing.artAssetKey },
                        frequencyRank = effectiveRank,
                        wordFamily = entry.wordFamily.ifBlank { existing.wordFamily },
                        polishTrap = entry.polishTrap.ifBlank { existing.polishTrap },
                        imagePrompt = entry.imagePrompt.ifBlank { existing.imagePrompt },
                        knowledgeState = if (useMigratedProgress) migrated!!.knowledgeState else existing.knowledgeState,
                        srsEaseFactor = if (useMigratedProgress) migrated!!.srsEaseFactor else existing.srsEaseFactor,
                        srsIntervalDays = if (useMigratedProgress) migrated!!.srsIntervalDays else existing.srsIntervalDays,
                        srsRepetitions = if (useMigratedProgress) migrated!!.srsRepetitions else existing.srsRepetitions,
                        srsNextReviewAt = if (useMigratedProgress) migrated!!.srsNextReviewAt else existing.srsNextReviewAt,
                        srsLapses = if (useMigratedProgress) migrated!!.srsLapses else existing.srsLapses,
                        isFavorite = existing.isFavorite || (migrated?.isFavorite == true),
                        userNote = existing.userNote.ifBlank { migrated?.userNote.orEmpty() },
                        customImagePath = existing.customImagePath.ifBlank { migrated?.customImagePath.orEmpty() },
                        audioUkUrl = existing.audioUkUrl.ifBlank { migrated?.audioUkUrl.orEmpty() }
                    )
                    if (updated != existing) {
                        toUpdate.add(updated)
                        existingMap[key] = updated
                    }
                }
            }

            val idByLowerTerm = existingMap.mapValues { it.value.id }.toMutableMap()
            if (toInsert.isNotEmpty()) {
                val insertedIds = dao.insertEntriesIgnore(toInsert)
                toInsert.zip(insertedIds).forEach { (ent, id) ->
                    val k = ent.term.trim().lowercase()
                    if (id > 0L) {
                        idByLowerTerm[k] = id
                    } else if (k !in idByLowerTerm) {
                        dao.getEntryByTerm(ent.term)?.id?.let { idByLowerTerm[k] = it }
                    }
                }
            }
            if (toUpdate.isNotEmpty()) {
                dao.updateEntries(toUpdate)
            }

            val existingRefs = dao.getAllCrossRefsOnce().toSet()
            val desiredBuiltInRefs = linkedSetOf<TrackWordCrossRef>()
            val builtInWordIds = mutableSetOf<Long>()
            for (entry in allSeedEntries) {
                val wordId = idByLowerTerm[entry.term.trim().lowercase()] ?: continue
                builtInWordIds.add(wordId)
                entry.trackIds.forEach { tid ->
                    desiredBuiltInRefs.add(TrackWordCrossRef(trackId = tid, wordId = wordId))
                }
            }
            val refsToInsert = desiredBuiltInRefs.filter { it !in existingRefs }
            if (refsToInsert.isNotEmpty()) {
                dao.insertCrossRefs(refsToInsert)
            }
            val staleBuiltInRefs = existingRefs.filter {
                it.trackId in builtInTrackIds && it.wordId in builtInWordIds && it !in desiredBuiltInRefs
            }
            for (ref in staleBuiltInRefs) {
                dao.deleteCrossRef(ref.trackId, ref.wordId)
            }
        }

        prefs.edit { putInt(KEY_SEED_VERSION, SEED_VERSION) }
    }

    companion object {
        internal fun areAllSeedsValid(expectedCount: Int, loadedSeeds: List<SeedFile>): Boolean {
            return expectedCount > 0 &&
                loadedSeeds.size == expectedCount &&
                loadedSeeds.all { it.entries.isNotEmpty() }
        }

        const val SEED_VERSION = 17
        private val USER_EXAMPLE_LABELS = setOf("Article", "AI Context", "Custom")
        private val RETIRED_TERM_MIGRATIONS = mapOf(
            "take it for granted" to "take something for granted",
            "put oneself in someone's shoes" to "put yourself in someone's shoes"
        )
        const val MIN_EXPECTED_ENTRIES = 1980
        val SEED_FILES = listOf("seed_c1_c2.json", "seed_b1_b2.json")
        private const val KEY_SEED_VERSION = "seed_catalog_version"
    }
}

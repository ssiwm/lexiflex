package com.engapp.lexiflow.data.local

import android.content.Context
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
        if (loadedSeeds.isEmpty()) return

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
            val existingMap = dao.getAllEntriesOnce()
                .associateBy { it.term.trim().lowercase() }

            val toInsert = mutableListOf<VocabEntryEntity>()
            val toUpdate = mutableListOf<VocabEntryEntity>()
            val now = System.currentTimeMillis()

            for ((index, entry) in allSeedEntries.withIndex()) {
                val cleanTerm = entry.term.trim()
                val key = cleanTerm.lowercase()
                val existing = existingMap[key]
                val effectiveRank = if (entry.frequencyRank in 1..9000) entry.frequencyRank else index + 1

                if (existing == null) {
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
                            collocationsJson = encodeStrings(entry.collocations),
                            examplesJson = encodeExamples(entry.examples),
                            synonymsJson = encodeStrings(entry.synonyms),
                            etymology = entry.etymology,
                            knowledgeState = KnowledgeState.UNSEEN,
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
                    // Preserve user progress/SRS/customImagePath/audioUkUrl while upgrading catalog content
                    val mergedExamples = (entry.examples + existing.examples())
                        .distinctBy { it.sentence.trim().lowercase() }
                    val mergedCollocs = (entry.collocations + existing.collocations())
                        .distinctBy { it.trim().lowercase() }
                    toUpdate.add(
                        existing.copy(
                            phoneticUk = entry.phoneticUk.ifBlank { existing.phoneticUk },
                            phoneticUs = entry.phoneticUs.ifBlank { existing.phoneticUs },
                            partOfSpeech = entry.partOfSpeech.ifBlank { existing.partOfSpeech },
                            entryType = entry.entryType.ifBlank { existing.entryType },
                            cefrLevel = entry.cefrLevel.ifBlank { existing.cefrLevel },
                            registerTag = entry.registerTag.ifBlank { existing.registerTag },
                            definitionEn = entry.definitionEn.ifBlank { existing.definitionEn },
                            translationPl = entry.translationPl.ifBlank { existing.translationPl },
                            nuanceNote = entry.nuanceNote.ifBlank { existing.nuanceNote },
                            collocationsJson = encodeStrings(mergedCollocs),
                            examplesJson = encodeExamples(mergedExamples),
                            synonymsJson = encodeStrings(
                                (entry.synonyms + existing.synonyms()).distinctBy { it.trim().lowercase() }
                            ),
                            etymology = entry.etymology.ifBlank { existing.etymology },
                            visualScene = entry.visualScene.ifBlank { existing.visualScene },
                            visualMetaphor = entry.visualMetaphor.ifBlank { existing.visualMetaphor },
                            artAssetKey = entry.artAssetKey.ifBlank { existing.artAssetKey },
                            frequencyRank = effectiveRank,
                            wordFamily = entry.wordFamily.ifBlank { existing.wordFamily },
                            polishTrap = entry.polishTrap.ifBlank { existing.polishTrap },
                            imagePrompt = entry.imagePrompt.ifBlank { existing.imagePrompt }
                        )
                    )
                }
            }

            if (toInsert.isNotEmpty()) {
                dao.insertEntriesIgnore(toInsert)
            }
            if (toUpdate.isNotEmpty()) {
                dao.updateEntries(toUpdate)
            }

            val idByLowerTerm = dao.getAllEntriesOnce()
                .associate { it.term.trim().lowercase() to it.id }

            val crossRefs = mutableListOf<TrackWordCrossRef>()
            for (entry in allSeedEntries) {
                val wordId = idByLowerTerm[entry.term.trim().lowercase()] ?: continue
                entry.trackIds.forEach { tid ->
                    crossRefs.add(TrackWordCrossRef(trackId = tid, wordId = wordId))
                }
            }
            if (crossRefs.isNotEmpty()) {
                dao.insertCrossRefs(crossRefs)
            }
        }

        prefs.edit().putInt(KEY_SEED_VERSION, SEED_VERSION).apply()
    }

    companion object {
        const val SEED_VERSION = 16
        const val MIN_EXPECTED_ENTRIES = 1980
        val SEED_FILES = listOf("seed_c1_c2.json", "seed_b1_b2.json")
        private const val KEY_SEED_VERSION = "seed_catalog_version"
    }
}

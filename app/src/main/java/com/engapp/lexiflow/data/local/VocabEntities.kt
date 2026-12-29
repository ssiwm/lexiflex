package com.engapp.lexiflow.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object KnowledgeState {
    const val UNSEEN = "UNSEEN"
    const val TO_LEARN = "TO_LEARN"
    const val KNOWN = "KNOWN"

    fun nextCycle(current: String): String = when (current) {
        UNSEEN -> TO_LEARN
        TO_LEARN -> KNOWN
        else -> UNSEEN
    }
}

object EntryType {
    const val WORD = "WORD"
    const val IDIOM = "IDIOM"
    const val PHRASAL_VERB = "PHRASAL_VERB"
}

data class ExampleSentence(
    val contextLabel: String = "Context",
    val sentence: String = ""
)

@Entity(
    tableName = "vocab_entries",
    indices = [
        Index(value = ["term"], unique = true),
        Index(value = ["knowledgeState"]),
        Index(value = ["entryType"]),
        Index(value = ["knowledgeState", "srsNextReviewAt"], name = "index_vocab_entries_state_next_review")
    ]
)
data class VocabEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val term: String,
    val phoneticUk: String = "",
    val phoneticUs: String = "",
    val partOfSpeech: String = "noun",
    val cefrLevel: String = "C1",
    val registerTag: String = "Neutral",
    val entryType: String = EntryType.WORD,
    val definitionEn: String,
    val translationPl: String,
    val nuanceNote: String = "",
    val collocationsJson: String = "[]",
    val examplesJson: String = "[]",
    val synonymsJson: String = "[]",
    val etymology: String = "",
    val knowledgeState: String = KnowledgeState.UNSEEN,
    val srsEaseFactor: Double = 2.5,
    val srsIntervalDays: Int = 0,
    val srsRepetitions: Int = 0,
    val srsLapses: Int = 0,
    val srsNextReviewAt: Long = 0L,
    val visualScene: String = "prism",
    val visualMetaphor: String = "",
    val artAssetKey: String = "",
    val customImagePath: String = "",
    val audioUkUrl: String = "",
    val frequencyRank: Int = 9999,
    val wordFamily: String = "",
    val polishTrap: String = "",
    val imagePrompt: String = "",
    val isFavorite: Boolean = false,
    val userNote: String = "",
    val isCustom: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_articles")
data class SavedArticleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val source: String = "",
    val sourceUrl: String = "",
    val body: String,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "roleplay_history")
data class RoleplayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scenarioId: String,
    val scenarioTitle: String,
    val roleTitle: String,
    val registerBadge: String,
    val isCustomScenario: Boolean = false,
    val missionWordsJson: String = "[]",
    val usedWordsJson: String = "[]",
    val transcriptJson: String = "[]",
    val turnsCompleted: Int = 0,
    val averageScore: Double = 0.0,
    val summaryText: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val levelRange: String = "C1–C2",
    val iconName: String = "auto_awesome",
    val isBuiltIn: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "track_word_cross_ref",
    primaryKeys = ["trackId", "wordId"],
    indices = [Index(value = ["wordId"])]
)
data class TrackWordCrossRef(
    val trackId: String,
    val wordId: Long
)

@Entity(tableName = "writing_submissions")
data class WritingSubmissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetWordId: Long? = null,
    val targetTerm: String = "",
    val userSentence: String,
    val correctedSentence: String,
    val c2UpgradeSentence: String,
    val feedbackPl: String,
    val collocationTipsJson: String = "[]",
    val scoreGrammar: Int = 0,
    val scoreNaturalness: Int = 0,
    val scoreRegister: Int = 0,
    val usedTargetCorrectly: Boolean = true,
    val providerUsed: String = "LOCAL_HEURISTIC",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_logs")
data class StudyLogEntity(
    @PrimaryKey val epochDay: Long,
    val reviewsDone: Int = 0,
    val wordsLearned: Int = 0,
    val writingDone: Int = 0,
    val pointsEarned: Int = 0
)

data class TrackWithProgress(
    val track: TrackEntity,
    val totalCount: Int,
    val knownCount: Int,
    val learningCount: Int
)

data class KnowledgeStats(
    val total: Int = 0,
    val known: Int = 0,
    val toLearn: Int = 0,
    val unseen: Int = 0,
    val dueNow: Int = 0,
    val todayReviews: Int = 0,
    val todayWriting: Int = 0,
    val todayPoints: Int = 0,
    val totalPoints: Int = 0,
    val dailyPointGoal: Int = 150,
    val streakDays: Int = 0
)

data class WordProgressSnapshot(
    val term: String = "",
    val knowledgeState: String = KnowledgeState.UNSEEN,
    val srsEaseFactor: Double = 2.5,
    val srsIntervalDays: Int = 0,
    val srsRepetitions: Int = 0,
    val srsLapses: Int = 0,
    val srsNextReviewAt: Long = 0L,
    val customExamples: List<ExampleSentence> = emptyList(),
    val isFavorite: Boolean = false,
    val userNote: String = ""
)

data class TrackMembershipSnapshot(
    val trackId: String = "",
    val term: String = ""
)

data class BackupSettingsSnapshot(
    val profile: UserProfile? = null,
    val appLanguage: String? = null,
    val themeMode: String? = null,
    val accent: String? = null,
    val speechRate: Float? = null,
    val ukVoiceName: String? = null,
    val usVoiceName: String? = null,
    val plVoiceName: String? = null,
    val randomizeUkVoice: Boolean? = null,
    val preferNativeUkAudio: Boolean? = null,
    val dailyGoal: Int? = null,
    val dailyPointGoal: Int? = null,
    val autoGenerateArt: Boolean? = null,
    val autoSpeakOnSwipe: Boolean? = null,
    val quizBestScoresJson: String? = null,
    val totalQuizzesCompleted: Int? = null,
    val reminderEnabled: Boolean? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val reminderSmartMode: Boolean? = null,
    val textScale: Float? = null,
    val hapticsEnabled: Boolean? = null,
    val soundEffectsEnabled: Boolean? = null,
    val syncQuizToSrs: Boolean? = null,
    val lastDailyChallengeDay: Long? = null,
    val uiStyle: String? = null,
    val applePalette: String? = null
)

data class BackupPayload(
    val version: Int = 4,
    val exportedAt: Long = System.currentTimeMillis(),
    // v4 compact portable payload
    val wordProgress: List<WordProgressSnapshot> = emptyList(),
    val customEntries: List<VocabEntryEntity> = emptyList(),
    val customTracks: List<TrackEntity> = emptyList(),
    val trackMemberships: List<TrackMembershipSnapshot> = emptyList(),
    val settings: BackupSettingsSnapshot? = null,
    // Shared history
    val writingSubmissions: List<WritingSubmissionEntity> = emptyList(),
    val studyLogs: List<StudyLogEntity> = emptyList(),
    val savedArticles: List<SavedArticleEntity> = emptyList(),
    val roleplayHistory: List<RoleplayHistoryEntity> = emptyList(),
    // Legacy v1-v3 compatibility fields
    val entries: List<VocabEntryEntity> = emptyList(),
    val tracks: List<TrackEntity> = emptyList(),
    val crossRefs: List<TrackWordCrossRef> = emptyList(),
    val profile: UserProfile? = null,
    val appLanguage: String? = null,
    val reminderEnabled: Boolean? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val reminderSmartMode: Boolean? = null
)

private val sharedGson = Gson()
private val stringListType = object : TypeToken<List<String>>() {}.type
private val exampleListType = object : TypeToken<List<ExampleSentence>>() {}.type

@Suppress("USELESS_ELVIS")
fun VocabEntryEntity.collocations(): List<String> =
    runCatching {
        sharedGson.fromJson<List<String?>>(collocationsJson, stringListType)
            .orEmpty()
            .filterNotNull()
            .filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

@Suppress("USELESS_ELVIS")
fun VocabEntryEntity.synonyms(): List<String> =
    runCatching {
        sharedGson.fromJson<List<String?>>(synonymsJson, stringListType)
            .orEmpty()
            .filterNotNull()
            .filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

@Suppress("USELESS_ELVIS")
fun VocabEntryEntity.examples(): List<ExampleSentence> =
    runCatching {
        sharedGson.fromJson<List<ExampleSentence?>>(examplesJson, exampleListType)
            .orEmpty()
            .filterNotNull()
            .mapNotNull { ex ->
                val sentence = (ex.sentence as String?).orEmpty().trim()
                if (sentence.isEmpty()) null else ExampleSentence(
                    contextLabel = (ex.contextLabel as String?).orEmpty().ifBlank { "Context" },
                    sentence = sentence
                )
            }
    }.getOrDefault(emptyList())

@Suppress("USELESS_ELVIS")
fun WritingSubmissionEntity.collocationTips(): List<String> =
    runCatching {
        sharedGson.fromJson<List<String?>>(collocationTipsJson, stringListType)
            .orEmpty()
            .filterNotNull()
            .filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

fun encodeStrings(list: List<String>): String = sharedGson.toJson(list)
fun encodeExamples(list: List<ExampleSentence>): String = sharedGson.toJson(list)

fun VocabEntryEntity.wordFamilyItems(): List<String> =
    wordFamily.split(Regex("[·|;]|,(?![^()]*\\))")).map { it.trim() }.filter { it.isNotBlank() }

fun VocabEntryEntity.hasUniqueArt(): Boolean =
    customImagePath.isNotBlank() || artAssetKey.isNotBlank()

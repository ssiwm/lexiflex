package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.BackupPayload
import com.engapp.lexiflow.data.local.BackupSettingsSnapshot
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.RoleplayHistoryEntity
import com.engapp.lexiflow.data.local.SavedArticleEntity
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.TrackEntity
import com.engapp.lexiflow.data.local.TrackMembershipSnapshot
import com.engapp.lexiflow.data.local.TrackWordCrossRef
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.WordProgressSnapshot
import com.engapp.lexiflow.data.local.WritingSubmissionEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.synonyms
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.theme.ApplePalette
import com.engapp.lexiflow.ui.theme.TextScalePreset
import com.engapp.lexiflow.ui.theme.UiStyle
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class BackupExportResult(
    val json: String,
    val sizeBytes: Int,
    val trackedWordsCount: Int,
    val customWordsCount: Int,
    val studyDaysCount: Int,
    val writingCount: Int
)

data class BackupPreview(
    val version: Int,
    val exportedAt: Long,
    val trackedWordsCount: Int,
    val customWordsCount: Int,
    val customTracksCount: Int,
    val studyDaysCount: Int,
    val writingCount: Int,
    val hasSettings: Boolean
)

data class BackupRestoreSummary(
    val progressRestored: Int,
    val customWordsRestored: Int,
    val studyDaysRestored: Int,
    val writingRestored: Int,
    val settingsRestored: Boolean,
    val version: Int
)

object BackupCodec {
    const val CURRENT_BACKUP_VERSION = 4
    const val MAX_BACKUP_BYTES = 15 * 1024 * 1024
    const val MAX_JSON_NESTING_DEPTH = 32
    const val MAX_ENTRIES_CAP = 5_000
    const val MAX_WRITING_SUBMISSIONS_CAP = 5_000
    const val MAX_SAVED_ARTICLES_CAP = 1_000
    const val MAX_ROLEPLAY_HISTORY_CAP = 1_000
    const val MAX_TRACKS_CAP = 500
    const val MAX_STUDY_LOGS_CAP = 5_000

    private val VALID_ENTRY_TYPES = setOf("WORD", "IDIOM", "PHRASAL_VERB")
    private val VALID_CEFR_LEVELS = setOf("B1", "B2", "C1", "C2")
    private val safeAssetKeyRx = Regex("^[a-z0-9_]{1,64}$")

    internal fun checkJsonNestingDepth(json: String, maxDepth: Int = MAX_JSON_NESTING_DEPTH): Boolean {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in 0 until json.length) {
            val ch = json[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{', '[' -> {
                        depth++
                        if (depth > maxDepth) return false
                    }
                    '}', ']' -> {
                        depth--
                        if (depth < 0) return false
                    }
                }
            }
        }
        return true
    }

    private val USER_EXAMPLE_LABELS = setOf("Article", "AI Context", "Custom")
    private val VALID_KNOWLEDGE_STATES = setOf(
        KnowledgeState.UNSEEN,
        KnowledgeState.TO_LEARN,
        KnowledgeState.KNOWN
    )
    private val VALID_THEMES = setOf("SYSTEM", "DARK", "LIGHT")
    private val VALID_ACCENTS = setOf("UK", "US")
    private val RECOGNIZED_ROOT_KEYS = setOf(
        "version",
        "wordProgress",
        "customEntries",
        "entries",
        "studyLogs",
        "writingSubmissions",
        "savedArticles",
        "roleplayHistory",
        "customTracks",
        "trackMemberships",
        "settings",
        "profile"
    )
    private val FILENAME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")
    private val prettyGson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val compactGson: Gson = Gson()

    fun buildExportFilename(now: LocalDateTime = LocalDateTime.now()): String =
        "lexiflow_backup_${now.format(FILENAME_FMT)}.json"

    fun buildSettingsSnapshot(settings: AppSettings): BackupSettingsSnapshot =
        BackupSettingsSnapshot(
            profile = ProfileCatalog.sanitizeProfile(settings.profile),
            appLanguage = AppLang.fromCode(settings.appLanguage).code,
            themeMode = settings.themeMode.takeIf { it in VALID_THEMES } ?: "DARK",
            accent = settings.accent.takeIf { it in VALID_ACCENTS } ?: "UK",
            speechRate = if (settings.speechRate.isFinite()) settings.speechRate.coerceIn(0.6f, 1.4f) else 0.95f,
            ukVoiceName = settings.ukVoiceName,
            usVoiceName = settings.usVoiceName,
            plVoiceName = settings.plVoiceName,
            randomizeUkVoice = settings.randomizeUkVoice,
            preferNativeUkAudio = settings.preferNativeUkAudio,
            dailyGoal = settings.dailyGoal.coerceIn(5, 100),
            dailyPointGoal = settings.dailyPointGoal.coerceIn(50, 1000),
            autoGenerateArt = settings.autoGenerateArt,
            autoSpeakOnSwipe = settings.autoSpeakOnSwipe,
            quizBestScoresJson = (settings.quizBestScoresJson as String?).orEmpty().ifBlank { "{}" },
            totalQuizzesCompleted = settings.totalQuizzesCompleted.coerceAtLeast(0),
            reminderEnabled = settings.reminderEnabled,
            reminderHour = settings.reminderHour.coerceIn(0, 23),
            reminderMinute = settings.reminderMinute.coerceIn(0, 59),
            reminderSmartMode = settings.reminderSmartMode,
            textScale = if (settings.textScale.isFinite()) TextScalePreset.clamp(settings.textScale) else TextScalePreset.LARGE.scale,
            hapticsEnabled = settings.hapticsEnabled,
            soundEffectsEnabled = settings.soundEffectsEnabled,
            syncQuizToSrs = settings.syncQuizToSrs,
            lastDailyChallengeDay = settings.lastDailyChallengeDay.coerceAtLeast(0L),
            uiStyle = UiStyle.fromKey(settings.uiStyle).key,
            applePalette = ApplePalette.fromKey(settings.applePalette).key
        )

    fun buildBackupV4(
        entries: List<VocabEntryEntity>,
        tracks: List<TrackEntity>,
        crossRefs: List<TrackWordCrossRef>,
        writingSubmissions: List<WritingSubmissionEntity>,
        studyLogs: List<StudyLogEntity>,
        settings: AppSettings,
        exportedAt: Long = System.currentTimeMillis(),
        savedArticles: List<SavedArticleEntity> = emptyList(),
        roleplayHistory: List<RoleplayHistoryEntity> = emptyList()
    ): BackupExportResult {
        val wordProgress = entries.asSequence()
            .filter { !it.isCustom }
            .mapNotNull { entry ->
                val userExamples = entry.examples()
                    .filter {
                        (it.contextLabel in USER_EXAMPLE_LABELS || it.contextLabel.startsWith("AI", ignoreCase = true)) &&
                            it.sentence.isNotBlank()
                    }
                val touched = entry.knowledgeState != KnowledgeState.UNSEEN ||
                    entry.srsRepetitions > 0 ||
                    entry.srsLapses > 0 ||
                    entry.srsNextReviewAt > 0L ||
                    userExamples.isNotEmpty() ||
                    entry.isFavorite ||
                    entry.userNote.isNotBlank()
                if (!touched) null else WordProgressSnapshot(
                    term = entry.term,
                    knowledgeState = entry.knowledgeState,
                    srsEaseFactor = if (entry.srsEaseFactor.isFinite() && entry.srsEaseFactor > 0.0) entry.srsEaseFactor.coerceIn(SrsScheduler.MIN_EASE_FACTOR, SrsScheduler.MAX_EASE_FACTOR) else 2.5,
                    srsIntervalDays = entry.srsIntervalDays.coerceAtLeast(0),
                    srsRepetitions = entry.srsRepetitions.coerceAtLeast(0),
                    srsLapses = entry.srsLapses.coerceAtLeast(0),
                    srsNextReviewAt = entry.srsNextReviewAt.coerceAtLeast(0L),
                    customExamples = userExamples,
                    isFavorite = entry.isFavorite,
                    userNote = entry.userNote.trim().take(500)
                )
            }
            .toList()

        val customEntries = entries
            .filter { it.isCustom }
            .map { it.copy(id = 0L, isCustom = true, customImagePath = "") }

        val customTracks = tracks
            .filter { !it.isBuiltIn }
            .map { it.copy(isBuiltIn = false) }

        val customTrackIds = customTracks.map { it.id }.toSet()
        val entryById = entries.associateBy { it.id }

        val memberships = crossRefs.asSequence()
            .mapNotNull { ref ->
                val entry = entryById[ref.wordId] ?: return@mapNotNull null
                if (ref.trackId in customTrackIds || entry.isCustom) {
                    TrackMembershipSnapshot(trackId = ref.trackId, term = entry.term)
                } else null
            }
            .distinct()
            .toList()

        val payload = BackupPayload(
            version = CURRENT_BACKUP_VERSION,
            exportedAt = exportedAt,
            wordProgress = wordProgress,
            customEntries = customEntries,
            customTracks = customTracks,
            trackMemberships = memberships,
            settings = buildSettingsSnapshot(settings),
            writingSubmissions = writingSubmissions,
            studyLogs = studyLogs,
            savedArticles = savedArticles.map { it.copy(id = 0L) },
            roleplayHistory = roleplayHistory.map { rp ->
                rp.copy(
                    id = 0L,
                    averageScore = if (rp.averageScore.isFinite()) rp.averageScore.coerceIn(0.0, 10.0) else 0.0,
                    turnsCompleted = rp.turnsCompleted.coerceAtLeast(0)
                )
            }
        )
        val json = prettyGson.toJson(payload)
        return BackupExportResult(
            json = json,
            sizeBytes = json.toByteArray(StandardCharsets.UTF_8).size,
            trackedWordsCount = wordProgress.size,
            customWordsCount = customEntries.size,
            studyDaysCount = studyLogs.size,
            writingCount = writingSubmissions.size
        )
    }

    internal fun isValidSyntacticPublicHttpsUrl(raw: String): Boolean {
        val clean = raw.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) return false
        val uri = runCatching { java.net.URI(clean) }.getOrNull() ?: return false
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        if (uri.port != -1 && uri.port != 443) return false
        val host = uri.host?.trim()?.lowercase()?.trim('[', ']')?.trimEnd('.') ?: return false
        if (host.isEmpty()) return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".localhost") || host.endsWith(".internal")) {
            return false
        }
        // Reject IPv6 literals via pure numeric InetAddress parse (zero DNS lookup)
        if (host.contains(':')) {
            val addr = runCatching { java.net.InetAddress.getByName(host) }.getOrNull() ?: return false
            if (com.engapp.lexiflow.data.remote.ArticleWebFetcher.isDisallowedAddress(addr)) return false
            return true
        }
        // Reject non-canonical numeric IPv4 (decimal int, hex 0x..., shortened 127.1, octal 0177.0.0.1)
        val dotParts = host.split('.')
        if (dotParts.size < 2) return false
        val allNumericLike = dotParts.all { p ->
            p.matches(Regex("^(?:0[xX][0-9a-fA-F]+|\\d+)$"))
        }
        if (allNumericLike) {
            if (dotParts.size != 4) return false
            if (dotParts.any { p -> p.startsWith("0x", ignoreCase = true) || (p.length > 1 && p.startsWith("0")) }) {
                return false
            }
            val octets = dotParts.map { it.toIntOrNull() ?: return false }
            if (octets.any { it !in 0..255 }) return false
            val addr = runCatching {
                java.net.InetAddress.getByAddress(ByteArray(4) { i -> octets[i].toByte() })
            }.getOrNull() ?: return false
            if (com.engapp.lexiflow.data.remote.ArticleWebFetcher.isDisallowedAddress(addr)) return false
        }
        return true
    }

    @Suppress("USELESS_ELVIS", "UNCHECKED_CAST")
    private fun sanitizeVocabEntry(entry: VocabEntryEntity, forceCustom: Boolean): VocabEntryEntity? {
        val term = (entry.term as String?).orEmpty().trim()
        if (term.isEmpty()) return null
        val temp = VocabEntryEntity(
            term = term,
            definitionEn = "",
            translationPl = "",
            collocationsJson = (entry.collocationsJson as String?).orEmpty().ifBlank { "[]" },
            examplesJson = (entry.examplesJson as String?).orEmpty().ifBlank { "[]" },
            synonymsJson = (entry.synonymsJson as String?).orEmpty().ifBlank { "[]" }
        )
        val rawCefr = (entry.cefrLevel as String?).orEmpty().trim().uppercase()
        val normCefr = rawCefr.takeIf { it in VALID_CEFR_LEVELS } ?: "C1"
        val rawEntryType = (entry.entryType as String?).orEmpty().trim().uppercase()
        val normEntryType = rawEntryType.takeIf { it in VALID_ENTRY_TYPES } ?: "WORD"
        return VocabEntryEntity(
            id = if (forceCustom) 0L else entry.id,
            term = term,
            phoneticUk = (entry.phoneticUk as String?).orEmpty(),
            phoneticUs = (entry.phoneticUs as String?).orEmpty(),
            partOfSpeech = (entry.partOfSpeech as String?).orEmpty().ifBlank { "word" },
            cefrLevel = normCefr,
            registerTag = (entry.registerTag as String?).orEmpty().ifBlank { "Formal" },
            entryType = normEntryType,
            definitionEn = (entry.definitionEn as String?).orEmpty(),
            translationPl = (entry.translationPl as String?).orEmpty(),
            nuanceNote = (entry.nuanceNote as String?).orEmpty(),
            collocationsJson = encodeStrings(temp.collocations()),
            examplesJson = encodeExamples(temp.examples()),
            synonymsJson = encodeStrings(temp.synonyms()),
            etymology = (entry.etymology as String?).orEmpty(),
            knowledgeState = (entry.knowledgeState as String?).orEmpty().takeIf { it in VALID_KNOWLEDGE_STATES }
                ?: if (forceCustom) KnowledgeState.TO_LEARN else KnowledgeState.UNSEEN,
            srsEaseFactor = if (entry.srsEaseFactor.isFinite() && entry.srsEaseFactor > 0.0) entry.srsEaseFactor.coerceIn(SrsScheduler.MIN_EASE_FACTOR, SrsScheduler.MAX_EASE_FACTOR) else 2.5,
            srsIntervalDays = entry.srsIntervalDays.coerceAtLeast(0),
            srsRepetitions = entry.srsRepetitions.coerceAtLeast(0),
            srsLapses = entry.srsLapses.coerceAtLeast(0),
            srsNextReviewAt = entry.srsNextReviewAt.coerceAtLeast(0L),
            visualScene = (entry.visualScene as String?).orEmpty()
                .trim().takeIf { it.matches(safeAssetKeyRx) } ?: "prism",
            visualMetaphor = (entry.visualMetaphor as String?).orEmpty(),
            artAssetKey = (entry.artAssetKey as String?).orEmpty()
                .trim().takeIf { it.matches(safeAssetKeyRx) }.orEmpty(),
            customImagePath = "",
            audioUkUrl = (entry.audioUkUrl as String?).orEmpty().trim().takeIf { isValidSyntacticPublicHttpsUrl(it) }.orEmpty(),
            frequencyRank = if (entry.frequencyRank > 0) entry.frequencyRank else 9999,
            wordFamily = (entry.wordFamily as String?).orEmpty(),
            polishTrap = (entry.polishTrap as String?).orEmpty(),
            imagePrompt = (entry.imagePrompt as String?).orEmpty(),
            isFavorite = entry.isFavorite,
            userNote = (entry.userNote as String?).orEmpty().trim().take(500),
            isCustom = if (forceCustom) true else entry.isCustom,
            createdAt = if (entry.createdAt > 0L) entry.createdAt else System.currentTimeMillis()
        )
    }

    @Suppress("USELESS_ELVIS", "UNCHECKED_CAST")
    fun parseAndValidate(rawJson: String): Result<BackupPayload> = runCatching {
        val trimmed = rawJson.removePrefix("\uFEFF").trim()
        require(trimmed.isNotEmpty()) { "Backup JSON is empty." }
        val byteLen = trimmed.toByteArray(StandardCharsets.UTF_8).size
        require(byteLen <= MAX_BACKUP_BYTES) { "Backup file exceeds 15 MB limit." }
        require(checkJsonNestingDepth(trimmed)) { "Backup JSON exceeds maximum nesting depth ($MAX_JSON_NESTING_DEPTH)." }

        val parsedElement = JsonParser.parseString(trimmed)
        require(parsedElement.isJsonObject) { "Backup JSON must be an object." }
        val rootObj = parsedElement.asJsonObject
        require(RECOGNIZED_ROOT_KEYS.any { rootObj.has(it) }) {
            "File does not appear to be a LexiFlow backup."
        }
        fun requireArrayCap(key: String, max: Int) {
            val el = rootObj.get(key)
            if (el != null && el.isJsonArray) {
                require(el.asJsonArray.size() <= max) { "Backup collection '$key' exceeds maximum limit ($max)." }
            }
        }
        requireArrayCap("wordProgress", MAX_ENTRIES_CAP)
        requireArrayCap("customEntries", MAX_ENTRIES_CAP)
        requireArrayCap("entries", MAX_ENTRIES_CAP)
        requireArrayCap("writingSubmissions", MAX_WRITING_SUBMISSIONS_CAP)
        requireArrayCap("savedArticles", MAX_SAVED_ARTICLES_CAP)
        requireArrayCap("roleplayHistory", MAX_ROLEPLAY_HISTORY_CAP)
        requireArrayCap("customTracks", MAX_TRACKS_CAP)
        requireArrayCap("tracks", MAX_TRACKS_CAP)
        requireArrayCap("studyLogs", MAX_STUDY_LOGS_CAP)
        requireArrayCap("trackMemberships", MAX_ENTRIES_CAP * 4)
        requireArrayCap("crossRefs", MAX_ENTRIES_CAP * 4)

        val raw = prettyGson.fromJson(rootObj, BackupPayload::class.java)
            ?: error("Invalid backup JSON format.")

        val safeProgress = ((raw.wordProgress as List<WordProgressSnapshot?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { snap ->
                val term = (snap.term as String?).orEmpty().trim()
                if (term.isEmpty()) null else WordProgressSnapshot(
                    term = term,
                    knowledgeState = (snap.knowledgeState as String?).orEmpty().takeIf { it in VALID_KNOWLEDGE_STATES }
                        ?: KnowledgeState.UNSEEN,
                    srsEaseFactor = if (snap.srsEaseFactor.isFinite() && snap.srsEaseFactor > 0.0) snap.srsEaseFactor.coerceIn(SrsScheduler.MIN_EASE_FACTOR, SrsScheduler.MAX_EASE_FACTOR) else 2.5,
                    srsIntervalDays = snap.srsIntervalDays.coerceAtLeast(0),
                    srsRepetitions = snap.srsRepetitions.coerceAtLeast(0),
                    srsLapses = snap.srsLapses.coerceAtLeast(0),
                    srsNextReviewAt = snap.srsNextReviewAt.coerceAtLeast(0L),
                    customExamples = ((snap.customExamples as List<ExampleSentence?>?) ?: emptyList())
                        .filterNotNull()
                        .filter { ex -> (ex.sentence as String?).orEmpty().isNotBlank() }
                        .map { ex ->
                            ExampleSentence(
                                contextLabel = (ex.contextLabel as String?).orEmpty().ifBlank { "Custom" },
                                sentence = (ex.sentence as String?).orEmpty().trim()
                            )
                        },
                    isFavorite = snap.isFavorite,
                    userNote = (snap.userNote as String?).orEmpty().trim().take(500)
                )
            }
        val safeCustomEntries = ((raw.customEntries as List<VocabEntryEntity?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { sanitizeVocabEntry(it, forceCustom = true) }
        val safeCustomTracks = ((raw.customTracks as List<TrackEntity?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { t ->
                val id = (t.id as String?).orEmpty().trim()
                val title = (t.title as String?).orEmpty().trim()
                if (id.isEmpty() || title.isEmpty()) null else TrackEntity(
                    id = id,
                    title = title,
                    description = (t.description as String?).orEmpty(),
                    levelRange = (t.levelRange as String?).orEmpty().ifBlank { "C1–C2" },
                    iconName = (t.iconName as String?).orEmpty().ifBlank { "bookmark" },
                    isBuiltIn = false,
                    createdAt = if (t.createdAt > 0L) t.createdAt else System.currentTimeMillis()
                )
            }
        val safeMemberships = ((raw.trackMemberships as List<TrackMembershipSnapshot?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { m ->
                val tid = (m.trackId as String?).orEmpty().trim()
                val term = (m.term as String?).orEmpty().trim()
                if (tid.isEmpty() || term.isEmpty()) null else TrackMembershipSnapshot(trackId = tid, term = term)
            }
        val safeWriting = ((raw.writingSubmissions as List<WritingSubmissionEntity?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { w ->
                val sentence = (w.userSentence as String?).orEmpty().trim()
                if (sentence.isEmpty()) null else WritingSubmissionEntity(
                    id = w.id,
                    targetWordId = w.targetWordId,
                    targetTerm = (w.targetTerm as String?).orEmpty(),
                    userSentence = sentence,
                    correctedSentence = (w.correctedSentence as String?).orEmpty(),
                    c2UpgradeSentence = (w.c2UpgradeSentence as String?).orEmpty(),
                    feedbackPl = (w.feedbackPl as String?).orEmpty(),
                    collocationTipsJson = (w.collocationTipsJson as String?).orEmpty()
                        .takeIf { raw -> raw.isNotBlank() && runCatching { JsonParser.parseString(raw).isJsonArray }.getOrDefault(false) }
                        ?: "[]",
                    scoreGrammar = w.scoreGrammar.coerceIn(0, 10),
                    scoreNaturalness = w.scoreNaturalness.coerceIn(0, 10),
                    scoreRegister = w.scoreRegister.coerceIn(0, 10),
                    usedTargetCorrectly = w.usedTargetCorrectly,
                    providerUsed = (w.providerUsed as String?).orEmpty().ifBlank { "LOCAL_HEURISTIC" },
                    createdAt = if (w.createdAt > 0L) w.createdAt else System.currentTimeMillis()
                )
            }
        val safeLogs = ((raw.studyLogs as List<StudyLogEntity?>?) ?: emptyList())
            .filterNotNull()
            .filter { it.epochDay > 0L }
            .map { log ->
                log.copy(
                    reviewsDone = log.reviewsDone.coerceAtLeast(0),
                    wordsLearned = log.wordsLearned.coerceAtLeast(0),
                    writingDone = log.writingDone.coerceAtLeast(0),
                    pointsEarned = log.pointsEarned.coerceAtLeast(0)
                )
            }
        val safeSavedArticles = ((raw.savedArticles as List<SavedArticleEntity?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { art ->
                val body = (art.body as String?).orEmpty().trim()
                if (body.isEmpty()) null else SavedArticleEntity(
                    id = 0L,
                    title = (art.title as String?).orEmpty().trim().ifBlank { "Saved Article" },
                    source = (art.source as String?).orEmpty().trim(),
                    sourceUrl = (art.sourceUrl as String?).orEmpty().trim()
                        .takeIf { isValidSyntacticPublicHttpsUrl(it) }.orEmpty(),
                    body = body,
                    isRead = art.isRead,
                    createdAt = if (art.createdAt > 0L) art.createdAt else System.currentTimeMillis()
                )
            }
        val safeRoleplayHistory = ((raw.roleplayHistory as List<RoleplayHistoryEntity?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { rp ->
                val title = (rp.scenarioTitle as String?).orEmpty().trim()
                if (title.isEmpty()) null else RoleplayHistoryEntity(
                    id = 0L,
                    scenarioId = (rp.scenarioId as String?).orEmpty().trim().ifBlank { "custom" },
                    scenarioTitle = title,
                    roleTitle = (rp.roleTitle as String?).orEmpty().trim().ifBlank { "Partner" },
                    registerBadge = (rp.registerBadge as String?).orEmpty().trim().ifBlank { "Custom" },
                    isCustomScenario = rp.isCustomScenario,
                    missionWordsJson = (rp.missionWordsJson as String?).orEmpty()
                        .takeIf { raw -> raw.isNotBlank() && runCatching { JsonParser.parseString(raw).isJsonArray }.getOrDefault(false) }
                        ?: "[]",
                    usedWordsJson = (rp.usedWordsJson as String?).orEmpty()
                        .takeIf { raw -> raw.isNotBlank() && runCatching { JsonParser.parseString(raw).isJsonArray }.getOrDefault(false) }
                        ?: "[]",
                    transcriptJson = (rp.transcriptJson as String?).orEmpty()
                        .takeIf { raw -> raw.isNotBlank() && runCatching { JsonParser.parseString(raw).isJsonArray }.getOrDefault(false) }
                        ?: "[]",
                    turnsCompleted = rp.turnsCompleted.coerceAtLeast(0),
                    averageScore = if (rp.averageScore.isFinite()) rp.averageScore.coerceIn(0.0, 10.0) else 0.0,
                    summaryText = (rp.summaryText as String?).orEmpty(),
                    createdAt = if (rp.createdAt > 0L) rp.createdAt else System.currentTimeMillis()
                )
            }
        val safeLegacyEntries = ((raw.entries as List<VocabEntryEntity?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { sanitizeVocabEntry(it, forceCustom = false) }
        val safeLegacyTracks = ((raw.tracks as List<TrackEntity?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { t ->
                val id = (t.id as String?).orEmpty().trim()
                val title = (t.title as String?).orEmpty().trim()
                if (id.isEmpty() || title.isEmpty()) null else TrackEntity(
                    id = id,
                    title = title,
                    description = (t.description as String?).orEmpty(),
                    levelRange = (t.levelRange as String?).orEmpty().ifBlank { "C1–C2" },
                    iconName = (t.iconName as String?).orEmpty().ifBlank { "auto_awesome" },
                    isBuiltIn = t.isBuiltIn,
                    createdAt = if (t.createdAt > 0L) t.createdAt else System.currentTimeMillis()
                )
            }
        val safeLegacyCrossRefs = ((raw.crossRefs as List<TrackWordCrossRef?>?) ?: emptyList())
            .filterNotNull()
            .mapNotNull { ref ->
                val tid = (ref.trackId as String?).orEmpty().trim()
                if (tid.isEmpty() || ref.wordId <= 0L) null else TrackWordCrossRef(trackId = tid, wordId = ref.wordId)
            }

        val hasExplicitVersion = rootObj.has("version") && !rootObj.get("version").isJsonNull
        val hasV4Fields = rootObj.has("wordProgress") || rootObj.has("customEntries") || rootObj.has("customTracks")
        val resolvedVersion = if (!hasExplicitVersion && rootObj.has("entries") && !hasV4Fields) {
            1
        } else {
            raw.version
        }

        raw.copy(
            version = resolvedVersion,
            wordProgress = safeProgress,
            customEntries = safeCustomEntries,
            customTracks = safeCustomTracks,
            trackMemberships = safeMemberships,
            writingSubmissions = safeWriting,
            studyLogs = safeLogs,
            savedArticles = safeSavedArticles,
            roleplayHistory = safeRoleplayHistory,
            entries = safeLegacyEntries,
            tracks = safeLegacyTracks,
            crossRefs = safeLegacyCrossRefs
        )
    }

    fun isV4Payload(payload: BackupPayload): Boolean {
        if (payload.version < CURRENT_BACKUP_VERSION &&
            payload.entries.isNotEmpty() &&
            payload.wordProgress.isEmpty() &&
            payload.customEntries.isEmpty() &&
            payload.customTracks.isEmpty()
        ) {
            return false
        }
        return payload.version >= CURRENT_BACKUP_VERSION ||
            payload.wordProgress.isNotEmpty() ||
            payload.customEntries.isNotEmpty() ||
            payload.customTracks.isNotEmpty() ||
            payload.settings != null
    }

    fun preview(payload: BackupPayload): BackupPreview {
        val isV4 = isV4Payload(payload)
        val tracked = if (isV4) payload.wordProgress.size else payload.entries.count { !it.isCustom }
        val customWords = if (isV4) payload.customEntries.size else payload.entries.count { it.isCustom }
        val customTracks = if (isV4) payload.customTracks.size else payload.tracks.count { !it.isBuiltIn }
        val hasSettings = payload.settings != null ||
            payload.profile != null ||
            !payload.appLanguage.isNullOrBlank() ||
            payload.reminderEnabled != null ||
            payload.reminderHour != null ||
            payload.reminderMinute != null ||
            payload.reminderSmartMode != null
        return BackupPreview(
            version = payload.version,
            exportedAt = payload.exportedAt,
            trackedWordsCount = tracked,
            customWordsCount = customWords,
            customTracksCount = customTracks,
            studyDaysCount = payload.studyLogs.size,
            writingCount = payload.writingSubmissions.size,
            hasSettings = hasSettings
        )
    }

    fun mergeProgressOntoEntry(
        existing: VocabEntryEntity,
        snap: WordProgressSnapshot
    ): VocabEntryEntity {
        fun stateRank(s: String): Int = when (s) {
            KnowledgeState.KNOWN -> 2
            KnowledgeState.TO_LEARN -> 1
            else -> 0
        }
        val safeState = snap.knowledgeState.takeIf { it in VALID_KNOWLEDGE_STATES }
            ?: existing.knowledgeState
        val mergedState = if (stateRank(safeState) >= stateRank(existing.knowledgeState)) {
            safeState
        } else {
            existing.knowledgeState
        }
        val mergedExamples = if (snap.customExamples.isNotEmpty()) {
            val cleaned = snap.customExamples.filter { it.sentence.isNotBlank() }
            (cleaned + existing.examples())
                .distinctBy { it.sentence.trim().lowercase() }
        } else {
            existing.examples()
        }
        val tiedRepsInterval = snap.srsRepetitions == existing.srsRepetitions && snap.srsIntervalDays == existing.srsIntervalDays
        val adoptIncomingSrs = (existing.knowledgeState == KnowledgeState.UNSEEN && safeState != KnowledgeState.UNSEEN) ||
            snap.srsRepetitions > existing.srsRepetitions ||
            (snap.srsRepetitions == existing.srsRepetitions && snap.srsIntervalDays > existing.srsIntervalDays) ||
            (tiedRepsInterval && (snap.srsLapses > existing.srsLapses ||
                (snap.srsLapses == existing.srsLapses && snap.srsNextReviewAt > existing.srsNextReviewAt)))
        val mergedNextReviewAt = when {
            !adoptIncomingSrs -> existing.srsNextReviewAt
            tiedRepsInterval && snap.srsLapses > existing.srsLapses ->
                maxOf(snap.srsNextReviewAt.coerceAtLeast(0L), existing.srsNextReviewAt)
            else -> snap.srsNextReviewAt.coerceAtLeast(0L)
        }
        return existing.copy(
            knowledgeState = mergedState,
            srsEaseFactor = if (adoptIncomingSrs && snap.srsEaseFactor.isFinite() && snap.srsEaseFactor > 0.0) {
                snap.srsEaseFactor.coerceIn(SrsScheduler.MIN_EASE_FACTOR, SrsScheduler.MAX_EASE_FACTOR)
            } else {
                existing.srsEaseFactor
            },
            srsIntervalDays = if (adoptIncomingSrs) snap.srsIntervalDays.coerceAtLeast(0) else existing.srsIntervalDays,
            srsRepetitions = if (adoptIncomingSrs) snap.srsRepetitions.coerceAtLeast(0) else existing.srsRepetitions,
            srsLapses = if (adoptIncomingSrs) snap.srsLapses.coerceAtLeast(0) else existing.srsLapses,
            srsNextReviewAt = mergedNextReviewAt,
            examplesJson = encodeExamples(mergedExamples),
            isFavorite = snap.isFavorite || existing.isFavorite,
            userNote = snap.userNote.trim().ifBlank { existing.userNote }
        )
    }

    fun mergeSettings(
        current: AppSettings,
        payload: BackupPayload
    ): Pair<AppSettings, Boolean> {
        val snap = payload.settings
        val incomingProfile = snap?.profile ?: payload.profile
        val incomingLang = snap?.appLanguage ?: payload.appLanguage
        val incomingReminderEnabled = snap?.reminderEnabled ?: payload.reminderEnabled
        val incomingReminderHour = snap?.reminderHour ?: payload.reminderHour
        val incomingReminderMinute = snap?.reminderMinute ?: payload.reminderMinute
        val incomingReminderSmart = snap?.reminderSmartMode ?: payload.reminderSmartMode

        val hasAny = snap != null ||
            incomingProfile != null ||
            !incomingLang.isNullOrBlank() ||
            incomingReminderEnabled != null ||
            incomingReminderHour != null ||
            incomingReminderMinute != null ||
            incomingReminderSmart != null

        if (!hasAny) return current to false

        val validQuizJson = (snap?.quizBestScoresJson as String?)?.takeIf { raw ->
            raw.isNotBlank() && runCatching { JsonParser.parseString(raw).isJsonObject }.getOrDefault(false)
        }
        val mergedQuizScoresJson = if (validQuizJson != null) {
            runCatching {
                val type = object : com.google.gson.reflect.TypeToken<Map<String, Int?>>() {}.type
                val curMap = prettyGson.fromJson<Map<String, Int?>>(current.quizBestScoresJson, type) ?: emptyMap()
                val out = LinkedHashMap<String, Int>()
                curMap.forEach { (k, v) ->
                    if (v != null && v >= 0) out[k] = v
                }
                val incObj = JsonParser.parseString(validQuizJson).asJsonObject
                incObj.entrySet().forEach { (k, el) ->
                    if (k.isNotBlank() && el != null && el.isJsonPrimitive && el.asJsonPrimitive.isNumber) {
                        val vLong = runCatching { el.asLong }.getOrNull()
                        if (vLong != null && vLong >= 0L) {
                            val v = vLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                            val prev = out[k] ?: 0
                            if (v > prev) out[k] = v
                        }
                    }
                }
                compactGson.toJson(out)
            }.getOrDefault(current.quizBestScoresJson)
        } else {
            current.quizBestScoresJson
        }

        // Explicitly preserve current API keys, activeProvider, models, and customBaseUrl
        val merged = current.copy(
            profile = incomingProfile?.let { ProfileCatalog.sanitizeProfile(it) } ?: current.profile,
            appLanguage = incomingLang?.takeIf { it.isNotBlank() }?.let { AppLang.fromCode(it).code }
                ?: current.appLanguage,
            themeMode = snap?.themeMode?.takeIf { it in VALID_THEMES } ?: current.themeMode,
            accent = snap?.accent?.takeIf { it in VALID_ACCENTS } ?: current.accent,
            speechRate = snap?.speechRate?.takeIf { it.isFinite() }?.coerceIn(0.6f, 1.4f) ?: current.speechRate,
            ukVoiceName = snap?.ukVoiceName ?: current.ukVoiceName,
            usVoiceName = snap?.usVoiceName ?: current.usVoiceName,
            plVoiceName = snap?.plVoiceName ?: current.plVoiceName,
            randomizeUkVoice = snap?.randomizeUkVoice ?: current.randomizeUkVoice,
            preferNativeUkAudio = snap?.preferNativeUkAudio ?: current.preferNativeUkAudio,
            dailyGoal = snap?.dailyGoal?.coerceIn(5, 100) ?: current.dailyGoal,
            dailyPointGoal = snap?.dailyPointGoal?.coerceIn(50, 1000) ?: current.dailyPointGoal,
            autoGenerateArt = snap?.autoGenerateArt ?: current.autoGenerateArt,
            autoSpeakOnSwipe = snap?.autoSpeakOnSwipe ?: current.autoSpeakOnSwipe,
            quizBestScoresJson = mergedQuizScoresJson,
            totalQuizzesCompleted = maxOf(current.totalQuizzesCompleted, snap?.totalQuizzesCompleted?.coerceAtLeast(0) ?: 0),
            reminderEnabled = incomingReminderEnabled ?: current.reminderEnabled,
            reminderHour = (incomingReminderHour ?: current.reminderHour).coerceIn(0, 23),
            reminderMinute = (incomingReminderMinute ?: current.reminderMinute).coerceIn(0, 59),
            reminderSmartMode = incomingReminderSmart ?: current.reminderSmartMode,
            textScale = snap?.textScale?.takeIf { it.isFinite() }?.let { TextScalePreset.clamp(it) } ?: current.textScale,
            hapticsEnabled = snap?.hapticsEnabled ?: current.hapticsEnabled,
            soundEffectsEnabled = snap?.soundEffectsEnabled ?: current.soundEffectsEnabled,
            syncQuizToSrs = snap?.syncQuizToSrs ?: current.syncQuizToSrs,
            lastDailyChallengeDay = maxOf(current.lastDailyChallengeDay, snap?.lastDailyChallengeDay?.coerceAtLeast(0L) ?: 0L),
            uiStyle = snap?.uiStyle?.let { raw ->
                UiStyle.entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) }?.key
            } ?: current.uiStyle,
            applePalette = snap?.applePalette?.let { raw ->
                ApplePalette.entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) }?.key
            } ?: current.applePalette
        )
        return merged to true
    }
}

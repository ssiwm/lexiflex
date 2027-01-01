package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.AiProvider
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.TrackEntity
import com.engapp.lexiflow.data.local.TrackWordCrossRef
import com.engapp.lexiflow.data.local.UserProfile
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.WritingSubmissionEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.WordProgressSnapshot
import com.engapp.lexiflow.domain.BackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BackupCodecTest {

    @Test
    fun buildBackupV4_omitsUntouchedBuiltInsAndNeverLeaksApiKeys() {
        val untouched = VocabEntryEntity(
            id = 1,
            term = "ubiquitous",
            definitionEn = "Present everywhere.",
            translationPl = "wszechobecny",
            knowledgeState = KnowledgeState.UNSEEN,
            isCustom = false
        )
        val touched = VocabEntryEntity(
            id = 2,
            term = "ameliorate",
            definitionEn = "Make something better.",
            translationPl = "ulepszać",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsRepetitions = 3,
            srsIntervalDays = 6,
            srsEaseFactor = 2.6,
            srsNextReviewAt = 1_700_000_000_000L,
            examplesJson = encodeExamples(
                listOf(
                    ExampleSentence("News", "Built-in example."),
                    ExampleSentence("Article", "User saved article quote.")
                )
            ),
            isCustom = false
        )
        val custom = VocabEntryEntity(
            id = 99,
            term = "my bespoke phrase",
            definitionEn = "Custom def.",
            translationPl = "własny zwrot",
            knowledgeState = KnowledgeState.TO_LEARN,
            isCustom = true
        )
        val builtInTrack = TrackEntity(id = "cpe_core", title = "CPE Core", description = "d", isBuiltIn = true)
        val customTrack = TrackEntity(id = "custom_1", title = "My List", description = "d", isBuiltIn = false)
        val refs = listOf(
            TrackWordCrossRef("cpe_core", 1),
            TrackWordCrossRef("custom_1", 2),
            TrackWordCrossRef("cpe_core", 99)
        )
        val settings = AppSettings(
            activeProvider = AiProvider.GEMINI,
            geminiApiKey = "SECRET_GEMINI_KEY_XYZ",
            claudeApiKey = "SECRET_CLAUDE_KEY_123",
            openAiApiKey = "SECRET_OPENAI_KEY_456",
            customApiKey = "SECRET_CUSTOM_KEY_789",
            profile = UserProfile(displayName = "macvv", onboardingCompleted = true),
            appLanguage = "PL",
            themeMode = "LIGHT",
            accent = "UK",
            speechRate = 0.85f,
            dailyGoal = 25,
            dailyPointGoal = 200,
            quizBestScoresJson = """{"SPEED_MATCH":85}""",
            totalQuizzesCompleted = 7,
            reminderEnabled = true,
            reminderHour = 19,
            reminderMinute = 30,
            reminderSmartMode = false
        )

        val result = BackupCodec.buildBackupV4(
            entries = listOf(untouched, touched, custom),
            tracks = listOf(builtInTrack, customTrack),
            crossRefs = refs,
            writingSubmissions = listOf(
                WritingSubmissionEntity(
                    id = 1,
                    userSentence = "Test.",
                    correctedSentence = "Test.",
                    c2UpgradeSentence = "Test.",
                    feedbackPl = "ok"
                )
            ),
            studyLogs = listOf(StudyLogEntity(epochDay = 20_000, reviewsDone = 5, pointsEarned = 55)),
            settings = settings,
            exportedAt = 1_798_410_000_000L
        )

        assertEquals(1, result.trackedWordsCount)
        assertEquals(1, result.customWordsCount)
        assertEquals(1, result.studyDaysCount)
        assertEquals(1, result.writingCount)
        assertFalse(result.json.contains("SECRET_GEMINI_KEY_XYZ"))
        assertFalse(result.json.contains("SECRET_CLAUDE_KEY_123"))
        assertFalse(result.json.contains("SECRET_OPENAI_KEY_456"))
        assertFalse(result.json.contains("SECRET_CUSTOM_KEY_789"))
        assertFalse(result.json.contains("ubiquitous"))
        assertTrue(result.json.contains("ameliorate"))
        assertTrue(result.json.contains("User saved article quote."))
        assertFalse(result.json.contains("Built-in example."))
        assertTrue(result.json.contains("my bespoke phrase"))
        assertTrue(result.json.contains("SPEED_MATCH"))
    }

    @Test
    fun buildBackupV4_staysCompactFor1000EntriesWith20Touched() {
        val entries = (1..1000).map { i ->
            VocabEntryEntity(
                id = i.toLong(),
                term = "word_$i",
                definitionEn = "A detailed C1-C2 definition repeated to simulate realistic payload size #$i.",
                translationPl = "bardzo szczegółowe polskie tłumaczenie #$i",
                nuanceNote = "Detailed register note and usage guidance #$i.",
                knowledgeState = if (i <= 20) KnowledgeState.TO_LEARN else KnowledgeState.UNSEEN,
                srsRepetitions = if (i <= 20) 2 else 0,
                srsIntervalDays = if (i <= 20) 4 else 0,
                isCustom = false
            )
        }
        val result = BackupCodec.buildBackupV4(
            entries = entries,
            tracks = emptyList(),
            crossRefs = emptyList(),
            writingSubmissions = emptyList(),
            studyLogs = listOf(StudyLogEntity(epochDay = 20_000, reviewsDone = 10, pointsEarned = 100)),
            settings = AppSettings()
        )
        assertEquals(20, result.trackedWordsCount)
        assertTrue("Expected compact backup (<15 KB), got ${result.sizeBytes} bytes", result.sizeBytes < 15 * 1024)
    }

    @Test
    fun mergeProgressOntoEntry_preservesCatalogAndMergesCustomExamples() {
        val existing = VocabEntryEntity(
            id = 5,
            term = "cogent",
            definitionEn = "Clear, logical, and convincing.",
            translationPl = "przekonujący",
            artAssetKey = "word_cogent",
            phoneticUk = "/ˈkəʊdʒənt/",
            examplesJson = encodeExamples(listOf(ExampleSentence("News", "A cogent argument.")))
        )
        val snap = com.engapp.lexiflow.data.local.WordProgressSnapshot(
            term = "cogent",
            knowledgeState = KnowledgeState.KNOWN,
            srsEaseFactor = 9.0, // should clamp to 4.0
            srsIntervalDays = 14,
            srsRepetitions = 4,
            srsLapses = 1,
            srsNextReviewAt = 1_799_000_000_000L,
            customExamples = listOf(
                ExampleSentence("Article", "Saved from The Economist."),
                ExampleSentence("News", "A cogent argument.") // duplicate should dedupe
            )
        )
        val merged = BackupCodec.mergeProgressOntoEntry(existing, snap)
        assertEquals("word_cogent", merged.artAssetKey)
        assertEquals("/ˈkəʊdʒənt/", merged.phoneticUk)
        assertEquals(KnowledgeState.KNOWN, merged.knowledgeState)
        assertEquals(3.5, merged.srsEaseFactor, 0.001)
        assertEquals(14, merged.srsIntervalDays)
        assertEquals(2, merged.examples().size)

        // Note/favorite-only UNSEEN snapshot must never downgrade local KNOWN progress
        val favOnly = com.engapp.lexiflow.data.local.WordProgressSnapshot(
            term = "cogent",
            knowledgeState = KnowledgeState.UNSEEN,
            isFavorite = true,
            userNote = "Keep this note"
        )
        val nonDowngraded = BackupCodec.mergeProgressOntoEntry(merged, favOnly)
        assertEquals(KnowledgeState.KNOWN, nonDowngraded.knowledgeState)
        assertEquals(14, nonDowngraded.srsIntervalDays)
        assertEquals(4, nonDowngraded.srsRepetitions)
        assertTrue(nonDowngraded.srsNextReviewAt > 0L)
        assertTrue(nonDowngraded.isFavorite)
        assertEquals("Keep this note", nonDowngraded.userNote)
    }

    @Test
    fun r2_handlesMissingVersionLegacyAndNullNestedArraysAndPrivateUrls() {
        val legacyNoVersion = """
            {
              "entries": [
                {
                  "id": 1,
                  "term": "cogent",
                  "definitionEn": "Clear",
                  "translationPl": "przekonujący",
                  "audioUkUrl": "https://127.0.0.1/evil.mp3",
                  "collocationsJson": "[null, \"cogent argument\"]",
                  "examplesJson": "[null, {\"contextLabel\":null,\"sentence\":null}, {\"contextLabel\":\"BBC\",\"sentence\":\"A cogent case.\"}]"
                }
              ],
              "savedArticles": [
                {
                  "title": "Bad URL",
                  "sourceUrl": "https://192.168.1.1/secret",
                  "body": "Article text"
                }
              ]
            }
        """.trimIndent()
        val payload = BackupCodec.parseAndValidate(legacyNoVersion).getOrThrow()
        assertEquals(1, payload.version)
        assertFalse(BackupCodec.isV4Payload(payload))
        assertEquals(1, payload.entries.size)
        assertEquals("", payload.entries[0].audioUkUrl)
        assertEquals(listOf("cogent argument"), payload.entries[0].collocations())
        assertEquals(1, payload.entries[0].examples().size)
        assertEquals("", payload.savedArticles[0].sourceUrl)
    }

    @Test
    fun mergeSettings_restoresAllPreferencesAndPreservesApiKeys() {
        val current = AppSettings(
            activeProvider = AiProvider.CLAUDE,
            geminiApiKey = "KEEP_GEMINI",
            claudeApiKey = "KEEP_CLAUDE",
            openAiApiKey = "KEEP_OPENAI",
            customApiKey = "KEEP_CUSTOM",
            appLanguage = "PL",
            themeMode = "DARK"
        )
        val exported = BackupCodec.buildBackupV4(
            entries = emptyList(),
            tracks = emptyList(),
            crossRefs = emptyList(),
            writingSubmissions = emptyList(),
            studyLogs = emptyList(),
            settings = AppSettings(
                profile = UserProfile(displayName = "macvv", onboardingCompleted = true),
                appLanguage = "EN",
                themeMode = "LIGHT",
                accent = "US",
                speechRate = 1.15f,
                ukVoiceName = "en-gb-x-rjs-local",
                preferNativeUkAudio = false,
                dailyGoal = 30,
                dailyPointGoal = 250,
                autoGenerateArt = true,
                autoSpeakOnSwipe = true,
                quizBestScoresJson = """{"TRAP_DUEL":92}""",
                totalQuizzesCompleted = 12,
                reminderEnabled = true,
                reminderHour = 21,
                reminderMinute = 15,
                reminderSmartMode = false,
                textScale = 1.30f,
                applePalette = "CLASSIC_BLUE"
            )
        )
        val payload = BackupCodec.parseAndValidate(exported.json).getOrThrow()
        val (merged, restored) = BackupCodec.mergeSettings(current, payload)
        assertTrue(restored)
        assertEquals("KEEP_GEMINI", merged.geminiApiKey)
        assertEquals("KEEP_CLAUDE", merged.claudeApiKey)
        assertEquals("KEEP_OPENAI", merged.openAiApiKey)
        assertEquals("KEEP_CUSTOM", merged.customApiKey)
        assertEquals(AiProvider.CLAUDE, merged.activeProvider)
        assertEquals("macvv", merged.profile.displayName)
        assertEquals("EN", merged.appLanguage)
        assertEquals("LIGHT", merged.themeMode)
        assertEquals("US", merged.accent)
        assertEquals(1.15f, merged.speechRate, 0.001f)
        assertEquals("en-gb-x-rjs-local", merged.ukVoiceName)
        assertFalse(merged.preferNativeUkAudio)
        assertEquals(30, merged.dailyGoal)
        assertEquals(250, merged.dailyPointGoal)
        assertTrue(merged.autoGenerateArt)
        assertTrue(merged.autoSpeakOnSwipe)
        assertEquals("""{"TRAP_DUEL":92}""", merged.quizBestScoresJson)
        assertEquals(12, merged.totalQuizzesCompleted)
        assertTrue(merged.reminderEnabled)
        assertEquals(21, merged.reminderHour)
        assertEquals(15, merged.reminderMinute)
        assertFalse(merged.reminderSmartMode)
        assertEquals(1.30f, merged.textScale, 0.001f)
        assertEquals("CLASSIC_BLUE", merged.applePalette)
    }

    @Test
    fun r7_unseenSnapshotOntoUnseenEntryPreservesLocalLapsesAndEase() {
        val localUnseen = VocabEntryEntity(
            id = 42,
            term = "recalcitrant",
            definitionEn = "Uncooperative",
            translationPl = "krnąbrny",
            knowledgeState = KnowledgeState.UNSEEN,
            srsEaseFactor = 1.9,
            srsIntervalDays = 0,
            srsRepetitions = 0,
            srsLapses = 2,
            srsNextReviewAt = 12_345L
        )
        val favOnlyUnseen = com.engapp.lexiflow.data.local.WordProgressSnapshot(
            term = "recalcitrant",
            knowledgeState = KnowledgeState.UNSEEN,
            srsEaseFactor = 2.5,
            srsIntervalDays = 0,
            srsRepetitions = 0,
            srsLapses = 0,
            srsNextReviewAt = 0L,
            isFavorite = true,
            userNote = "Keep note"
        )
        val merged = BackupCodec.mergeProgressOntoEntry(localUnseen, favOnlyUnseen)
        assertEquals(KnowledgeState.UNSEEN, merged.knowledgeState)
        assertEquals(2, merged.srsLapses)
        assertEquals(1.9, merged.srsEaseFactor, 0.0001)
        assertEquals(12_345L, merged.srsNextReviewAt)
        assertTrue(merged.isFavorite)
        assertEquals("Keep note", merged.userNote)

        val learningSnap = favOnlyUnseen.copy(
            knowledgeState = KnowledgeState.TO_LEARN,
            srsEaseFactor = 2.3,
            srsLapses = 0,
            srsNextReviewAt = 99_000L
        )
        val promoted = BackupCodec.mergeProgressOntoEntry(localUnseen, learningSnap)
        assertEquals(KnowledgeState.TO_LEARN, promoted.knowledgeState)
        assertEquals(2.3, promoted.srsEaseFactor, 0.0001)
        assertEquals(99_000L, promoted.srsNextReviewAt)
    }

    @Test
    fun mergeSettings_clampsOutOfRangeTextScaleAndPreservesOnLegacyBackup() {
        val current = AppSettings(textScale = 1.30f)
        val outOfRangeJson = """
            {
              "version": 4,
              "settings": { "textScale": 9.0 }
            }
        """.trimIndent()
        val parsedOutOfRange = BackupCodec.parseAndValidate(outOfRangeJson).getOrThrow()
        val (clamped, restoredClamped) = BackupCodec.mergeSettings(current, parsedOutOfRange)
        assertTrue(restoredClamped)
        assertEquals(1.45f, clamped.textScale, 0.001f)

        val legacyJson = """
            {
              "version": 3,
              "appLanguage": "EN"
            }
        """.trimIndent()
        val parsedLegacy = BackupCodec.parseAndValidate(legacyJson).getOrThrow()
        val (preserved, restoredLegacy) = BackupCodec.mergeSettings(current, parsedLegacy)
        assertTrue(restoredLegacy)
        assertEquals(1.30f, preserved.textScale, 0.001f)
    }

    @Test
    fun v24_stripsLocalCustomImagePathsAndSanitizesNullNestedExamples() {
        val custom = VocabEntryEntity(
            id = 42,
            term = "bespoke",
            definitionEn = "Made to order.",
            translationPl = "na zamówienie",
            customImagePath = "/data/user/0/com.engapp.lexiflow/files/custom_art/bespoke.png",
            isCustom = true
        )
        val exported = BackupCodec.buildBackupV4(
            entries = listOf(custom),
            tracks = emptyList(),
            crossRefs = emptyList(),
            writingSubmissions = emptyList(),
            studyLogs = emptyList(),
            settings = AppSettings()
        )
        assertFalse(exported.json.contains("custom_art/bespoke.png"))

        val partialV4 = """
            {
              "version": 4,
              "wordProgress": [
                { "term": "cogent", "knowledgeState": "TO_LEARN" }
              ],
              "customEntries": [
                { "term": "serene", "customImagePath": "/old/device/path.png" }
              ]
            }
        """.trimIndent()
        val parsed = BackupCodec.parseAndValidate(partialV4).getOrThrow()
        assertEquals(1, parsed.wordProgress.size)
        assertEquals(0, parsed.wordProgress.first().customExamples.size)
        assertEquals("", parsed.customEntries.first().customImagePath)
    }

    @Test
    fun parseAndValidate_handlesNullArrayElementsAndNonFiniteEaseFactor() {
        val json = """
            {
              "version": 4,
              "wordProgress": [
                null,
                {
                  "term": "cogent",
                  "knowledgeState": "TO_LEARN",
                  "srsEaseFactor": 2.5,
                  "customExamples": [null, { "sentence": "A cogent point." }]
                }
              ],
              "customEntries": [null, { "term": "luminous", "knowledgeState": "BOGUS" }],
              "customTracks": [null, { "id": "t1", "title": "My Track" }],
              "trackMemberships": [null, { "trackId": "t1", "term": "luminous" }],
              "writingSubmissions": [null, { "userSentence": "It was luminous." }],
              "studyLogs": [null, { "epochDay": 20005, "pointsEarned": 15 }]
            }
        """.trimIndent()
        val parsed = BackupCodec.parseAndValidate(json).getOrThrow()
        assertEquals(1, parsed.wordProgress.size)
        assertEquals(1, parsed.wordProgress.first().customExamples.size)
        assertEquals(1, parsed.customEntries.size)
        assertEquals(KnowledgeState.TO_LEARN, parsed.customEntries.first().knowledgeState)
        assertEquals(1, parsed.customTracks.size)
        assertEquals(1, parsed.trackMemberships.size)
        assertEquals(1, parsed.writingSubmissions.size)
        assertEquals(1, parsed.studyLogs.size)

        val existing = VocabEntryEntity(
            id = 1,
            term = "cogent",
            definitionEn = "Clear.",
            translationPl = "przekonujący",
            srsEaseFactor = 2.6
        )
        val mergedNaN = BackupCodec.mergeProgressOntoEntry(
            existing,
            WordProgressSnapshot(term = "cogent", srsEaseFactor = Double.NaN)
        )
        assertEquals(2.6, mergedNaN.srsEaseFactor, 0.001)
        val mergedInf = BackupCodec.mergeProgressOntoEntry(
            existing,
            WordProgressSnapshot(term = "cogent", srsEaseFactor = Double.POSITIVE_INFINITY)
        )
        assertEquals(2.6, mergedInf.srsEaseFactor, 0.001)
    }

    @Test
    fun parseAndValidate_acceptsLegacyV3AndHandlesExplicitNullListsAndRejectsInvalid() {
        val legacyV3 = """
            {
              "version": 3,
              "entries": null,
              "studyLogs": [{"epochDay": 20001, "reviewsDone": 4, "wordsLearned": 2, "writingDone": 1, "pointsEarned": 40}],
              "appLanguage": "EN",
              "reminderEnabled": true,
              "reminderHour": 18,
              "reminderMinute": 45
            }
        """.trimIndent()
        val parsed = BackupCodec.parseAndValidate(legacyV3).getOrThrow()
        assertFalse(BackupCodec.isV4Payload(parsed))
        assertEquals(0, parsed.entries.size)
        assertEquals(1, parsed.studyLogs.size)
        val preview = BackupCodec.preview(parsed)
        assertEquals(3, preview.version)
        assertTrue(preview.hasSettings)

        assertTrue(BackupCodec.parseAndValidate("").isFailure)
        assertTrue(BackupCodec.parseAndValidate("[]").isFailure)
        assertTrue(BackupCodec.parseAndValidate("""{"foo":"bar"}""").isFailure)
        assertTrue(BackupCodec.parseAndValidate("not json").isFailure)
    }

    @Test
    fun r14_rejectsExcessiveNestingDepthAndCollectionCapsAndSanitizesCefrAndType() {
        val deep = "{\"version\":4,\"x\":" + "[".repeat(40) + "0" + "]".repeat(40) + "}"
        assertTrue("Deeply nested JSON must be rejected before Gson parse", BackupCodec.parseAndValidate(deep).isFailure)

        val tooManyTracks = "{\"version\":4,\"customTracks\":[" +
            (1..(BackupCodec.MAX_TRACKS_CAP + 2)).joinToString(",") { "{\"id\":\"t$it\",\"title\":\"T$it\"}" } +
            "]}"
        assertTrue("Over-cap customTracks must be rejected", BackupCodec.parseAndValidate(tooManyTracks).isFailure)

        val sanitizeJson = """
            {
              "version": 4,
              "customEntries": [
                { "term": "resilient", "entryType": "BOGUS_TYPE", "cefrLevel": "b2" }
              ]
            }
        """.trimIndent()
        val parsed = BackupCodec.parseAndValidate(sanitizeJson).getOrThrow()
        assertEquals("WORD", parsed.customEntries.first().entryType)
        assertEquals("B2", parsed.customEntries.first().cefrLevel)
    }

    @Test
    fun buildExportFilename_formatsTimestampCleanly() {
        val name = BackupCodec.buildExportFilename(LocalDateTime.of(2026, 12, 27, 23, 35))
        assertEquals("lexiflow_backup_2026-12-27_2335.json", name)
    }

    @Test
    fun v27_roundTripsFavoritesNotesAndSavedArticles() {
        val starredUnseen = VocabEntryEntity(
            id = 7,
            term = "sagacious",
            definitionEn = "Showing keen judgement.",
            translationPl = "przenikliwy",
            knowledgeState = KnowledgeState.UNSEEN,
            isFavorite = true,
            userNote = "Hear this on BBC Radio 4",
            isCustom = false
        )
        val savedArt = com.engapp.lexiflow.data.local.SavedArticleEntity(
            id = 3,
            title = "Net Zero Debate",
            source = "The Guardian",
            sourceUrl = "https://example.com/net-zero",
            body = "Paragraph one.\n\nParagraph two.",
            isRead = true
        )
        val exported = BackupCodec.buildBackupV4(
            entries = listOf(starredUnseen),
            tracks = emptyList(),
            crossRefs = emptyList(),
            writingSubmissions = emptyList(),
            studyLogs = emptyList(),
            settings = AppSettings(),
            savedArticles = listOf(savedArt)
        )
        assertEquals(1, exported.trackedWordsCount)
        val parsed = BackupCodec.parseAndValidate(exported.json).getOrThrow()
        assertEquals(1, parsed.wordProgress.size)
        assertTrue(parsed.wordProgress.first().isFavorite)
        assertEquals("Hear this on BBC Radio 4", parsed.wordProgress.first().userNote)
        assertEquals(1, parsed.savedArticles.size)
        assertEquals("Net Zero Debate", parsed.savedArticles.first().title)
        assertTrue(parsed.savedArticles.first().isRead)

        val merged = BackupCodec.mergeProgressOntoEntry(
            VocabEntryEntity(id = 7, term = "sagacious", definitionEn = "d", translationPl = "p"),
            parsed.wordProgress.first()
        )
        assertTrue(merged.isFavorite)
        assertEquals("Hear this on BBC Radio 4", merged.userNote)
    }

    @Test
    fun v28_roundTripsRoleplayHistoryAndNewPreferences() {
        val rp = com.engapp.lexiflow.data.local.RoleplayHistoryEntity(
            id = 5,
            scenarioId = "custom_1",
            scenarioTitle = "London Interview",
            roleTitle = "Tech Lead",
            registerBadge = "Interview",
            isCustomScenario = true,
            turnsCompleted = 3,
            averageScore = 8.5,
            summaryText = "Solid session"
        )
        val exported = BackupCodec.buildBackupV4(
            entries = emptyList(),
            tracks = emptyList(),
            crossRefs = emptyList(),
            writingSubmissions = emptyList(),
            studyLogs = emptyList(),
            settings = AppSettings(
                hapticsEnabled = false,
                soundEffectsEnabled = false,
                syncQuizToSrs = true,
                lastDailyChallengeDay = 20055L,
                uiStyle = "APPLE_GLASS"
            ),
            roleplayHistory = listOf(rp)
        )
        val parsed = BackupCodec.parseAndValidate(exported.json).getOrThrow()
        assertEquals(1, parsed.roleplayHistory.size)
        assertEquals("London Interview", parsed.roleplayHistory.first().scenarioTitle)
        assertEquals(8.5, parsed.roleplayHistory.first().averageScore, 0.001)

        val (merged, restored) = BackupCodec.mergeSettings(AppSettings(), parsed)
        assertTrue(restored)
        assertFalse(merged.hapticsEnabled)
        assertFalse(merged.soundEffectsEnabled)
        assertTrue(merged.syncQuizToSrs)
        assertEquals(20055L, merged.lastDailyChallengeDay)
        assertEquals("APPLE_GLASS", merged.uiStyle)

        // Restoring an older backup must not downgrade Daily Challenge day, quiz count, or high scores
        val newerCurrent = AppSettings(
            totalQuizzesCompleted = 20,
            lastDailyChallengeDay = 20099L,
            quizBestScoresJson = """{"BLITZ_60S":18}"""
        )
        val olderJson = """
            {
              "version": 4,
              "settings": {
                "totalQuizzesCompleted": 5,
                "lastDailyChallengeDay": 20010,
                "quizBestScoresJson": "{\"BLITZ_60S\":9,\"VISUAL_3D\":8}"
              }
            }
        """.trimIndent()
        val olderParsed = BackupCodec.parseAndValidate(olderJson).getOrThrow()
        val (safeMerged, _) = BackupCodec.mergeSettings(newerCurrent, olderParsed)
        assertEquals(20, safeMerged.totalQuizzesCompleted)
        assertEquals(20099L, safeMerged.lastDailyChallengeDay)
        assertEquals(18, safeMerged.bestScoreFor("BLITZ_60S"))
        assertEquals(8, safeMerged.bestScoreFor("VISUAL_3D"))

        // Unknown/future uiStyle in backup must preserve current uiStyle instead of overwriting
        val futureStyleJson = """{"version":4,"settings":{"uiStyle":"VISION_OS_FUTURE"}}"""
        val futureParsed = BackupCodec.parseAndValidate(futureStyleJson).getOrThrow()
        val (keptStyle, _) = BackupCodec.mergeSettings(AppSettings(uiStyle = "APPLE_GLASS"), futureParsed)
        assertEquals("APPLE_GLASS", keptStyle.uiStyle)

        // Explicit NEON backup restores NEON cleanly
        val neonJson = """{"version":4,"settings":{"uiStyle":"NEON"}}"""
        val neonParsed = BackupCodec.parseAndValidate(neonJson).getOrThrow()
        val (restoredNeon, _) = BackupCodec.mergeSettings(AppSettings(uiStyle = "APPLE_GLASS"), neonParsed)
        assertEquals("NEON", restoredNeon.uiStyle)
    }

    @Test
    fun r3_urlHardeningDefaultEaseAndNullQuizScoreMapValue() {
        val suspiciousJson = """
            {
              "version": 4,
              "wordProgress": [
                { "term": "cogent", "knowledgeState": "TO_LEARN" }
              ],
              "customEntries": [
                { "term": "url1", "audioUkUrl": "https://[::1]/a.mp3" },
                { "term": "url2", "audioUkUrl": "https://0177.0.0.1/a.mp3" },
                { "term": "url3", "audioUkUrl": "https://localhost./a.mp3" },
                { "term": "url4", "audioUkUrl": "https://@example.com/a.mp3" }
              ],
              "settings": {
                "quizBestScoresJson": "{\"BLITZ_60S\":null,\"TRAP_DUEL\":80}"
              }
            }
        """.trimIndent()
        val parsed = BackupCodec.parseAndValidate(suspiciousJson).getOrThrow()
        val mergedEntry = BackupCodec.mergeProgressOntoEntry(
            VocabEntryEntity(id = 1, term = "cogent", definitionEn = "d", translationPl = "p", srsEaseFactor = 2.5),
            parsed.wordProgress.single()
        )
        assertEquals(2.5, mergedEntry.srsEaseFactor, 0.001)
        assertTrue(parsed.customEntries.all { it.audioUkUrl.isEmpty() })

        val (mergedSettings, _) = BackupCodec.mergeSettings(AppSettings(), parsed)
        assertEquals(0, mergedSettings.bestScoreFor("BLITZ_60S"))
        assertEquals(80, mergedSettings.bestScoreFor("TRAP_DUEL"))
    }

    @Test
    fun r4_zeroEaseDefaultsMonotonicKnownMergeAndDotlessUrlRejected() {
        val json = """
            {
              "version": 4,
              "wordProgress": [
                { "term": "cogent", "knowledgeState": "TO_LEARN", "srsEaseFactor": 0.0, "srsRepetitions": 1, "srsIntervalDays": 1 }
              ],
              "customEntries": [
                { "term": "meta", "audioUkUrl": "https://metadata/computeMetadata/v1/" }
              ]
            }
        """.trimIndent()
        val parsed = BackupCodec.parseAndValidate(json).getOrThrow()
        assertEquals(2.5, parsed.wordProgress.single().srsEaseFactor, 0.001)
        assertEquals("", parsed.customEntries.single().audioUkUrl)

        val localKnown = VocabEntryEntity(
            id = 1,
            term = "cogent",
            definitionEn = "d",
            translationPl = "p",
            knowledgeState = KnowledgeState.KNOWN,
            srsRepetitions = 6,
            srsIntervalDays = 45,
            srsEaseFactor = 2.7
        )
        val merged = BackupCodec.mergeProgressOntoEntry(localKnown, parsed.wordProgress.single())
        assertEquals(KnowledgeState.KNOWN, merged.knowledgeState)
        assertEquals(6, merged.srsRepetitions)
        assertEquals(45, merged.srsIntervalDays)
        assertEquals(2.7, merged.srsEaseFactor, 0.001)
    }

    @Test
    fun r5_tiedRepsAndIntervalAdoptsHigherLapsesAndNewerReviewAt() {
        val local = VocabEntryEntity(
            id = 1,
            term = "recalcitrant",
            definitionEn = "d",
            translationPl = "p",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsRepetitions = 0,
            srsIntervalDays = 0,
            srsLapses = 1,
            srsEaseFactor = 2.5,
            srsNextReviewAt = 1_000L
        )
        val incoming = com.engapp.lexiflow.data.local.WordProgressSnapshot(
            term = "recalcitrant",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsRepetitions = 0,
            srsIntervalDays = 0,
            srsLapses = 3,
            srsEaseFactor = 1.9,
            srsNextReviewAt = 5_000L
        )
        val merged = BackupCodec.mergeProgressOntoEntry(local, incoming)
        assertEquals(3, merged.srsLapses)
        assertEquals(1.9, merged.srsEaseFactor, 0.001)
        assertEquals(5_000L, merged.srsNextReviewAt)
    }

    @Test
    fun r6_freshIncomingWithNewerReviewAtDoesNotWipeLocalLeech() {
        val localLeech = VocabEntryEntity(
            id = 1,
            term = "recalcitrant",
            definitionEn = "d",
            translationPl = "p",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsRepetitions = 0,
            srsIntervalDays = 0,
            srsLapses = 4,
            srsEaseFactor = 1.7,
            srsNextReviewAt = 1_700_000_000_000L
        )
        val freshIncoming = com.engapp.lexiflow.data.local.WordProgressSnapshot(
            term = "recalcitrant",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsRepetitions = 0,
            srsIntervalDays = 0,
            srsLapses = 0,
            srsEaseFactor = 2.5,
            srsNextReviewAt = 1_700_086_400_000L
        )
        val merged = BackupCodec.mergeProgressOntoEntry(localLeech, freshIncoming)
        assertEquals(4, merged.srsLapses)
        assertEquals(1.7, merged.srsEaseFactor, 0.001)
        assertEquals(1_700_000_000_000L, merged.srsNextReviewAt)

        // Incoming higher lapses with older timestamp must not rewind nextReviewAt
        val olderLapse = localLeech.copy(srsLapses = 1, srsNextReviewAt = 5_000L)
        val mergedNoRewind = BackupCodec.mergeProgressOntoEntry(
            olderLapse,
            freshIncoming.copy(srsLapses = 3, srsEaseFactor = 1.8, srsNextReviewAt = 1_000L)
        )
        assertEquals(3, mergedNoRewind.srsLapses)
        assertEquals(5_000L, mergedNoRewind.srsNextReviewAt)
    }

    @Test
    fun activeLevelBandExportsRestoresAndDefaultsSafelyOnLegacyV4() {
        val settings = AppSettings(
            profile = UserProfile(displayName = "Anna", levelTarget = "B1_TO_B2", activeLevelBand = "B1_B2", onboardingCompleted = true)
        )
        val exported = BackupCodec.buildBackupV4(
            entries = emptyList(),
            tracks = emptyList(),
            crossRefs = emptyList(),
            writingSubmissions = emptyList(),
            studyLogs = emptyList(),
            settings = settings,
            exportedAt = 1_798_500_000_000L
        )
        assertTrue(exported.json.contains("\"activeLevelBand\": \"B1_B2\""))

        val parsed = com.google.gson.Gson().fromJson(exported.json, com.engapp.lexiflow.data.local.BackupPayload::class.java)
        val (restored, applied) = BackupCodec.mergeSettings(AppSettings(), parsed)
        assertTrue(applied)
        assertEquals("B1_B2", restored.profile.activeLevelBand)

        val legacyJson = """{"version":4,"exportedAt":123,"settings":{"profile":{"displayName":"Jan","levelTarget":"C1_TO_C2","onboardingCompleted":true}}}"""
        val legacyPayload = com.google.gson.Gson().fromJson(legacyJson, com.engapp.lexiflow.data.local.BackupPayload::class.java)
        val (legacyRestored, legacyApplied) = BackupCodec.mergeSettings(AppSettings(), legacyPayload)
        assertTrue(legacyApplied)
        assertEquals("C1_C2", legacyRestored.profile.activeLevelBand)
    }

    @Test
    fun voiceSettingsRoundTripAndPreserveCurrentOnLegacyBackup() {
        val custom = AppSettings(
            accent = "US",
            ukVoiceName = "en-gb-x-gba-local",
            usVoiceName = "en-us-x-tpd-local",
            plVoiceName = "pl-pl-x-oda-local",
            randomizeUkVoice = true
        )
        val exported = BackupCodec.buildBackupV4(
            entries = emptyList(),
            tracks = emptyList(),
            crossRefs = emptyList(),
            writingSubmissions = emptyList(),
            studyLogs = emptyList(),
            settings = custom,
            exportedAt = 1_798_500_000_000L
        )
        val parsed = BackupCodec.parseAndValidate(exported.json).getOrThrow()
        val (restored, applied) = BackupCodec.mergeSettings(AppSettings(), parsed)
        assertTrue(applied)
        assertEquals("en-gb-x-gba-local", restored.ukVoiceName)
        assertEquals("en-us-x-tpd-local", restored.usVoiceName)
        assertEquals("pl-pl-x-oda-local", restored.plVoiceName)
        assertTrue(restored.randomizeUkVoice)

        val legacyJson = """{"version":4,"exportedAt":123,"settings":{"accent":"UK","ukVoiceName":"en-gb-x-gbb-local"}}"""
        val legacyParsed = BackupCodec.parseAndValidate(legacyJson).getOrThrow()
        val (mergedLegacy, _) = BackupCodec.mergeSettings(custom, legacyParsed)
        assertEquals("en-gb-x-gbb-local", mergedLegacy.ukVoiceName)
        assertEquals("en-us-x-tpd-local", mergedLegacy.usVoiceName)
        assertEquals("pl-pl-x-oda-local", mergedLegacy.plVoiceName)
        assertTrue(mergedLegacy.randomizeUkVoice)
    }

    @Test
    fun mergeSettings_preservesLocalTrialAndProEntitlementFromForgedBackup() {
        val current = AppSettings(
            trialStartedAtMs = 1_790_000_000_000L,
            trialLastSeenAtMs = 1_790_500_000_000L,
            proUnlocked = false
        )
        val forgedJson = """
            {
              "version": 4,
              "exportedAt": 123,
              "settings": {
                "appLanguage": "EN",
                "proUnlocked": true,
                "trialStartedAtMs": 9999999999999,
                "trialLastSeenAtMs": 0
              }
            }
        """.trimIndent()
        val forgedPayload = BackupCodec.parseAndValidate(forgedJson).getOrThrow()
        val (merged, applied) = BackupCodec.mergeSettings(current, forgedPayload)
        assertTrue(applied)
        assertEquals("EN", merged.appLanguage)
        assertFalse("Backup import must not forge proUnlocked", merged.proUnlocked)
        assertEquals(1_790_000_000_000L, merged.trialStartedAtMs)
        assertEquals(1_790_500_000_000L, merged.trialLastSeenAtMs)
    }
}

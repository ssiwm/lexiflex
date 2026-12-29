package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.TrackEntity
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.data.remote.AiResponseParser
import com.engapp.lexiflow.domain.PolishTrapsQuizEngine
import com.engapp.lexiflow.domain.PracticeMode
import com.engapp.lexiflow.domain.QuizArenaEngine
import com.engapp.lexiflow.domain.QuizMode
import com.engapp.lexiflow.domain.QuizScope
import com.engapp.lexiflow.domain.ReviewDeckType
import com.engapp.lexiflow.domain.ReviewPlanner
import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.RoleplayEngine
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.domain.SrsState
import com.engapp.lexiflow.domain.TrapQuestionStyle
import com.engapp.lexiflow.domain.TrapQuizCategory
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.i18n.TrackLocalization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {

    @Test
    fun appLangFromCodeAndSettingsResolutionWork() {
        assertEquals(AppLang.PL, AppLang.fromCode("PL"))
        assertEquals(AppLang.PL, AppLang.fromCode("pl"))
        assertEquals(AppLang.PL, AppLang.fromCode(null))
        assertEquals(AppLang.PL, AppLang.fromCode("DE"))
        assertEquals(AppLang.EN, AppLang.fromCode("EN"))
        assertEquals(AppLang.EN, AppLang.fromCode("en"))

        assertEquals("Tak", AppLang.PL.pick("Tak", "Yes"))
        assertEquals("Yes", AppLang.EN.pick("Tak", "Yes"))

        assertEquals(AppLang.PL, AppSettings().resolvedLang())
        assertEquals(AppLang.EN, AppSettings(appLanguage = "EN").resolvedLang())
    }

    @Test
    fun profileAndDomainLabelsLocalizeCleanlyInBothLanguages() {
        val goal = ProfileCatalog.goalByKey("CAREER_EXEC")
        assertEquals("Praca i biznes", goal.title(AppLang.PL))
        assertEquals("Work & Executive", goal.title(AppLang.EN))

        val level = ProfileCatalog.levelByKey("C2_MASTERY")
        assertEquals("Mistrzostwo C2", level.title(AppLang.PL))
        assertEquals("C2 Mastery", level.title(AppLang.EN))

        assertEquals("Powtórz", ReviewQuality.AGAIN.label(AppLang.PL))
        assertEquals("Again", ReviewQuality.AGAIN.label(AppLang.EN))
        assertEquals("Fiszki 3D", PracticeMode.FLASHCARD.label(AppLang.PL))
        assertEquals("Visual Recall", PracticeMode.FLASHCARD.label(AppLang.EN))
        assertEquals("Wszystkie", QuizScope.ALL.label(AppLang.PL))
        assertEquals("All", QuizScope.ALL.label(AppLang.EN))
        assertEquals("Trudne słowa", ReviewDeckType.LEECHES.title(AppLang.PL))
        assertEquals("Tough words", ReviewDeckType.LEECHES.title(AppLang.EN))

        val mature = SrsState(easeFactor = 2.5, intervalDays = 14, repetitions = 3)
        assertTrue(SrsScheduler.previewIntervalLabel(mature, ReviewQuality.GOOD, AppLang.PL).endsWith("mies."))
        assertTrue(SrsScheduler.previewIntervalLabel(mature, ReviewQuality.GOOD, AppLang.EN).endsWith("mo"))
        assertEquals("Teraz", SrsScheduler.formatDueLabel(0L, 1000L, AppLang.PL))
        assertEquals("Due now", SrsScheduler.formatDueLabel(0L, 1000L, AppLang.EN))
    }

    @Test
    fun reviewPlannerAndQuizArenaEmitLocalizedText() {
        val entries = (1L..6L).map { i ->
            VocabEntryEntity(
                id = i,
                term = "term$i",
                definitionEn = "def $i",
                translationPl = "tlum$i",
                entryType = EntryType.WORD,
                knowledgeState = KnowledgeState.TO_LEARN,
                synonymsJson = encodeStrings(listOf("syn$i", "alt$i")),
                collocationsJson = encodeStrings(listOf("good term$i")),
                examplesJson = encodeExamples(listOf(ExampleSentence("News", "Use term$i well.")))
            )
        }

        val ovPl = ReviewPlanner.buildOverview(entries, emptyList(), 10_000L, 100L, AppLang.PL)
        val ovEn = ReviewPlanner.buildOverview(entries, emptyList(), 10_000L, 100L, AppLang.EN)
        assertEquals("Teraz", ovPl.forecast7Days.first().label)
        assertEquals("Now", ovEn.forecast7Days.first().label)
        assertEquals("Dziś", ovPl.activity7Days.last().label)
        assertEquals("Today", ovEn.activity7Days.last().label)

        val sPl = ReviewPlanner.applyAnswer(ReviewPlanner.createSession(entries), ReviewQuality.AGAIN, 10_000L, AppLang.PL)
        val sEn = ReviewPlanner.applyAnswer(ReviewPlanner.createSession(entries), ReviewQuality.AGAIN, 10_000L, AppLang.EN)
        assertTrue(sPl.lastFeedbackBanner!!.contains("wróci za"))
        assertTrue(sEn.lastFeedbackBanner!!.contains("returns in"))

        val qPl = QuizArenaEngine.buildMcqQuestions(QuizMode.VISUAL_3D, entries, entries, 2, 1, AppLang.PL)
        val qEn = QuizArenaEngine.buildMcqQuestions(QuizMode.VISUAL_3D, entries, entries, 2, 1, AppLang.EN)
        assertEquals("Które hasło opisuje ta metafora?", qPl.first().promptTitle)
        assertEquals("Which item fits this visual metaphor?", qEn.first().promptTitle)
        val artEntries = entries.mapIndexed { i, e -> e.copy(artAssetKey = "art_test_$i") }
        val artPl = QuizArenaEngine.buildMcqQuestions(QuizMode.VISUAL_3D, artEntries, artEntries, 2, 1, AppLang.PL)
        val artEn = QuizArenaEngine.buildMcqQuestions(QuizMode.VISUAL_3D, artEntries, artEntries, 2, 1, AppLang.EN)
        assertEquals("Co przedstawia ta ilustracja?", artPl.first().promptTitle)
        assertEquals("What does this illustration show?", artEn.first().promptTitle)
    }

    @Test
    fun polishTrapsAndRoleplayLocalizeCleanlyInBothLanguages() {
        assertEquals("Wszystkie pułapki", TrapQuizCategory.ALL.label(AppLang.PL))
        assertEquals("All Traps", TrapQuizCategory.ALL.label(AppLang.EN))
        assertEquals("Fałszywi przyjaciele", TrapQuizCategory.FALSE_FRIENDS.label(AppLang.PL))
        assertEquals("False Friends", TrapQuizCategory.FALSE_FRIENDS.label(AppLang.EN))
        assertEquals("WYKRYJ PUŁAPKĘ", TrapQuestionStyle.TRAP_TO_TERM.badge(AppLang.PL))
        assertEquals("SPOT THE TRAP", TrapQuestionStyle.TRAP_TO_TERM.badge(AppLang.EN))

        val sampleTerms = listOf("ameliorate", "commensurate", "pragmatic", "ubiquitous")
        val trapEntries = sampleTerms.mapIndexed { idx, term ->
            VocabEntryEntity(
                id = idx + 1L,
                term = term,
                definitionEn = "def ${idx + 1}",
                translationPl = "tlum${idx + 1}",
                entryType = EntryType.WORD,
                polishTrap = "Nie myl $term z polskim słowem.",
                examplesJson = encodeExamples(listOf(ExampleSentence("FT", "This $term approach is crucial.")))
            )
        }
        val trapsPl = PolishTrapsQuizEngine.generateSession(trapEntries, TrapQuizCategory.ALL, 4, 1, AppLang.PL)
        val trapsEn = PolishTrapsQuizEngine.generateSession(trapEntries, TrapQuizCategory.ALL, 4, 1, AppLang.EN)
        assertEquals(4, trapsPl.size)
        assertEquals(4, trapsEn.size)
        assertTrue(trapsPl.first().promptTitle.contains("pułapk"))
        assertTrue(trapsEn.first().promptTitle.contains("trap"))

        val scenario = RoleplayEngine.scenarios.first()
        assertTrue(scenario.setting(AppLang.PL) != scenario.setting(AppLang.EN))
        assertTrue(scenario.setting(AppLang.EN).isNotBlank())

        val rpPl = RoleplayEngine.offlinePartnerTurn(
            scenario, trapEntries, emptySet(), "We need a pragmatic approach here.", 4, 4, AppLang.PL
        )
        val rpEn = RoleplayEngine.offlinePartnerTurn(
            scenario, trapEntries, emptySet(), "We need a pragmatic approach here.", 4, 4, AppLang.EN
        )
        assertTrue(rpPl.microFeedbackPl.contains("Tryb offline"))
        assertTrue(rpEn.microFeedbackPl.contains("Offline coach mode"))
        assertTrue(rpPl.sessionSummaryPl.contains("1 / 4"))
        assertTrue(rpEn.sessionSummaryPl.contains("1 / 4"))
        assertTrue(rpPl.sessionSummaryPl.contains("Ukończono"))
        assertTrue(rpEn.sessionSummaryPl.contains("Completed"))
    }

    @Test
    fun localHeuristicEvaluation_localizesFeedbackInPolishAndEnglish() {
        val pl = AiResponseParser.localHeuristicEvaluation("cogent", "short draft", AppLang.PL)
        val en = AiResponseParser.localHeuristicEvaluation("cogent", "short draft", AppLang.EN)
        assertTrue(pl.feedbackPl.contains("Sprawdzenie offline"))
        assertTrue(pl.feedbackPl.contains("wielką literą"))
        assertTrue(pl.feedbackPl.contains("Ustawieniach"))
        assertTrue(en.feedbackPl.contains("Offline check"))
        assertTrue(en.feedbackPl.contains("capital letter"))
        assertTrue(en.feedbackPl.contains("Settings"))
        assertTrue(!en.feedbackPl.contains("Sprawdzenie") && !en.feedbackPl.contains("Ustawieniach"))
    }

    @Test
    fun parseWritingEvaluationAndRoleplayFallback_localizeInBothLanguages() {
        val wPl = AiResponseParser.parseWritingEvaluation("bad json", "Test.", "AI", AppLang.PL)
        val wEn = AiResponseParser.parseWritingEvaluation("bad json", "Test.", "AI", AppLang.EN)
        assertTrue(wPl.feedbackPl.contains("Nie udało się sparsować"))
        assertTrue(wEn.feedbackPl.contains("Could not parse"))

        val rPl = AiResponseParser.parseRoleplayTurn("bad json", "Sure.", emptyList(), "AI", AppLang.PL)
        val rEn = AiResponseParser.parseRoleplayTurn("bad json", "Sure.", emptyList(), "AI", AppLang.EN)
        assertTrue(rPl.microFeedbackPl.contains("Nie udało się sparsować"))
        assertTrue(rEn.microFeedbackPl.contains("Could not parse"))
    }

    @Test
    fun trackLocalization_translatesAllTenBuiltInTracksAndPreservesCustomTracks() {
        val builtInIds = listOf(
            "cpe_core", "executive_business", "academic_rhetoric", "british_culture_media",
            "psychology_society", "native_idioms", "phrasal_mastery", "law_diplomacy",
            "literature_style", "everyday_uk_native"
        )
        for (id in builtInIds) {
            val t = TrackEntity(id = id, title = id, description = "Original EN description", isBuiltIn = true)
            val pl = TrackLocalization.localizedDescription(t, AppLang.PL)
            val en = TrackLocalization.localizedDescription(t, AppLang.EN)
            assertTrue("Missing PL description for $id", pl != "Original EN description" && pl.isNotBlank())
            assertEquals("Original EN description", en)
        }
        val custom = TrackEntity(id = "custom_xyz", title = "Mine", description = "My own desc", isBuiltIn = false)
        assertEquals("My own desc", TrackLocalization.localizedDescription(custom, AppLang.PL))
        assertEquals("My own desc", TrackLocalization.localizedDescription(custom, AppLang.EN))
    }
}

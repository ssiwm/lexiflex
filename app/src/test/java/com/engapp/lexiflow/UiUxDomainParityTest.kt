package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.PracticeMode
import com.engapp.lexiflow.domain.QuizArenaEngine
import com.engapp.lexiflow.domain.QuizMode
import com.engapp.lexiflow.domain.TrapQuizCategory
import com.engapp.lexiflow.ui.i18n.AppLang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiUxDomainParityTest {

    @Test
    fun practiceModeListeningLabel_respectsAccent() {
        assertEquals("Dyktando UK", PracticeMode.LISTENING.label(AppLang.PL, "UK"))
        assertEquals("Dyktando US", PracticeMode.LISTENING.label(AppLang.PL, "US"))
        assertEquals("UK Spelling", PracticeMode.LISTENING.label(AppLang.EN, "UK"))
        assertEquals("US Spelling", PracticeMode.LISTENING.label(AppLang.EN, "US"))
    }

    @Test
    fun trapQuizCategoryIdioms_neutralizesUkLabelWhenUsActive() {
        assertEquals("Idiomy i phrasale UK", TrapQuizCategory.IDIOMS_UK.label(AppLang.PL, "UK"))
        assertEquals("Idiomy i phrasale", TrapQuizCategory.IDIOMS_UK.label(AppLang.PL, "US"))
        assertEquals("UK Idioms & Phrasals", TrapQuizCategory.IDIOMS_UK.label(AppLang.EN, "UK"))
        assertEquals("Idioms & Phrasals", TrapQuizCategory.IDIOMS_UK.label(AppLang.EN, "US"))
    }

    @Test
    fun quizArenaBlitz_usesUsPhoneticWhenAccentIsUs() {
        val entries = listOf(
            VocabEntryEntity(id = 1, term = "schedule", definitionEn = "A plan.", translationPl = "harmonogram", phoneticUk = "/ˈʃedjuːl/", phoneticUs = "/ˈskedʒuːl/", cefrLevel = "B1"),
            VocabEntryEntity(id = 2, term = "resilient", definitionEn = "Strong.", translationPl = "odporny", phoneticUk = "/rɪˈzɪl.jənt/", phoneticUs = "/rɪˈzɪl.jənt/", cefrLevel = "B2"),
            VocabEntryEntity(id = 3, term = "coherent", definitionEn = "Clear.", translationPl = "spójny", phoneticUk = "/kəʊˈhɪə.rənt/", phoneticUs = "/koʊˈhɪr.ənt/", cefrLevel = "C1"),
            VocabEntryEntity(id = 4, term = "pragmatic", definitionEn = "Practical.", translationPl = "pragmatyczny", phoneticUk = "/præɡˈmæt.ɪk/", phoneticUs = "/præɡˈmæt.ɪk/", cefrLevel = "C1")
        )
        val qsUs = QuizArenaEngine.buildMcqQuestions(
            mode = QuizMode.BLITZ_60S,
            pool = entries,
            allEntries = entries,
            count = 4,
            seed = 7,
            lang = AppLang.PL,
            accent = "US"
        )
        assertTrue(qsUs.isNotEmpty())
        val schedQ = qsUs.firstOrNull { it.entry.term == "schedule" }
        if (schedQ != null) {
            val combined = schedQ.promptSubtitle + " " + schedQ.explanationPl
            assertTrue("Expected US phonetic in US mode, got: $combined", combined.contains("/ˈskedʒuːl/"))
            assertFalse("Did not expect UK phonetic in US mode, got: $combined", combined.contains("/ˈʃedjuːl/"))
        }
    }
}

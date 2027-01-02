package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.BackupCodec
import com.engapp.lexiflow.domain.CsvVocabCodec
import com.engapp.lexiflow.domain.PracticeMode
import com.engapp.lexiflow.domain.QuizArenaEngine
import com.engapp.lexiflow.domain.QuizMode
import com.engapp.lexiflow.domain.TrapQuizCategory
import com.engapp.lexiflow.ui.i18n.AppLang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        assertNotNull("Expected schedule question in Blitz pool", schedQ)
        val combined = schedQ!!.promptSubtitle + " " + schedQ.explanationPl
        assertTrue("Expected US phonetic in US mode, got: $combined", combined.contains("/ˈskedʒuːl/"))
        assertFalse("Did not expect UK phonetic in US mode, got: $combined", combined.contains("/ˈʃedjuːl/"))
    }

    @Test
    fun quizArenaAllModes_neverLeakUkPhoneticInUsMode() {
        val entries = listOf(
            VocabEntryEntity(
                id = 1,
                term = "schedule",
                definitionEn = "A plan for carrying out a process.",
                translationPl = "harmonogram",
                phoneticUk = "/ˈʃedjuːl/",
                phoneticUs = "/ˈskedʒuːl/",
                cefrLevel = "B2",
                collocationsJson = """["tight schedule","ahead of schedule"]""",
                examplesJson = """[{"contextLabel":"Business","sentence":"We must keep a tight schedule this quarter."}]""",
                synonymsJson = """["timetable","agenda"]""",
                nuanceNote = "More formal than 'plan' when structuring deliverables."
            ),
            VocabEntryEntity(id = 2, term = "resilient", definitionEn = "Able to recover quickly.", translationPl = "odporny", phoneticUk = "/rɪˈzɪl.jənt/", phoneticUs = "/rɪˈzɪl.jənt/", cefrLevel = "B2", synonymsJson = """["tough"]"""),
            VocabEntryEntity(id = 3, term = "coherent", definitionEn = "Logical and consistent.", translationPl = "spójny", phoneticUk = "/kəʊˈhɪə.rənt/", phoneticUs = "/koʊˈhɪr.ənt/", cefrLevel = "C1", synonymsJson = """["lucid"]"""),
            VocabEntryEntity(id = 4, term = "pragmatic", definitionEn = "Dealing with things sensibly.", translationPl = "pragmatyczny", phoneticUk = "/præɡˈmæt.ɪk/", phoneticUs = "/præɡˈmæt.ɪk/", cefrLevel = "C1", synonymsJson = """["practical"]""")
        )
        val modes = listOf(QuizMode.BLITZ_60S, QuizMode.CPE_USE_OF_ENGLISH, QuizMode.UPGRADE_B2_C2, QuizMode.SYNONYMS_REGISTER)
        for (mode in modes) {
            val qs = QuizArenaEngine.buildMcqQuestions(mode = mode, pool = listOf(entries.first()), allEntries = entries, count = 4, seed = 1, lang = AppLang.PL, accent = "US")
            assertTrue("Expected questions for $mode", qs.isNotEmpty())
            for (q in qs) {
                val combined = q.promptSubtitle + " " + q.explanationPl
                assertFalse("Leaked UK phonetic in $mode: $combined", combined.contains("/ˈʃedjuːl/"))
            }
        }
        val daily = QuizArenaEngine.buildDailyChallengeQuestions(pool = entries, allEntries = entries, daySeed = 42, lang = AppLang.PL, accent = "US")
        assertTrue("Expected daily challenge questions", daily.isNotEmpty())
        for (q in daily) {
            val combined = q.promptSubtitle + " " + q.explanationPl
            assertFalse("Leaked UK phonetic in DAILY_CHALLENGE: $combined", combined.contains("/ˈʃedjuːl/"))
        }
    }

    @Test
    fun csvVocabCodec_exportsUsPhoneticAndRoundTripsHeader() {
        val e = VocabEntryEntity(
            id = 1,
            term = "schedule",
            definitionEn = "A plan.",
            translationPl = "harmonogram",
            phoneticUk = "/ˈʃedjuːl/",
            phoneticUs = "/ˈskedʒuːl/",
            cefrLevel = "B2"
        )
        val csvUs = CsvVocabCodec.exportToCsv(listOf(e), includeBom = false, accent = "US")
        assertTrue(csvUs.startsWith("Term,Translation_PL,Phonetic_US"))
        assertTrue(csvUs.contains("/ˈskedʒuːl/"))
        assertFalse(csvUs.contains("/ˈʃedjuːl/"))
        val parsed = CsvVocabCodec.parseCsvOrTsv(csvUs)
        assertEquals(1, parsed.size)
        assertEquals("schedule", parsed.first().term)
        assertEquals("", parsed.first().phoneticUk)
        assertEquals("/ˈskedʒuːl/", parsed.first().phoneticUs)
    }

    @Test
    fun backupCodec_rejectsOversizedTrackMembershipsArray() {
        val oversized = (0..(BackupCodec.MAX_ENTRIES_CAP * 4 + 1)).joinToString(",") { "{}" }
        val json = """{"version":2,"trackMemberships":[$oversized]}"""
        val res = BackupCodec.parseAndValidate(json)
        assertTrue("Expected oversized trackMemberships to fail validation", res.isFailure)
    }
}

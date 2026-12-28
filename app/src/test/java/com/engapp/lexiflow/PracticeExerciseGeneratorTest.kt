package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.domain.PracticeExerciseGenerator
import com.engapp.lexiflow.domain.PracticeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeExerciseGeneratorTest {

    private val samplePool = listOf(
        VocabEntryEntity(
            id = 1,
            term = "ameliorate",
            entryType = EntryType.WORD,
            definitionEn = "To make a bad situation better.",
            translationPl = "łagodzić, poprawiać",
            collocationsJson = encodeStrings(listOf("ameliorate poverty", "ameliorate conditions", "seek to ameliorate", "ameliorate the impact")),
            examplesJson = encodeExamples(listOf(ExampleSentence("News", "New housing grants ameliorated the crisis across several districts.")))
        ),
        VocabEntryEntity(
            id = 2,
            term = "obfuscate",
            entryType = EntryType.WORD,
            definitionEn = "To make something unclear.",
            translationPl = "zaciemniać",
            collocationsJson = encodeStrings(listOf("obfuscate the truth", "deliberately obfuscate", "obfuscate the issue", "jargon used to obfuscate")),
            examplesJson = encodeExamples(listOf(ExampleSentence("Boardroom", "The memo sought to obfuscate the real deficit.")))
        ),
        VocabEntryEntity(
            id = 3,
            term = "corroborate",
            entryType = EntryType.WORD,
            definitionEn = "To confirm with evidence.",
            translationPl = "potwierdzać",
            collocationsJson = encodeStrings(listOf("corroborate a claim", "corroborate testimony", "independently corroborate", "corroborate findings")),
            examplesJson = encodeExamples(listOf(ExampleSentence("Legal", "Two witnesses corroborated the timeline.")))
        ),
        VocabEntryEntity(
            id = 4,
            term = "circumvent",
            entryType = EntryType.WORD,
            definitionEn = "To find a way around an obstacle.",
            translationPl = "omijać",
            collocationsJson = encodeStrings(listOf("circumvent regulations", "circumvent the ban", "circumvent rules", "circumvent scrutiny")),
            examplesJson = encodeExamples(listOf(ExampleSentence("FT", "Firms tried to circumvent the new tariff.")))
        )
    )

    @Test
    fun buildClozeQuestionMasksInflectedFormWithUniqueOptions() {
        val q = PracticeExerciseGenerator.buildClozeQuestion(samplePool[0], samplePool, seed = 2)
        assertNotNull(q)
        q!!
        assertTrue(q.maskedSentence.contains("________"))
        assertFalse(q.maskedSentence.contains("ameliorated", ignoreCase = true))
        assertEquals("ameliorated", q.surfaceForm)
        assertEquals("ameliorate", q.correctAnswer)
        assertEquals(4, q.options.size)
        assertEquals(4, q.options.distinct().size)
        assertTrue(q.options.contains("ameliorate"))
    }

    @Test
    fun buildCollocationQuestionSelectsAuthenticTargetAndUniqueDistractors() {
        val q = PracticeExerciseGenerator.buildCollocationQuestion(samplePool[1], samplePool, seed = 1)
        assertNotNull(q)
        q!!
        assertEquals(4, q.options.size)
        assertEquals(4, q.options.distinct().size)
        assertTrue(q.options.contains(q.correctCollocation))
        // Swapped-partner distractors should include the target term so it is not a visual giveaway
        val distractors = q.options.filter { it != q.correctCollocation }
        assertTrue(distractors.any { it.contains("obfuscate", ignoreCase = true) })
    }

    @Test
    fun checkSpellingAnswerNormalizesCaseSpacesAndApostrophes() {
        assertTrue(PracticeExerciseGenerator.checkSpellingAnswer("  Ameliorate! ", "ameliorate"))
        assertTrue(PracticeExerciseGenerator.checkSpellingAnswer("play devil’s advocate", "play devil's advocate"))
        assertFalse(PracticeExerciseGenerator.checkSpellingAnswer("amelorate", "ameliorate"))
    }

    @Test
    fun pickStageRotatesInAdaptiveMode() {
        assertEquals(PracticeMode.FLASHCARD, PracticeExerciseGenerator.pickStageForCard(PracticeMode.ADAPTIVE, 0, samplePool[0], 4))
        assertEquals(PracticeMode.CLOZE, PracticeExerciseGenerator.pickStageForCard(PracticeMode.ADAPTIVE, 1, samplePool[0], 4))
        assertEquals(PracticeMode.COLLOCATION, PracticeExerciseGenerator.pickStageForCard(PracticeMode.ADAPTIVE, 2, samplePool[0], 4))
        assertEquals(PracticeMode.LISTENING, PracticeExerciseGenerator.pickStageForCard(PracticeMode.ADAPTIVE, 3, samplePool[0], 4))
    }

    @Test
    fun pickStagePreservesExplicitSpeakingMode() {
        assertEquals(PracticeMode.SPEAKING, PracticeExerciseGenerator.pickStageForCard(PracticeMode.SPEAKING, 0, samplePool[0], 4))
        assertEquals(PracticeMode.SPEAKING, PracticeExerciseGenerator.pickStageForCard(PracticeMode.SPEAKING, 3, samplePool[0], 1))
    }

    @Test
    fun pickStagePreservesExplicitActiveRecallMode() {
        assertEquals(PracticeMode.ACTIVE_RECALL, PracticeExerciseGenerator.pickStageForCard(PracticeMode.ACTIVE_RECALL, 0, samplePool[0], 4))
        assertEquals(PracticeMode.ACTIVE_RECALL, PracticeExerciseGenerator.pickStageForCard(PracticeMode.ACTIVE_RECALL, 2, samplePool[0], 1))
    }

    @Test
    fun buildActiveRecallPromptMasksInflectedFormAndBuildsLetterHint() {
        val prompt = PracticeExerciseGenerator.buildActiveRecallPrompt(samplePool[0], seed = 0)
        assertEquals("łagodzić, poprawiać", prompt.polishCue)
        assertNotNull(prompt.maskedSentence)
        assertTrue(prompt.maskedSentence!!.contains("________"))
        assertFalse(prompt.maskedSentence!!.contains("ameliorated", ignoreCase = true))
        assertEquals("ameliorated", prompt.surfaceForm)
        assertTrue(prompt.letterMaskHint.startsWith("a _ _"))
        assertTrue(prompt.letterMaskHint.endsWith("(10)"))

        assertTrue(PracticeExerciseGenerator.checkActiveRecallAnswer("ameliorate", prompt.expectedTerm, prompt.surfaceForm))
        assertTrue(PracticeExerciseGenerator.checkActiveRecallAnswer("Ameliorated!", prompt.expectedTerm, prompt.surfaceForm))
        assertFalse(PracticeExerciseGenerator.checkActiveRecallAnswer("amelorate", prompt.expectedTerm, prompt.surfaceForm))
    }

    @Test
    fun nextHintPrefixRevealsOneAdditionalCharacter() {
        assertEquals("a", PracticeExerciseGenerator.nextHintPrefix("", "ameliorate"))
        assertEquals("ame", PracticeExerciseGenerator.nextHintPrefix("am", "ameliorate"))
        assertEquals("am", PracticeExerciseGenerator.nextHintPrefix("ax", "ameliorate"))
        // Skips spaces cleanly for multi-word entries
        assertEquals("a b", PracticeExerciseGenerator.nextHintPrefix("a", "a black swan"))
    }

    @Test
    fun buildClozeHandlesIntMinValueSeedWithoutCrashing() {
        val q = PracticeExerciseGenerator.buildClozeQuestion(samplePool[0], samplePool, seed = Int.MIN_VALUE)
        assertNotNull(q)
        assertEquals(4, q!!.options.size)
    }
}

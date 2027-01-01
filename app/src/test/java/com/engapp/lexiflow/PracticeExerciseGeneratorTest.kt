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
import org.junit.Assert.assertNull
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

    @Test
    fun r7_nonSeparableIdiomsMaskAsSingleBlankAndActiveRecallStripsArticlesAndPlaceholders() {
        val idioms = listOf(
            VocabEntryEntity(
                id = 51,
                term = "turn a blind eye",
                entryType = EntryType.IDIOM,
                definitionEn = "Pretend not to notice.",
                translationPl = "przymykać oko",
                examplesJson = encodeExamples(listOf(ExampleSentence("BBC", "Managers often turn a blind eye to minor breaches.")))
            ),
            VocabEntryEntity(
                id = 52,
                term = "put one's foot down",
                entryType = EntryType.IDIOM,
                definitionEn = "Be firm.",
                translationPl = "postawić na swoim",
                examplesJson = encodeExamples(listOf(ExampleSentence("BBC", "She had to put her foot down about deadlines.")))
            ),
            VocabEntryEntity(
                id = 53,
                term = "by the skin of one's teeth",
                entryType = EntryType.IDIOM,
                definitionEn = "Barely.",
                translationPl = "o włos",
                examplesJson = encodeExamples(listOf(ExampleSentence("BBC", "They passed by the skin of their teeth.")))
            ),
            VocabEntryEntity(
                id = 54,
                term = "burn one's bridges",
                entryType = EntryType.IDIOM,
                definitionEn = "Destroy options.",
                translationPl = "spalić za sobą mosty",
                examplesJson = encodeExamples(listOf(ExampleSentence("BBC", "Never burn your bridges unnecessarily.")))
            )
        )
        idioms.forEach { entry ->
            val prompt = PracticeExerciseGenerator.buildActiveRecallPrompt(entry, seed = 0)
            assertNotNull("Expected masked sentence for ${entry.term}", prompt.maskedSentence)
            val blanks = Regex("________").findAll(prompt.maskedSentence!!).count()
            assertEquals("Expected single blank for ${entry.term}: ${prompt.maskedSentence}", 1, blanks)
        }
        assertEquals("turn a blind eye", PracticeExerciseGenerator.buildActiveRecallPrompt(idioms[0], seed = 0).surfaceForm)

        assertTrue(PracticeExerciseGenerator.checkActiveRecallAnswer("glass ceiling", "a glass ceiling", "glass ceiling"))
        assertTrue(PracticeExerciseGenerator.checkActiveRecallAnswer("black swans", "a black swan", "black swans"))
        assertTrue(PracticeExerciseGenerator.checkActiveRecallAnswer("storm in a teacup", "a storm in a teacup", "storm in a teacup"))
        assertFalse(PracticeExerciseGenerator.checkActiveRecallAnswer("force", "force through", "force"))
    }

    @Test
    fun r9_collocationSwapsThreeWordPhrasalsAndRejectsIdiomsWithoutPartnerSwaps() {
        val threeWordPhrasals = listOf(
            VocabEntryEntity(
                id = 301, term = "come up with", entryType = EntryType.PHRASAL_VERB,
                definitionEn = "Invent.", translationPl = "wymyślić",
                collocationsJson = encodeStrings(listOf("come up with an idea"))
            ),
            VocabEntryEntity(
                id = 302, term = "run out of", entryType = EntryType.PHRASAL_VERB,
                definitionEn = "Deplete.", translationPl = "wyczerpać",
                collocationsJson = encodeStrings(listOf("run out of patience"))
            ),
            VocabEntryEntity(
                id = 303, term = "get on with", entryType = EntryType.PHRASAL_VERB,
                definitionEn = "Have good rapport.", translationPl = "dogadywać się z",
                collocationsJson = encodeStrings(listOf("get on with colleagues"))
            ),
            VocabEntryEntity(
                id = 304, term = "look forward to", entryType = EntryType.PHRASAL_VERB,
                definitionEn = "Anticipate.", translationPl = "nie móc się doczekać",
                collocationsJson = encodeStrings(listOf("look forward to the weekend"))
            )
        )
        val q = PracticeExerciseGenerator.buildCollocationQuestion(threeWordPhrasals[0], threeWordPhrasals, seed = 1)
        assertNotNull("3-word phrasals should swap cleanly", q)
        assertTrue(
            "Every option must contain 'come up with' (no unswapped leak): ${q!!.options}",
            q.options.all { it.contains("come up with", ignoreCase = true) }
        )

        val idioms = listOf(
            VocabEntryEntity(id = 401, term = "bite the bullet", entryType = EntryType.IDIOM, definitionEn = "Endure.", translationPl = "zacisnąć zęby", collocationsJson = encodeStrings(listOf("finally bite the bullet"))),
            VocabEntryEntity(id = 402, term = "break the ice", entryType = EntryType.IDIOM, definitionEn = "Ease tension.", translationPl = "przełamać lody", collocationsJson = encodeStrings(listOf("quickly break the ice"))),
            VocabEntryEntity(id = 403, term = "ring a bell", entryType = EntryType.IDIOM, definitionEn = "Sound familiar.", translationPl = "świtać", collocationsJson = encodeStrings(listOf("hardly rings a bell"))),
            VocabEntryEntity(id = 404, term = "miss the boat", entryType = EntryType.IDIOM, definitionEn = "Lose chance.", translationPl = "przegapić okazję", collocationsJson = encodeStrings(listOf("sadly miss the boat")))
        )
        assertNull(
            "Idioms must return null rather than leaking the answer via unswapped distractors",
            PracticeExerciseGenerator.buildCollocationQuestion(idioms[0], idioms, seed = 1)
        )

        assertTrue(PracticeExerciseGenerator.checkActiveRecallAnswer("to be honest", "to be honest", "be honest"))
        assertTrue(PracticeExerciseGenerator.checkActiveRecallAnswer("kept my chin up", "keep your chin up", "kept my chin up"))
    }

    @Test
    fun pickStageForCardSkipsCollocationForIdioms() {
        val idiom = VocabEntryEntity(
            id = 501,
            term = "bite the bullet",
            entryType = EntryType.IDIOM,
            definitionEn = "Endure something difficult.",
            translationPl = "zacisnąć zęby",
            collocationsJson = encodeStrings(listOf("finally bite the bullet")),
            examplesJson = encodeExamples(listOf(ExampleSentence("Work", "She decided to bite the bullet and sign.")))
        )
        val stage = PracticeExerciseGenerator.pickStageForCard(
            entry = idiom,
            cardIndex = 2,
            selectedMode = PracticeMode.ADAPTIVE,
            poolSize = 10
        )
        assertEquals(PracticeMode.CLOZE, stage)
    }

    @Test
    fun r14_collocationQuestionSubstitutesInflectedSurfaceForm() {
        val pool = listOf(
            VocabEntryEntity(
                id = 601, term = "curb", partOfSpeech = "verb", entryType = EntryType.WORD,
                definitionEn = "Restrain.", translationPl = "ograniczać",
                collocationsJson = encodeStrings(listOf("curbing inflation"))
            ),
            VocabEntryEntity(
                id = 602, term = "foster", partOfSpeech = "verb", entryType = EntryType.WORD,
                definitionEn = "Encourage.", translationPl = "wspierać",
                collocationsJson = encodeStrings(listOf("foster innovation"))
            ),
            VocabEntryEntity(
                id = 603, term = "mitigate", partOfSpeech = "verb", entryType = EntryType.WORD,
                definitionEn = "Lessen.", translationPl = "łagodzić",
                collocationsJson = encodeStrings(listOf("mitigate risk"))
            ),
            VocabEntryEntity(
                id = 604, term = "bolster", partOfSpeech = "verb", entryType = EntryType.WORD,
                definitionEn = "Strengthen.", translationPl = "wzmacniać",
                collocationsJson = encodeStrings(listOf("bolster confidence"))
            )
        )
        val q = PracticeExerciseGenerator.buildCollocationQuestion(pool[0], pool, seed = 0)
        assertNotNull(q)
        assertEquals("curbing inflation", q!!.correctCollocation)
        assertTrue(
            "Distractors must substitute inflected surface form 'curbing', got: ${q.options}",
            q.options.all { it.contains("curbing", ignoreCase = true) }
        )
    }
}

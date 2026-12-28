package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.domain.PolishTrapsQuizEngine
import com.engapp.lexiflow.domain.TrapQuizCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolishTrapsQuizEngineTest {

    private val trapPool = listOf(
        VocabEntryEntity(
            id = 1,
            term = "ubiquitous",
            entryType = EntryType.WORD,
            definitionEn = "Present everywhere.",
            translationPl = "wszechobecny",
            polishTrap = "Nie myl z polskim ‘ubikacja’ — ubiquitous znaczy ‘wszechobecny’.",
            examplesJson = encodeExamples(listOf(ExampleSentence("News", "Smartphones are now ubiquitous across Europe.")))
        ),
        VocabEntryEntity(
            id = 2,
            term = "commensurate",
            entryType = EntryType.WORD,
            definitionEn = "Proportional.",
            translationPl = "współmierny",
            polishTrap = "Wymaga przyimka WITH (commensurate with effort), nie ‘to’.",
            examplesJson = encodeExamples(listOf(ExampleSentence("FT", "Pay should be commensurate with responsibility.")))
        ),
        VocabEntryEntity(
            id = 3,
            term = "ameliorate",
            entryType = EntryType.WORD,
            definitionEn = "To make better.",
            translationPl = "łagodzić",
            polishTrap = "Nie używaj przyimka ‘to’ po ameliorate.",
            examplesJson = encodeExamples(listOf(ExampleSentence("BBC", "Grants ameliorated the housing shortage.")))
        ),
        VocabEntryEntity(
            id = 4,
            term = "a storm in a teacup",
            entryType = EntryType.IDIOM,
            definitionEn = "Much fuss about nothing.",
            translationPl = "burza w szklance wody",
            polishTrap = "Brytyjska wersja idiomu; w USA mówi się ‘tempest in a teapot’.",
            examplesJson = encodeExamples(listOf(ExampleSentence("Dialogue", "The row was merely a storm in a teacup.")))
        )
    )

    @Test
    fun maskTargetInTrapPreventsAnswerLeakage() {
        val masked = PolishTrapsQuizEngine.maskTargetInTrap(trapPool[0].polishTrap, trapPool[0].term)
        assertFalse(masked.contains("ubiquitous", ignoreCase = true))
        assertTrue(masked.contains("________"))

        val maskedIdiom = PolishTrapsQuizEngine.maskTargetInTrap(
            "Używaj zwrotu a storm in a teacup w brytyjskim kontekście.",
            "a storm in a teacup"
        )
        assertFalse(maskedIdiom.contains("storm in a teacup", ignoreCase = true))
    }

    @Test
    fun generateSessionBuilds4UniqueOptionsPerQuestion() {
        val qs = PolishTrapsQuizEngine.generateSession(trapPool, TrapQuizCategory.ALL, count = 4, seed = 3)
        assertEquals(4, qs.size)
        qs.forEach { q ->
            assertEquals(4, q.options.size)
            assertEquals(4, q.options.distinct().size)
            assertTrue(q.options.contains(q.correctOption))
        }
    }

    @Test
    fun filterByCategorySelectsMatchingSubsetOrFallsBackCleanly() {
        val ff = PolishTrapsQuizEngine.filterByCategory(trapPool, TrapQuizCategory.FALSE_FRIENDS)
        assertTrue(ff.isNotEmpty())
        val preps = PolishTrapsQuizEngine.filterByCategory(trapPool, TrapQuizCategory.PREPOSITIONS_GRAMMAR)
        assertTrue(preps.any { it.term == "commensurate" })
    }

    @Test
    fun maskTargetInTrapRespectsWordBoundaries() {
        val masked = PolishTrapsQuizEngine.maskTargetInTrap("Avoid a pan in panic situations.", "pan")
        assertTrue(masked.contains("panic"))
        assertTrue(masked.contains("________"))
    }
}

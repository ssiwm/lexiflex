package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.domain.PolishTrapsQuizEngine
import com.engapp.lexiflow.domain.TrapQuestionStyle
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

    @Test
    fun r7_sepIdiomBeforeTailIrregularHyphenStarredAndLeakGuards() {
        val nipMasked = PolishTrapsQuizEngine.maskTargetInTrap(
            "Pamiętaj o szyku z zaimkiem: mówimy ‘nip IT in the bud’, a nie ‘nip in the bud it’!",
            "nip in the bud"
        )
        assertFalse("Expected single blank without leaking 'nip IT': $nipMasked", nipMasked.contains("nip", ignoreCase = true))
        assertTrue(nipMasked.contains("________"))

        val burnMasked = PolishTrapsQuizEngine.maskTargetInTrap(
            "W brytyjskim angielskim równie częsty imiesłów to ‘get one's fingers burnt’ (z ‘-t’).",
            "burn one's fingers"
        )
        assertFalse("Expected 'burnt' masked: $burnMasked", burnMasked.contains("burnt", ignoreCase = true))
        assertFalse("Expected 'fingers' masked: $burnMasked", burnMasked.contains("fingers", ignoreCase = true))

        val disMasked = PolishTrapsQuizEngine.maskTargetInTrap(
            "Piszemy ‘d-i-s-i-l-l-u-s-i-o-n-e-d’; błędne *‘disilusioned’.",
            "disillusioned"
        )
        assertFalse("Expected hyphen-spelled masked: $disMasked", disMasked.contains("d-i-s", ignoreCase = true))
        assertFalse("Expected starred misspelling masked: $disMasked", disMasked.contains("disilusioned", ignoreCase = true))

        val irascibleMasked = PolishTrapsQuizEngine.maskTargetInTrap(
            "Częsty błąd pisowni (nie *‘irrascible’ ani *‘irascable’).",
            "irascible"
        )
        assertFalse("Expected *‘irrascible’ masked: $irascibleMasked", irascibleMasked.contains("irrascible", ignoreCase = true))
        assertFalse("Expected *‘irascable’ masked: $irascibleMasked", irascibleMasked.contains("irascable", ignoreCase = true))

        val leakPool = listOf(
            VocabEntryEntity(
                id = 101, term = "rub off on", entryType = EntryType.PHRASAL_VERB,
                definitionEn = "Transfer.", translationPl = "udzielać się",
                polishTrap = "Watch word order: say ‘His optimism rubbed off on the team’, NEVER *‘The team rubbed off his optimism’."
            ),
            VocabEntryEntity(
                id = 102, term = "make do with", entryType = EntryType.PHRASAL_VERB,
                definitionEn = "Manage with less.", translationPl = "zadowolić się",
                polishTrap = "Fixed expression — always ‘make do’, NEVER *‘make doing’ or *‘do with’ alone."
            ),
            VocabEntryEntity(
                id = 103, term = "rebuttal", entryType = EntryType.WORD,
                definitionEn = "Counter-argument.", translationPl = "odparcie",
                polishTrap = "Double the ‘t’! ‘Rebut’ → ‘rebutted’, ‘rebutting’, ‘rebuttal’."
            ),
            VocabEntryEntity(
                id = 104, term = "perjury", entryType = EntryType.WORD,
                definitionEn = "Lying under oath.", translationPl = "krzywoprzysięstwo",
                polishTrap = "Don't confuse with lying; to perjure oneself is perjury."
            ),
            VocabEntryEntity(
                id = 105, term = "apprehension", entryType = EntryType.WORD,
                definitionEn = "Anxiety.", translationPl = "obawa",
                polishTrap = "Related to apprehend; apprehension means unease."
            )
        )
        val qs = PolishTrapsQuizEngine.generateSession(leakPool, TrapQuizCategory.ALL, count = 20, seed = 1)
        val trapToTermTerms = qs.filter { it.style == TrapQuestionStyle.TRAP_TO_TERM }.map { it.target.term }.toSet()
        assertTrue("Leaky traps must not produce TRAP_TO_TERM questions: $trapToTermTerms", trapToTermTerms.isEmpty())
    }

    @Test
    fun r8_masksIpaAcronymsHyphenSplitsAndNotMisspellings() {
        val queueMasked = PolishTrapsQuizEngine.maskTargetInTrap("Pronounced /kjuː/ in British English.", "queue")
        assertFalse("IPA must be masked: $queueMasked", queueMasked.contains("kjuː"))

        val cvMasked = PolishTrapsQuizEngine.maskTargetInTrap("In the UK send CVs, not resumes.", "CV")
        assertFalse("Short acronym plural CVs must be masked: $cvMasked", cvMasked.contains("CVs"))

        val refundMasked = PolishTrapsQuizEngine.maskTargetInTrap("Noun RE-fund vs verb re-FUND.", "refund")
        assertFalse("Hyphen split must be masked: $refundMasked", refundMasked.contains("RE-fund", ignoreCase = true))

        val detMasked = PolishTrapsQuizEngine.maskTargetInTrap("Write it carefully, NOT 'determinated'.", "determined")
        assertFalse("Unstarred NOT misspelling must be masked: $detMasked", detMasked.contains("determinated", ignoreCase = true))
    }

    @Test
    fun r9_masksUnquotedNeverMisspellingDashTripleAsciiIpaAndAvoidsStarBlank() {
        val gratefulMasked = PolishTrapsQuizEngine.maskTargetInTrap("Write grateful (NEVER *greatful).", "grateful")
        assertFalse("Unquoted NEVER *greatful must be masked: $gratefulMasked", gratefulMasked.contains("greatful", ignoreCase = true))
        assertFalse("Must not leave ugly *________ blank: $gratefulMasked", gratefulMasked.contains("*________"))

        val lieDownMasked = PolishTrapsQuizEngine.maskTargetInTrap(
            "Do not confuse 'lie down' (lie–lay–lain) with 'lay down' (lay–laid–laid).",
            "lie down"
        )
        assertFalse("Must mask lie–lay–lain: $lieDownMasked", lieDownMasked.contains("lie–lay–lain", ignoreCase = true))
        assertTrue("Must preserve contrasted 'lay down': $lieDownMasked", lieDownMasked.contains("'lay down'", ignoreCase = true))

        val bruiseMasked = PolishTrapsQuizEngine.maskTargetInTrap("Sounds like /bruːz/, never /brujs/.", "bruise")
        assertFalse("ASCII phonetic respelling near 'never' must be masked: $bruiseMasked", bruiseMasked.contains("/brujs/"))

        val fingersPool = listOf(
            VocabEntryEntity(
                id = 201, term = "keep your fingers crossed", entryType = EntryType.IDIOM,
                definitionEn = "Hope for good luck.", translationPl = "trzymać kciuki",
                polishTrap = "Nie mów 'keep your thumbs' — użyj tego angielskiego idiomu!"
            ),
            VocabEntryEntity(id = 202, term = "break a leg", entryType = EntryType.IDIOM, definitionEn = "Good luck.", translationPl = "połamania nóg", polishTrap = "Trap 2"),
            VocabEntryEntity(id = 203, term = "call it a day", entryType = EntryType.IDIOM, definitionEn = "Stop working.", translationPl = "kończyć na dziś", polishTrap = "Trap 3"),
            VocabEntryEntity(id = 204, term = "miss the boat", entryType = EntryType.IDIOM, definitionEn = "Lose a chance.", translationPl = "przegapić okazję", polishTrap = "Trap 4")
        )
        val qs = PolishTrapsQuizEngine.generateSession(fingersPool, TrapQuizCategory.ALL, count = 12, seed = 5)
        assertTrue(
            "Valid trap 'keep your fingers crossed' must not be falsely rejected by stopword 'your'",
            qs.any { it.style == TrapQuestionStyle.TRAP_TO_TERM && it.target.term == "keep your fingers crossed" }
        )
    }

    @Test
    fun contextPitfallSlotFallsBackToMeaningNuanceToPreserveCount() {
        val pool = (1..6).map { i ->
            VocabEntryEntity(
                id = 300L + i,
                term = "sensible$i",
                entryType = EntryType.WORD,
                definitionEn = "Practical and wise choice $i.",
                translationPl = "rozsądny $i",
                polishTrap = "Nie myl sensible$i z sensitive$i — oba słowa są fałszywymi przyjaciółmi!"
            )
        }
        val session = PolishTrapsQuizEngine.generateSession(pool, TrapQuizCategory.ALL, count = 6, seed = 1)
        assertEquals(6, session.size)
    }

    @Test
    fun r14_masksTrailingAsciiIpaAfterMaskedTokenAndRespectsUsAccent() {
        val masked = PolishTrapsQuizEngine.maskTargetInTrap("Wymawiaj /ʃɛdʒuːl/ /sked/ — uważaj na akcent.", "schedule")
        assertFalse("Trailing /ascii/ after /________/ must be masked: $masked", masked.contains("/sked/"))

        val pool = (1..6).map { i ->
            VocabEntryEntity(
                id = 400L + i,
                term = "colour$i",
                phoneticUk = "/uk_$i/",
                phoneticUs = "/us_$i/",
                entryType = EntryType.WORD,
                definitionEn = "Def $i",
                translationPl = "kolor $i",
                polishTrap = "Trap text $i"
            )
        }
        val usSession = PolishTrapsQuizEngine.generateSession(pool, TrapQuizCategory.ALL, count = 6, seed = 3, accent = "US")
        val nuanceQs = usSession.filter { it.style == TrapQuestionStyle.MEANING_NUANCE }
        assertTrue("Expected at least one MEANING_NUANCE item", nuanceQs.isNotEmpty())
        assertTrue("US session must show phoneticUs: ${nuanceQs.map { it.promptBody }}", nuanceQs.all { it.promptBody.contains("/us_") })
    }
}

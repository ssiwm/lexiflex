package com.engapp.lexiflow

import com.engapp.lexiflow.domain.PronunciationEvaluator
import com.engapp.lexiflow.domain.PronunciationVerdict
import com.engapp.lexiflow.domain.TokenMatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PronunciationEvaluatorTest {

    @Test
    fun exactSingleWordAndIdiomYieldHundredPercent() {
        val word = PronunciationEvaluator.evaluate("ameliorate", listOf("Ameliorate!"))
        assertEquals(100, word.scorePercent)
        assertTrue(word.matchedTargetTerm)
        assertEquals(PronunciationVerdict.EXCELLENT, word.verdict)
        assertEquals(TokenMatchStatus.EXACT, word.tokenFeedback.single().status)

        val idiom = PronunciationEvaluator.evaluate(
            expectedText = "a moot point",
            hypotheses = listOf("a moot point"),
            targetTerm = "a moot point"
        )
        assertEquals(100, idiom.scorePercent)
        assertTrue(idiom.matchedTargetTerm)
        assertEquals(3, idiom.tokenFeedback.size)
        assertTrue(idiom.tokenFeedback.all { it.status == TokenMatchStatus.EXACT })
    }

    @Test
    fun picksBestHypothesisFromNBestList() {
        val res = PronunciationEvaluator.evaluate(
            expectedText = "perspicacious",
            hypotheses = listOf("first spacious", "per spacious", "perspicacious"),
            targetTerm = "perspicacious"
        )
        assertEquals(100, res.scorePercent)
        assertEquals("perspicacious", res.bestTranscript)
        assertTrue(res.matchedTargetTerm)
        assertEquals(PronunciationVerdict.EXCELLENT, res.verdict)
    }

    @Test
    fun contractionsAndUkUsSpellingsMatchExactly() {
        val contraction = PronunciationEvaluator.evaluate(
            expectedText = "We don't realise it's crucial",
            hypotheses = listOf("we do not realize it is crucial")
        )
        assertEquals(100, contraction.scorePercent)
        assertEquals(PronunciationVerdict.EXCELLENT, contraction.verdict)
        assertTrue(contraction.tokenFeedback.all { it.status == TokenMatchStatus.EXACT })

        val colour = PronunciationEvaluator.evaluate(
            expectedText = "favour this colour programme",
            hypotheses = listOf("favor this color program")
        )
        assertEquals(100, colour.scorePercent)
    }

    @Test
    fun closeMatchAndMissedTokensAreClassifiedAccurately() {
        val res = PronunciationEvaluator.evaluate(
            expectedText = "corroborate the timeline immediately",
            hypotheses = listOf("corroborated timeline")
        )
        assertEquals(TokenMatchStatus.CLOSE, res.tokenFeedback[0].status) // corroborated ~ corroborate
        assertEquals(TokenMatchStatus.MISSED, res.tokenFeedback[1].status) // the
        assertEquals(TokenMatchStatus.EXACT, res.tokenFeedback[2].status) // timeline
        assertEquals(TokenMatchStatus.MISSED, res.tokenFeedback[3].status) // immediately
        assertTrue(res.scorePercent in 40..55)
        assertEquals(PronunciationVerdict.ALMOST, res.verdict)
    }

    @Test
    fun sentenceTargetTermCheckDetectsHitAndMiss() {
        val hit = PronunciationEvaluator.evaluate(
            expectedText = "Total pay should remain commensurate with value.",
            hypotheses = listOf("Total pay should remain commensurate with value"),
            targetTerm = "commensurate"
        )
        assertTrue(hit.matchedTargetTerm)
        assertEquals(100, hit.scorePercent)

        val miss = PronunciationEvaluator.evaluate(
            expectedText = "Total pay should remain commensurate with value.",
            hypotheses = listOf("Total pay should remain fair with value"),
            targetTerm = "commensurate"
        )
        assertFalse(miss.matchedTargetTerm)
        assertEquals(PronunciationVerdict.EXCELLENT, miss.verdict) // 6/7 words matched
    }

    @Test
    fun emptyOrBlankHypothesesReturnZeroAndRetry() {
        val empty = PronunciationEvaluator.evaluate("ubiquitous", emptyList())
        assertEquals(0, empty.scorePercent)
        assertFalse(empty.matchedTargetTerm)
        assertEquals(PronunciationVerdict.RETRY, empty.verdict)
        assertEquals(TokenMatchStatus.MISSED, empty.tokenFeedback.single().status)

        val blank = PronunciationEvaluator.evaluate("a black swan", listOf("   ", ""))
        assertEquals(0, blank.scorePercent)
        assertFalse(blank.matchedTargetTerm)
        assertEquals(3, blank.tokenFeedback.size)
        assertTrue(blank.tokenFeedback.all { it.status == TokenMatchStatus.MISSED })
    }

    @Test
    fun mergeDictatedTextHandlesCapitalizationAndSpacing() {
        assertEquals("We should proceed cautiously", PronunciationEvaluator.mergeDictatedText("", "we should proceed cautiously"))
        assertEquals("First point. Second point", PronunciationEvaluator.mergeDictatedText("First point.", "second point"))
        assertEquals("I agree, in principle", PronunciationEvaluator.mergeDictatedText("I agree,", "in principle"))
        assertEquals("Keep me", PronunciationEvaluator.mergeDictatedText("Keep me", "   "))
    }

    @Test
    fun rejectsUnrelatedWordsSharingFiveCharPrefixAndPenalizesExcessWords() {
        val wrongWord = PronunciationEvaluator.evaluate("superfluous", listOf("supermarket"), targetTerm = "superfluous")
        assertFalse(wrongWord.matchedTargetTerm)
        assertEquals(0, wrongWord.scorePercent)

        val rambling = PronunciationEvaluator.evaluate(
            expectedText = "cogent case",
            hypotheses = listOf("cogent case blah foo bar baz extra words"),
            targetTerm = "cogent case"
        )
        assertTrue(rambling.scorePercent < 95)
    }

    @Test
    fun r2_inflectionMatchingRejectsPanicForPanAndAcceptsIrregularPast() {
        val falsePos = PronunciationEvaluator.evaluate(
            expectedText = "The panel went out quickly",
            hypotheses = listOf("The panel went out quickly"),
            targetTerm = "pan out"
        )
        assertFalse("'panel' must not match 'pan'", falsePos.matchedTargetTerm)

        val irreg = PronunciationEvaluator.evaluate(
            expectedText = "The evidence bore out the thesis",
            hypotheses = listOf("The evidence bore out the thesis"),
            targetTerm = "bear out"
        )
        assertTrue("Irregular 'bore out' must match 'bear out'", irreg.matchedTargetTerm)
    }

    @Test
    fun r3_shortIrregularVerbsGoAndDoMatchPastForms() {
        val goRes = PronunciationEvaluator.evaluate(
            expectedText = "The launch went pear-shaped",
            hypotheses = listOf("The launch went pear-shaped"),
            targetTerm = "go pear-shaped"
        )
        assertTrue("Expected 'went pear-shaped' to match 'go pear-shaped'", goRes.matchedTargetTerm)

        val doRes = PronunciationEvaluator.evaluate(
            expectedText = "They did away with the old rule",
            hypotheses = listOf("They did away with the old rule"),
            targetTerm = "do away with"
        )
        assertTrue("Expected 'did away with' to match 'do away with'", doRes.matchedTargetTerm)
    }

    @Test
    fun r4_accentedWordsAndExtendedUkUsSpellingsMatchExactly() {
        val blase = PronunciationEvaluator.evaluate("blasé", listOf("blase"), targetTerm = "blasé")
        assertEquals(100, blase.scorePercent)
        assertTrue(blase.matchedTargetTerm)

        val ukUs = PronunciationEvaluator.evaluate("sombre theatre plough draughty", listOf("somber theater plow drafty"))
        assertEquals(100, ukUs.scorePercent)
    }

    @Test
    fun r5_inflectedUkUsAndDoubledConsonantFormsMatch() {
        val plough = PronunciationEvaluator.evaluate("ploughing through the backlog", listOf("plowing through the backlog"))
        assertEquals(100, plough.scorePercent)

        val parcel = PronunciationEvaluator.evaluate("parcelled out", listOf("parceled out"))
        assertEquals(100, parcel.scorePercent)

        val underpin = PronunciationEvaluator.evaluate("underpin", listOf("underpinned"), targetTerm = "underpin")
        assertTrue("Expected 'underpinned' to match target 'underpin'", underpin.matchedTargetTerm)
    }

    @Test
    fun r6_practisedExtendedPairsAndNoFalseCvcErMatches() {
        val practised = PronunciationEvaluator.evaluate("practised carefully", listOf("practiced carefully"))
        assertEquals(100, practised.scorePercent)

        val ukUs = PronunciationEvaluator.evaluate("neighbourhood backwards towards", listOf("neighborhood backward toward"))
        assertEquals(100, ukUs.scorePercent)

        val bit = PronunciationEvaluator.evaluate("bit", listOf("bitter"), targetTerm = "bit")
        assertFalse("'bitter' must not match 'bit'", bit.matchedTargetTerm)

        val ban = PronunciationEvaluator.evaluate("ban", listOf("banner"), targetTerm = "ban")
        assertFalse("'banner' must not match 'ban'", ban.matchedTargetTerm)
    }

    @Test
    fun r7_additionalUkUsPairsMatchExactly() {
        val spilt = PronunciationEvaluator.evaluate("cry over spilt milk", listOf("cry over spilled milk"))
        assertEquals(100, spilt.scorePercent)

        val pairs = PronunciationEvaluator.evaluate(
            "savoury furore panellist panellists recognisable equaliser archaeological",
            listOf("savory furor panelist panelists recognizable equalizer archeological")
        )
        assertEquals(100, pairs.scorePercent)
    }

    @Test
    fun r9_slashPlaceholdersTokenizeCleanly() {
        val adviceRes = PronunciationEvaluator.evaluate(
            expectedText = "take advice",
            hypotheses = listOf("take advice"),
            targetTerm = "take his/her advice"
        )
        assertTrue("Expected 'take advice' to match 'take his/her advice'", adviceRes.matchedTargetTerm)

        val handRes = PronunciationEvaluator.evaluate(
            expectedText = "give a hand",
            hypotheses = listOf("give a hand"),
            targetTerm = "give sb/sth a hand"
        )
        assertTrue("Expected 'give a hand' to match 'give sb/sth a hand'", handRes.matchedTargetTerm)
    }

    @Test
    fun r14_dpAlignmentHandlesDroppedLeadingRepeatedWord() {
        val res = PronunciationEvaluator.evaluate(
            expectedText = "The cat sat on the mat",
            hypotheses = listOf("cat sat on the mat")
        )
        assertTrue("Expected DP alignment score >= 80 (5/6 = 83%), got ${res.scorePercent}", res.scorePercent >= 80)
        assertEquals(83, res.scorePercent)
    }

    @Test
    fun r14_strictStemRulesPreventFalseMatchesOnYAndEWords() {
        assertFalse("'moods' must NOT inflect-match 'moody'", PronunciationEvaluator.isInflectedMatch("moody", "moods"))
        assertFalse("'cars' must NOT inflect-match 'care'", PronunciationEvaluator.isInflectedMatch("care", "cars"))
        assertTrue("'carried' must inflect-match 'carry'", PronunciationEvaluator.isInflectedMatch("carry", "carried"))
        assertTrue("'caring' must inflect-match 'care'", PronunciationEvaluator.isInflectedMatch("care", "caring"))
    }
}

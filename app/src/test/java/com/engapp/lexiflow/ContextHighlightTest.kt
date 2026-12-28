package com.engapp.lexiflow

import com.engapp.lexiflow.ui.components.findHighlightRanges
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextHighlightTest {

    @Test
    fun highlightsExactMatchCaseInsensitive() {
        val sentence = "Algorithmic recommendations have become ubiquitous across cities."
        val ranges = findHighlightRanges(sentence, "ubiquitous")
        assertTrue(ranges.isNotEmpty())
        val matched = sentence.substring(ranges.first())
        assertTrue(matched.equals("ubiquitous", ignoreCase = true))
    }

    @Test
    fun highlightsInflectedVerbForm() {
        val sentence = "Local charities spearheaded the drive to reopen the historic baths."
        val ranges = findHighlightRanges(sentence, "spearhead")
        assertTrue(ranges.isNotEmpty())
        val matched = sentence.substring(ranges.first())
        assertTrue(matched.equals("spearheaded", ignoreCase = true))
    }

    @Test
    fun highlightsPhrasalVerbWithPastTenseAndSeparation() {
        val sentence = "Auditors swiftly zeroed in on three suspicious shell invoices."
        val ranges = findHighlightRanges(sentence, "zero in on")
        assertTrue(ranges.isNotEmpty())
        val matchedTexts = ranges.map { sentence.substring(it).lowercase() }
        assertTrue(matchedTexts.any { it.startsWith("zero") })
    }

    @Test
    fun highlightsIdiomIgnoringLeadingArticle() {
        val sentence = "Hyper-personalisation is a classic double-edged sword for brands."
        val ranges = findHighlightRanges(sentence, "a double-edged sword")
        assertTrue(ranges.isNotEmpty())
        assertTrue(sentence.substring(ranges.first()).contains("double-edged sword", ignoreCase = true))
    }

    @Test
    fun returnsEmptyWhenTargetAbsent() {
        val ranges = findHighlightRanges("A calm evening over the Thames.", "magnanimous")
        assertFalse(ranges.isNotEmpty())
    }

    @Test
    fun r4_avoidsCalmlyForCallSupportsTrailingPrepSeparableParticlesAndNoDuplicates() {
        val bluff = "Procurement calmly called the vendor's bluff on walking away mid-quarter."
        val bluffTexts = findHighlightRanges(bluff, "call someone's bluff").map { bluff.substring(it).lowercase() }
        assertFalse("Must not highlight 'calmly': $bluffTexts", bluffTexts.any { it.contains("calmly") })
        assertTrue("Must highlight 'called': $bluffTexts", bluffTexts.any { it == "called" })

        val terms = "She had to come to terms with the restructuring."
        val termsTexts = findHighlightRanges(terms, "come to terms with").map { terms.substring(it).lowercase() }
        assertTrue("Trailing 'with' should be highlighted: $termsTexts", termsTexts.any { it.contains("with") })

        val cameTerms = "She came to terms with the restructuring."
        val cameTexts = findHighlightRanges(cameTerms, "come to terms with").map { cameTerms.substring(it).lowercase() }
        assertTrue("Conjugated trailing 'with' should be highlighted: $cameTexts", cameTexts.contains("with"))

        val force = "Whips used an overnight guillotine motion to force the contested transport bill through."
        val forceTexts = findHighlightRanges(force, "force through").map { force.substring(it).lowercase() }
        assertTrue("Separable particle 'through' should be highlighted: $forceTexts", forceTexts.contains("through"))

        val nail = "She hit the nail on the head immediately."
        val nailRanges = findHighlightRanges(nail, "hit the nail on the head")
        assertTrue("No duplicate overlapping ranges expected: $nailRanges", nailRanges.size == nailRanges.distinct().size)

        val bridge = "Sending that angry reply at midnight would burn every bridge in the lab."
        val bridgeTexts = findHighlightRanges(bridge, "burn one's bridges").map { bridge.substring(it).lowercase() }
        assertTrue("Plural 'bridges' should match singular 'bridge': $bridgeTexts", bridgeTexts.contains("bridge"))
    }

    @Test
    fun r5_backPhrasalsKeepDownAndPreferTheBeforeTargetContentWord() {
        val backDown = "The minister backed down after mounting pressure."
        val backDownTexts = findHighlightRanges(backDown, "back down").map { backDown.substring(it).lowercase() }
        assertTrue("Expected 'backed': $backDownTexts", backDownTexts.contains("backed"))

        val backUp = "She was backing up the analyst's figures."
        val backUpTexts = findHighlightRanges(backUp, "back up").map { backUp.substring(it).lowercase() }
        assertTrue("Expected 'backing': $backUpTexts", backUpTexts.contains("backing"))

        val kick = "The committee kicked the can down the road again."
        val kickTexts = findHighlightRanges(kick, "kick the can down the road").map { kick.substring(it).lowercase() }
        assertTrue("Expected 'down' to be highlighted: $kickTexts", kickTexts.any { it.contains("down") })

        val shoulder = "The executive gave the journalist the cold shoulder after the leak."
        val shoulderRanges = findHighlightRanges(shoulder, "give someone the cold shoulder")
        val coldStart = shoulder.indexOf("cold")
        val theBeforeCold = shoulder.indexOf("the cold")
        assertTrue(
            "Expected highlight covering 'the' directly before 'cold' ($theBeforeCold..${coldStart}): $shoulderRanges",
            shoulderRanges.any { it.first <= theBeforeCold && it.last >= theBeforeCold + 2 }
        )
    }
}

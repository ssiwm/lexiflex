package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.ArticleAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleAnalyzerTest {

    private val entries = listOf(
        VocabEntryEntity(
            id = 1,
            term = "ameliorate",
            entryType = EntryType.WORD,
            definitionEn = "To make a bad situation better.",
            translationPl = "łagodzić, poprawiać",
            wordFamily = "ameliorate (v) · amelioration (n)"
        ),
        VocabEntryEntity(
            id = 2,
            term = "commensurate",
            entryType = EntryType.WORD,
            definitionEn = "Corresponding in size or degree.",
            translationPl = "współmierny"
        ),
        VocabEntryEntity(
            id = 3,
            term = "burn the midnight oil",
            entryType = EntryType.IDIOM,
            definitionEn = "To work late into the night.",
            translationPl = "pracować do późna w nocy"
        ),
        VocabEntryEntity(
            id = 4,
            term = "the elephant in the room",
            entryType = EntryType.IDIOM,
            definitionEn = "An obvious problem everyone avoids mentioning.",
            translationPl = "słoń w pokoju"
        ),
        VocabEntryEntity(
            id = 5,
            term = "iron out",
            entryType = EntryType.PHRASAL_VERB,
            definitionEn = "To resolve minor difficulties.",
            translationPl = "wygładzić, rozwiązać"
        ),
        VocabEntryEntity(
            id = 6,
            term = "oil",
            entryType = EntryType.WORD,
            definitionEn = "Viscous liquid.",
            translationPl = "olej"
        )
    )

    @Test
    fun findBestLocalMatchHandlesExactInflectedAndWordFamilyForms() {
        assertEquals("commensurate", ArticleAnalyzer.findBestLocalMatch(" “commensurate,” ", entries)?.term)
        assertEquals("ameliorate", ArticleAnalyzer.findBestLocalMatch("ameliorated", entries)?.term)
        assertEquals("ameliorate", ArticleAnalyzer.findBestLocalMatch("amelioration", entries)?.term)
        assertEquals("the elephant in the room", ArticleAnalyzer.findBestLocalMatch("elephant in the room", entries)?.term)
    }

    @Test
    fun analyzeArticlePrefersLongestMultiWordIdiomOverSingleWord() {
        val text = "Analysts were burning the midnight oil to iron out the remaining issues. The new policy ameliorated conditions."
        val res = ArticleAnalyzer.analyzeArticle(text, entries)
        val terms = res.uniqueMatchedEntries.map { it.term }.toSet()
        assertTrue(terms.contains("burn the midnight oil"))
        assertTrue(terms.contains("iron out"))
        assertTrue(terms.contains("ameliorate"))
        assertTrue("Multi-word idiom must win over 'oil'", !terms.contains("oil"))
        assertNotNull(res.sentenceByWordId[1L])
        assertTrue(res.sentenceByWordId[1L]!!.contains("ameliorated"))
    }

    @Test
    fun tokenizeForDisplayCoversEntireInputWithZeroGaps() {
        val text = "Ministers glossed over the elephant in the room during Parliament."
        val analysis = ArticleAnalyzer.analyzeArticle(text, entries)
        val spans = ArticleAnalyzer.tokenizeForDisplay(text, analysis.matches)
        val reconstructed = spans.joinToString("") { it.text }
        assertEquals(text, reconstructed)
        assertTrue(spans.any { it.match?.entry?.term == "the elephant in the room" })
    }

    @Test
    fun sampleLibraryHasTenRichMultiParagraphArticles() {
        assertTrue("Expected at least 10 offline micro-articles", ArticleAnalyzer.sampleArticles.size >= 10)
        ArticleAnalyzer.sampleArticles.forEach { sample ->
            assertTrue(sample.title.isNotBlank())
            assertTrue(sample.source.isNotBlank())
            val paras = ArticleAnalyzer.splitParagraphs(sample.body)
            assertTrue("Expected >=2 paragraphs in ${sample.id}", paras.size >= 2)
        }
        val singleBlock = ArticleAnalyzer.splitParagraphs("First line.\nSecond line.")
        assertEquals(2, singleBlock.size)
    }

    @Test
    fun allSixB1B2OfflineArticlesMatchAtLeastSixRealSeedEntriesEach() {
        val file = listOf(
            java.io.File("src/main/assets/seed_b1_b2.json"),
            java.io.File("app/src/main/assets/seed_b1_b2.json")
        ).firstOrNull { it.exists() } ?: error("Could not locate seed_b1_b2.json")
        val seed = com.google.gson.Gson().fromJson(
            file.readText(Charsets.UTF_8),
            com.engapp.lexiflow.data.local.SeedFile::class.java
        )
        val b12Entries = seed.entries.mapIndexed { idx, e ->
            VocabEntryEntity(
                id = (idx + 1).toLong(),
                term = e.term.trim(),
                cefrLevel = e.cefrLevel,
                entryType = e.entryType,
                definitionEn = e.definitionEn,
                translationPl = e.translationPl,
                wordFamily = e.wordFamily
            )
        }
        val b12Articles = ArticleAnalyzer.sampleArticles.filter { it.levelBand == "B1–B2" }
        assertEquals(6, b12Articles.size)
        b12Articles.forEach { sample ->
            val analysis = ArticleAnalyzer.analyzeArticle(sample.body, b12Entries)
            assertTrue(
                "B1-B2 article '${sample.id}' matched only ${analysis.uniqueMatchedEntries.size} entries (need >=6)",
                analysis.uniqueMatchedEntries.size >= 6
            )
        }
    }

    @Test
    fun r2_cachedIndexReflectsLiveKnowledgeStateAndFavoriteChanges() {
        val unseen = com.engapp.lexiflow.data.local.VocabEntryEntity(
            id = 501,
            term = "ubiquitous",
            definitionEn = "Present everywhere.",
            translationPl = "wszechobecny",
            knowledgeState = com.engapp.lexiflow.data.local.KnowledgeState.UNSEEN,
            isFavorite = false
        )
        val first = ArticleAnalyzer.analyzeArticle("Smartphones are ubiquitous today.", listOf(unseen))
        assertEquals(com.engapp.lexiflow.data.local.KnowledgeState.UNSEEN, first.uniqueMatchedEntries.single().knowledgeState)

        val updated = unseen.copy(knowledgeState = com.engapp.lexiflow.data.local.KnowledgeState.TO_LEARN, isFavorite = true)
        val second = ArticleAnalyzer.analyzeArticle("Smartphones are ubiquitous today.", listOf(updated))
        assertEquals(com.engapp.lexiflow.data.local.KnowledgeState.TO_LEARN, second.uniqueMatchedEntries.single().knowledgeState)
        assertTrue(second.uniqueMatchedEntries.single().isFavorite)
    }

    @Test
    fun r2_matchesSeparablePhrasalVerbsAndNewIrregularVerbs() {
        val list = listOf(
            com.engapp.lexiflow.data.local.VocabEntryEntity(id = 1, term = "mull over", definitionEn = "Think carefully", translationPl = "rozważyć"),
            com.engapp.lexiflow.data.local.VocabEntryEntity(id = 2, term = "pin down", definitionEn = "Define precisely", translationPl = "doprecyzować"),
            com.engapp.lexiflow.data.local.VocabEntryEntity(id = 3, term = "cling to", definitionEn = "Hold tightly", translationPl = "kurczowo się trzymać"),
            com.engapp.lexiflow.data.local.VocabEntryEntity(id = 4, term = "eat humble pie", definitionEn = "Apologise humbly", translationPl = "ukorzyć się")
        )
        val text = "She will mull it over while they pin the vendor down. Critics clung to old data before they ate humble pie."
        val res = ArticleAnalyzer.analyzeArticle(text, list)
        val matched = res.uniqueMatchedEntries.map { it.term }.toSet()
        assertTrue("Expected separable phrasals & irregulars, got $matched", matched == setOf("mull over", "pin down", "cling to", "eat humble pie"))
    }

    @Test
    fun r3_blocksSentinelWordFamilyMatchesAndHandlesAbbreviationsBackward() {
        val entriesWithSentinels = listOf(
            VocabEntryEntity(id = 1, term = "proviso", definitionEn = "d", translationPl = "p", wordFamily = "none"),
            VocabEntryEntity(id = 2, term = "quandary", definitionEn = "d", translationPl = "p", wordFamily = "noun"),
            VocabEntryEntity(id = 3, term = "ironclad", definitionEn = "d", translationPl = "p", wordFamily = "binding"),
            VocabEntryEntity(id = 4, term = "veracity", definitionEn = "d", translationPl = "p", wordFamily = "true"),
            VocabEntryEntity(id = 5, term = "drag on", definitionEn = "d", translationPl = "p"),
            VocabEntryEntity(id = 6, term = "border on", definitionEn = "d", translationPl = "p")
        )
        val combined = ArticleAnalyzer.sampleArticles.joinToString("\n\n") { it.body }
        val res = ArticleAnalyzer.analyzeArticle(combined, entriesWithSentinels)
        val terms = res.uniqueMatchedEntries.map { it.term }.toSet()
        assertTrue("Sentinel wordFamily must not match: $terms", terms.intersect(setOf("proviso", "quandary", "ironclad", "veracity")).isEmpty())

        val phrasalText = "The negotiations dragged on for weeks without progress."
        val pRes = ArticleAnalyzer.analyzeArticle(phrasalText, entriesWithSentinels)
        assertEquals(setOf("drag on"), pRes.uniqueMatchedEntries.map { it.term }.toSet())

        val abbrevText = "Earlier, Dr. Smith met the U.S. envoy to review a robust plan."
        val idx = abbrevText.indexOf("robust")
        val sent = ArticleAnalyzer.extractSentenceAt(abbrevText, idx, idx + 6)
        assertTrue("Backward scan must not break at Dr. or U.S.: $sent", sent.contains("Dr. Smith") && sent.contains("U.S."))
    }

    @Test
    fun r4_accentedLoanwordsShortVerbsAndStrictSeparablePhrasals() {
        val testEntries = listOf(
            VocabEntryEntity(id = 1, term = "précis", definitionEn = "Summary", translationPl = "streszczenie"),
            VocabEntryEntity(id = 2, term = "détente", definitionEn = "Easing tension", translationPl = "odprężenie"),
            VocabEntryEntity(id = 3, term = "blasé", definitionEn = "Unimpressed", translationPl = "znudzony"),
            VocabEntryEntity(id = 4, term = "do up", definitionEn = "Renovate", translationPl = "odnowić"),
            VocabEntryEntity(id = 5, term = "shy away from", definitionEn = "Avoid", translationPl = "unikać"),
            VocabEntryEntity(id = 6, term = "eke out", definitionEn = "Stretch", translationPl = "wiązać koniec z końcem"),
            VocabEntryEntity(id = 7, term = "dwell on", definitionEn = "Linger on", translationPl = "rozwodzić się")
        )
        val text = "He wrote a précis on détente yet sounded blasé. They shied away from eking out savings while dwelling on errors, and did wonders to break up boredom."
        val matched = ArticleAnalyzer.analyzeArticle(text, testEntries).uniqueMatchedEntries.map { it.term }.toSet()
        assertTrue("Expected accented terms + short verbs: $matched", setOf("précis", "détente", "blasé", "shy away from", "eke out", "dwell on").all { it in matched })
        assertTrue("'do up' must not match 'did wonders to break up': $matched", "do up" !in matched)

        val quotedText = "“Watch out.” Ministers cited e.g. energy costs in a robust budget."
        val rIdx = quotedText.indexOf("robust")
        val qSent = ArticleAnalyzer.extractSentenceAt(quotedText, rIdx, rIdx + 6)
        assertTrue("Must stop after closing quote and not break at e.g.: $qSent", qSent.startsWith("Ministers") && qSent.contains("e.g."))
    }

    @Test
    fun r5_accentedLocalLookupParentheticalAndClosingQuoteSentenceBounds() {
        val denouement = listOf(
            VocabEntryEntity(id = 10, term = "denouement", definitionEn = "Final outcome.", translationPl = "rozwiązanie akcji")
        )
        assertEquals("denouement", ArticleAnalyzer.findBestLocalMatch("dénouements", denouement)?.term)

        val parenText = "Policy shifted (e.g. fiscal rules) to deliver a \"robust.\" outcome later."
        val rIdx = parenText.indexOf("robust")
        val sent = ArticleAnalyzer.extractSentenceAt(parenText, rIdx, rIdx + 6)
        assertTrue("Must keep '(e.g.' intact and consume closing quote: $sent", sent.contains("(e.g. fiscal rules)") && sent.contains("\"robust.\""))

        val fwText = "Growth slowed, e.g. in manufacturing, despite a robust recovery."
        val fwIdx = fwText.indexOf("e.g.")
        val fwSent = ArticleAnalyzer.extractSentenceAt(fwText, fwIdx, fwIdx + 4)
        assertTrue("Forward scan must not break at 'e.g.': $fwSent", fwSent.contains("robust recovery"))
    }

    @Test
    fun r6_curlyApostropheLookupParentheticalInitialIncAndNoFalseFamilyMatches() {
        val pandora = listOf(
            VocabEntryEntity(id = 11, term = "Pandora's box", definitionEn = "Source of trouble.", translationPl = "puszka Pandory")
        )
        assertEquals("Pandora's box", ArticleAnalyzer.findBestLocalMatch("Pandora’s box", pandora)?.term)

        val parenInit = "(A. Smith) proposed a robust plan."
        val s1 = ArticleAnalyzer.extractSentenceAt(parenInit, parenInit.indexOf("robust"), parenInit.indexOf("robust") + 6)
        assertTrue("Must keep '(A. Smith)': $s1", s1.startsWith("(A. Smith)"))

        val parenEnd = "(He said \"Wait.\") A robust plan followed."
        val s2 = ArticleAnalyzer.extractSentenceAt(parenEnd, parenEnd.indexOf("robust"), parenEnd.indexOf("robust") + 6)
        assertTrue("Must stop after '.\")': $s2", s2.startsWith("A robust"))

        val incEnd = "They sued Acme Inc. The robust defence won."
        val s3 = ArticleAnalyzer.extractSentenceAt(incEnd, incEnd.indexOf("Acme"), incEnd.indexOf("Acme") + 4)
        assertFalse("Sentence-final Inc. must end sentence: $s3", s3.contains("defence"))

        val falseFamEntries = listOf(
            VocabEntryEntity(id = 21, term = "protectionism", definitionEn = "d", translationPl = "p", wordFamily = "protect (v), protectionist (adj)"),
            VocabEntryEntity(id = 22, term = "constituent", definitionEn = "d", translationPl = "p", wordFamily = "constitutional (adj)"),
            VocabEntryEntity(id = 23, term = "restitution", definitionEn = "d", translationPl = "p", wordFamily = "restore (v)"),
            VocabEntryEntity(id = 24, term = "appellate", definitionEn = "d", translationPl = "p", wordFamily = "appeal (v)")
        )
        val combined = ArticleAnalyzer.sampleArticles.joinToString("\n\n") { it.body }
        val analysis = ArticleAnalyzer.analyzeArticle(combined, falseFamEntries)
        val matched = analysis.uniqueMatchedEntries.map { it.term }.toSet()
        assertTrue("False wordFamily matches must not fire on sampleArticles: $matched", matched.intersect(setOf("constituent", "restitution", "appellate")).isEmpty())
        val protectMatch = analysis.matches.filter { it.entry.term == "protectionism" }.map { it.surfaceText.lowercase() }
        assertFalse("'protect' must not falsely match protectionism: $protectMatch", "protect" in protectMatch)
    }

    @Test
    fun r7_spacedInitialsUsBoundaryClosingBracketContractionsAndSentinels() {
        val jk = "J. K. Rowling wrote a famous novel."
        val jkSent = ArticleAnalyzer.extractSentenceAt(jk, jk.indexOf("Rowling"), jk.indexOf("Rowling") + 7)
        assertTrue("Must keep spaced initials 'J. K. Rowling': $jkSent", jkSent.startsWith("J. K. Rowling"))

        val us = "Policy shifted in the U.S. However, markets stayed calm."
        val usSent = ArticleAnalyzer.extractSentenceAt(us, us.indexOf("Policy"), us.indexOf("Policy") + 6)
        assertFalse("Must break after 'U.S.' before 'However': $usSent", usSent.contains("However"))
        assertTrue(usSent.endsWith("U.S."))

        val bracketed = "[Wait.] Next sentence."
        val bracketSent = ArticleAnalyzer.extractSentenceAt(bracketed, bracketed.indexOf("Wait"), bracketed.indexOf("Wait") + 4)
        assertTrue("Must keep closing ']': $bracketSent", bracketSent.endsWith("]"))
        assertFalse(bracketSent.contains("Next"))

        val tokens = ArticleAnalyzer.tokenizeForDisplay("You're sure we're ready, aren't they're?", emptyList())
        val tappable = tokens.filter { it.isTappableUnknownWord }.map { it.text.lowercase() }
        assertFalse("Contractions must not be tappable unknown words: $tappable", "you're" in tappable || "we're" in tappable || "they're" in tappable)

        val sentinelEntries = listOf(
            VocabEntryEntity(id = 31, term = "treatment", definitionEn = "d", translationPl = "p", wordFamily = "treat (v)"),
            VocabEntryEntity(id = 32, term = "objective", definitionEn = "d", translationPl = "p", wordFamily = "object (n)")
        )
        val res = ArticleAnalyzer.analyzeArticle("They treat the object carefully.", sentinelEntries)
        assertTrue("Sentinel wordFamily items must not match: ${res.uniqueMatchedEntries.map { it.term }}", res.uniqueMatchedEntries.isEmpty())
    }

    @Test
    fun sampleArticlesForBandFiltersStrictlyByBand() {
        val b12 = ArticleAnalyzer.sampleArticlesForBand(com.engapp.lexiflow.data.local.LevelBand.B1_B2)
        val c12 = ArticleAnalyzer.sampleArticlesForBand(com.engapp.lexiflow.data.local.LevelBand.C1_C2)
        val all = ArticleAnalyzer.sampleArticlesForBand(com.engapp.lexiflow.data.local.LevelBand.ALL)

        assertTrue(b12.isNotEmpty() && b12.all { it.levelBand == "B1–B2" })
        assertTrue(c12.isNotEmpty() && c12.all { it.levelBand == "C1–C2" })
        assertEquals(ArticleAnalyzer.sampleArticles.size, all.size)
        assertEquals(b12.size + c12.size, all.size)
    }

    @Test
    fun matchesCurlyApostrophesInFirstTokenOfBundledIdioms() {
        val entries = listOf(
            VocabEntryEntity(id = 501, term = "Achilles' heel", entryType = com.engapp.lexiflow.data.local.EntryType.IDIOM, definitionEn = "d", translationPl = "t"),
            VocabEntryEntity(id = 502, term = "Hobson's choice", entryType = com.engapp.lexiflow.data.local.EntryType.IDIOM, definitionEn = "d", translationPl = "t"),
            VocabEntryEntity(id = 503, term = "Pandora's box", entryType = com.engapp.lexiflow.data.local.EntryType.IDIOM, definitionEn = "d", translationPl = "t"),
            VocabEntryEntity(id = 504, term = "wouldn't touch with a bargepole", entryType = com.engapp.lexiflow.data.local.EntryType.IDIOM, definitionEn = "d", translationPl = "t"),
            VocabEntryEntity(id = 505, term = "don't judge a book by its cover", entryType = com.engapp.lexiflow.data.local.EntryType.IDIOM, definitionEn = "d", translationPl = "t")
        )
        val prose = "His Achilles’ heel became clear. It was Hobson’s choice, opening Pandora’s box. I wouldn’t touch with a bargepole such advice; don’t judge a book by its cover."
        val matched = ArticleAnalyzer.analyzeArticle(prose, entries).uniqueMatchedEntries.map { it.term }.toSet()
        assertEquals(entries.map { it.term }.toSet(), matched)
    }

    @Test
    fun backwardSentenceScanStopsAtSentenceFinalAbbreviations() {
        val sampleEntries = listOf(
            VocabEntryEntity(id = 701, term = "surge", entryType = EntryType.WORD, definitionEn = "rise sharply", translationPl = "wzrosnąć")
        )
        val text1 = "Shares dipped at Acme Inc. The market surge surprised analysts."
        val s1 = ArticleAnalyzer.analyzeArticle(text1, sampleEntries).sentenceByWordId[701L]
        assertNotNull(s1)
        assertFalse("Should not bleed into prior sentence ending with Inc.: $s1", s1!!.contains("Acme"))
        assertTrue("Expected second sentence: $s1", s1.contains("The market surge"))

        val text2 = "Rates rose in the U.S. Economists warned of a surge next quarter."
        val s2 = ArticleAnalyzer.analyzeArticle(text2, sampleEntries).sentenceByWordId[701L]
        assertNotNull(s2)
        assertFalse("Should not bleed into prior sentence ending with U.S.: $s2", s2!!.contains("Rates rose"))
        assertTrue("Expected second sentence: $s2", s2.contains("Economists warned"))

        val text3 = "Shares dipped at Acme Inc. \"The market surge shocked analysts.\""
        val s3 = ArticleAnalyzer.analyzeArticle(text3, sampleEntries).sentenceByWordId[701L]
        assertNotNull(s3)
        assertFalse("Should not bleed across opening quote after Inc.: $s3", s3!!.contains("Acme"))
        assertTrue("Expected quoted sentence: $s3", s3.contains("The market surge"))
    }

    @Test
    fun r14_matchesTwoWordCustomEntriesStartingWithArticleOrTo() {
        val entries = listOf(
            VocabEntryEntity(id = 801, term = "a must", entryType = EntryType.IDIOM, definitionEn = "essential item", translationPl = "konieczność", isCustom = true),
            VocabEntryEntity(id = 802, term = "the ropes", entryType = EntryType.IDIOM, definitionEn = "procedures", translationPl = "tajniki", isCustom = true),
            VocabEntryEntity(id = 803, term = "to hand", entryType = EntryType.IDIOM, definitionEn = "available nearby", translationPl = "pod ręką", isCustom = true)
        )
        val res = ArticleAnalyzer.analyzeArticle("Good notes are a must; keep a guide to hand while learning the ropes.", entries)
        val matched = res.uniqueMatchedEntries.map { it.term }.toSet()
        assertEquals(setOf("a must", "the ropes", "to hand"), matched)
    }
}

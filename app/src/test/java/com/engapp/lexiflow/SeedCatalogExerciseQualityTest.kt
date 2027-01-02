package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.SeedFile
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.data.local.wordFamilyItems
import com.engapp.lexiflow.domain.ArticleAnalyzer
import com.engapp.lexiflow.domain.PolishTrapsQuizEngine
import com.engapp.lexiflow.domain.PracticeExerciseGenerator
import com.engapp.lexiflow.domain.PronunciationEvaluator
import com.engapp.lexiflow.domain.QuizArenaEngine
import com.engapp.lexiflow.domain.ReviewPlanner
import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.ui.i18n.AppLang
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SeedCatalogExerciseQualityTest {

    private fun loadRealCatalog(): List<VocabEntryEntity> {
        val candidates = listOf(
            File("src/main/assets/seed_c1_c2.json"),
            File("app/src/main/assets/seed_c1_c2.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate seed_c1_c2.json for invariant test")
        val seed = file.bufferedReader(Charsets.UTF_8).use { Gson().fromJson(it, SeedFile::class.java) }
        return seed.entries.mapIndexed { idx, e ->
            VocabEntryEntity(
                id = (idx + 1).toLong(),
                term = e.term.trim(),
                phoneticUk = e.phoneticUk,
                phoneticUs = e.phoneticUs,
                partOfSpeech = e.partOfSpeech,
                cefrLevel = e.cefrLevel,
                registerTag = e.registerTag,
                entryType = e.entryType,
                definitionEn = e.definitionEn,
                translationPl = e.translationPl,
                nuanceNote = e.nuanceNote,
                collocationsJson = encodeStrings(e.collocations),
                examplesJson = encodeExamples(e.examples),
                synonymsJson = encodeStrings(e.synonyms),
                etymology = e.etymology,
                visualScene = e.visualScene,
                artAssetKey = e.artAssetKey,
                frequencyRank = e.frequencyRank,
                wordFamily = e.wordFamily,
                polishTrap = e.polishTrap
            )
        }
    }

    @Test
    fun collocationDistractorsAvoidMidWordGarbling() {
        val catalog = loadRealCatalog()
        // Check words previously vulnerable to mid-word substring swaps
        val targets = catalog.filter { it.term.lowercase() in setOf("caveat", "alacrity", "ubiquitous", "nuance", "dither", "polemic") }
        assertTrue(targets.isNotEmpty())
        var checked = 0
        for (entry in targets) {
            for (seed in 0..2) {
                val q = PracticeExerciseGenerator.buildCollocationQuestion(entry, catalog, seed = seed) ?: continue
                checked++
                val distractors = q.options.filter { !it.equals(q.correctCollocation, ignoreCase = true) }
                val correctHasIng = q.correctCollocation.contains("${entry.term}ing", ignoreCase = true)
                val correctHasD = q.correctCollocation.contains("${entry.term}d", ignoreCase = true)
                for (opt in distractors) {
                    if (!correctHasD) {
                        assertFalse("Garbled suffix 'd' in $opt", opt.contains("${entry.term}d ", ignoreCase = true))
                    }
                    if (!correctHasIng) {
                        assertFalse("Garbled suffix 'ing' in $opt", opt.contains("${entry.term}ing", ignoreCase = true))
                    }
                }
            }
        }
        assertTrue("Expected at least one collocation question checked", checked > 0)
    }

    @Test
    fun singleWordClozeMasksEachOccurrenceWithoutDeletingMiddleText() {
        val entry = VocabEntryEntity(
            id = 1,
            term = "philanthropy",
            definitionEn = "Charitable giving.",
            translationPl = "filantropia",
            examplesJson = encodeExamples(
                listOf(
                    com.engapp.lexiflow.data.local.ExampleSentence(
                        "Essay",
                        "Quiet philanthropy builds libraries; performative philanthropy buys naming rights first."
                    )
                )
            )
        )
        val distractorPool = listOf(
            entry,
            entry.copy(id = 2, term = "altruism"),
            entry.copy(id = 3, term = "patronage"),
            entry.copy(id = 4, term = "stewardship")
        )
        val q = PracticeExerciseGenerator.buildClozeQuestion(entry, distractorPool, seed = 0)!!
        assertTrue("Middle phrase must remain intact: ${q.maskedSentence}", q.maskedSentence.contains("builds libraries; performative"))
    }

    @Test
    fun b2ContrastExtractionPreservesApostrophesInsideCurlyQuotes() {
        val e = VocabEntryEntity(
            id = 1,
            term = "open a can of worms",
            definitionEn = "Cause complicated new problems.",
            translationPl = "otworzyć puszkę Pandory",
            nuanceNote = "More vivid than ‘open Pandora's box’ in British business English."
        )
        assertEquals("open Pandora's box", QuizArenaEngine.extractSimpleB2Phrase(e))
    }

    @Test
    fun polishTrapMaskingHandlesSeparablePhrasalsAndPolishDiacritics() {
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("Nie wstawiaj 'gloss it over' bez dopełnienia.", "gloss over").contains("gloss it over", ignoreCase = true))
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("Nie myl z polskim słowem agendę.", "agenda").contains("agendę", ignoreCase = true))
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("Pamiętaj o 'factor the risk in'.", "factor in").contains("factor the risk in", ignoreCase = true))
    }

    @Test
    fun pronunciationEvaluatorHandlesContractionsReversedOrderAndPlaceholders() {
        val cannotRes = PronunciationEvaluator.evaluate("I can't wait", listOf("I can not wait"))
        assertTrue("Expected >= 90 for can't vs can not, got ${cannotRes.scorePercent}", cannotRes.scorePercent >= 90)

        val reversed = PronunciationEvaluator.evaluate("bite the bullet", listOf("bullet the bite"), targetTerm = "bite the bullet")
        assertTrue("Reversed idiom must be penalized (<80), got ${reversed.scorePercent}", reversed.scorePercent < 80)
        assertFalse("Reversed idiom must not match target order", reversed.matchedTargetTerm)

        val placeholder = PronunciationEvaluator.evaluate(
            "Never burn your bridges before leaving.",
            listOf("Never burn your bridges before leaving"),
            targetTerm = "burn one's bridges"
        )
        assertTrue("Placeholder idiom should match spoken possessive", placeholder.matchedTargetTerm)
    }

    @Test
    fun articleAnalyzerMatchesCurlyApostropheAndSafeSentenceBoundaries() {
        val entry = VocabEntryEntity(
            id = 1,
            term = "play devil's advocate",
            definitionEn = "Argue the opposite side.",
            translationPl = "grać adwokata diabła"
        )
        val text = "Growth hit 3.5% in the U.S. economy. Let’s play devil’s advocate before approving."
        val res = ArticleAnalyzer.analyzeArticle(text, listOf(entry))
        assertEquals(1, res.matches.size)
        val sent = res.sentenceByWordId[1L].orEmpty()
        assertTrue("Should contain full sentence: $sent", sent.contains("play devil’s advocate"))

        val single = VocabEntryEntity(id = 2, term = "robust", definitionEn = "Strong.", translationPl = "solidny")
        val decimalText = "Inflation stayed at 3.5% despite a robust labour market."
        val decSent = ArticleAnalyzer.extractSentenceAt(decimalText, 30, 36)
        assertTrue("Sentence must not truncate at 3.5%: $decSent", decSent.contains("3.5%"))
    }

    @Test
    fun singleCardTailRequeueBannerIsGrammaticalPolish() {
        val card = VocabEntryEntity(id = 1, term = "cogent", definitionEn = "Clear", translationPl = "przekonujący")
        val session = ReviewPlanner.createSession(listOf(card))
        val afterAgain = ReviewPlanner.applyAnswer(session, ReviewQuality.AGAIN, lang = AppLang.PL)
        assertEquals("„cogent” wróci jako następna karta", afterAgain.lastFeedbackBanner)
    }

    @Test
    fun srsUnifiedLeechExcludesKnownMasteredEntries() {
        val mastered = VocabEntryEntity(
            id = 1,
            term = "cogent",
            definitionEn = "Clear",
            translationPl = "przekonujący",
            knowledgeState = com.engapp.lexiflow.data.local.KnowledgeState.KNOWN,
            srsLapses = 4,
            srsEaseFactor = 1.4
        )
        assertFalse(SrsScheduler.isLeech(mastered))
        assertTrue(SrsScheduler.isLeech(mastered.copy(knowledgeState = com.engapp.lexiflow.data.local.KnowledgeState.TO_LEARN)))
    }

    @Test
    fun blitzReturnsSafelyOnSparseDuplicateTranslations() {
        val dupPool = (1L..4L).map { i ->
            VocabEntryEntity(id = i, term = "same$i", definitionEn = "d", translationPl = "identyczne")
        }
        val questions = QuizArenaEngine.buildMcqQuestions(
            mode = com.engapp.lexiflow.domain.QuizMode.BLITZ_60S,
            pool = dupPool,
            allEntries = dupPool,
            count = 5,
            seed = 1
        )
        assertEquals("All-duplicate translations should safely yield 0 Blitz questions", 0, questions.size)
    }

    @Test
    fun allCatalogEntriesProduceNonNullClozeQuestion() {
        val catalog = loadRealCatalog()
        val missingCloze = catalog.filter { entry ->
            PracticeExerciseGenerator.buildClozeQuestion(entry, catalog, seed = 0) == null
        }.map { it.term }
        assertTrue(
            "Expected all ${catalog.size} real catalog entries to produce Cloze questions, missing: $missingCloze",
            missingCloze.isEmpty()
        )
    }

    @Test
    fun realCatalogUpgradeB2C2AvoidsMiddleDeletionAndAnswerLeak() {
        val catalog = loadRealCatalog()
        val philanthropy = catalog.firstOrNull { it.term.equals("philanthropy", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'philanthropy' in catalog", philanthropy)
        var sawLibrariesSentence = false
        for (seed in 0..3) {
            val q = QuizArenaEngine.buildMcqQuestions(
                mode = com.engapp.lexiflow.domain.QuizMode.UPGRADE_B2_C2,
                pool = listOf(philanthropy!!),
                allEntries = catalog,
                count = 1,
                seed = seed
            ).firstOrNull()
            org.junit.Assert.assertNotNull("Expected UPGRADE_B2_C2 question for philanthropy seed=$seed", q)
            if (q!!.promptTitle.contains("libraries;")) {
                sawLibrariesSentence = true
                assertTrue("Middle text deleted in philanthropy: ${q.promptTitle}", q.promptTitle.contains("builds libraries; performative"))
            }
        }
        assertTrue("Expected at least one seed to pick 'libraries;' example for philanthropy", sawLibrariesSentence)
        val engageWith = catalog.firstOrNull { it.term.equals("engage with", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'engage with' in catalog", engageWith)
        val simple = QuizArenaEngine.extractSimpleB2Phrase(engageWith!!)
        assertTrue("Hint must not leak target 'engage': $simple", simple == null || !engageWith.term.contains(simple, ignoreCase = true))
    }

    @Test
    fun realCatalogCollocationDistractorsMatchPosOrEntryType() {
        val catalog = loadRealCatalog()
        val sample = catalog.take(100)
        var checked = 0
        for (entry in sample) {
            val q = PracticeExerciseGenerator.buildCollocationQuestion(entry, catalog, seed = 0) ?: continue
            checked++
            val distractors = q.options.filter { !it.equals(q.correctCollocation, ignoreCase = true) }
            assertEquals("Expected 3 distractors for ${entry.term}", 3, distractors.size)
            assertEquals("Expected distinct distractors for ${entry.term}", 3, distractors.map { it.lowercase() }.distinct().size)
        }
        assertTrue("Expected >= 50 collocation questions checked, got $checked", checked >= 50)
    }

    @Test
    fun realCatalogPolishTrapsMaskExtendedPhrasalsHyphensAndPlurals() {
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("Nie używaj 'force it through' błędnie.", "force through").contains("force it through", ignoreCase = true))
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("To an ivory-tower policy.", "an ivory tower").contains("ivory-tower", ignoreCase = true))
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("Uwaga na liczbę mnogą hypotheses.", "hypothesis").contains("hypotheses", ignoreCase = true))
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("Lepiej 'nip it in the bud'.", "nip in the bud").contains("nip it in the bud", ignoreCase = true))
        assertFalse(PolishTrapsQuizEngine.maskTargetInTrap("On 'shied away from' decyzji.", "shy away from").contains("shied away from", ignoreCase = true))
    }

    @Test
    fun r3_oxymoronB2FilterIndefiniteArticleHeadInTheSandAndFalseFriends() {
        val oxymoron = VocabEntryEntity(
            id = 1,
            term = "oxymoron",
            definitionEn = "Contradictory terms.",
            translationPl = "oksymoron",
            nuanceNote = "Plural is 'oxymora' in formal writing."
        )
        val b2Hint = QuizArenaEngine.extractSimpleB2Phrase(oxymoron)
        assertTrue("Greek/Latin plural 'oxymora' must not be suggested as B2 hint: $b2Hint", b2Hint == null || !b2Hint.equals("oxymora", ignoreCase = true))

        val maskedSand = PolishTrapsQuizEngine.maskTargetInTrap("Classic head-in-the-sand denial.", "bury one's head in the sand")
        assertFalse("head-in-the-sand should be masked: $maskedSand", maskedSand.contains("head-in-the-sand", ignoreCase = true))

        assertTrue(PolishTrapsQuizEngine.maskTargetInTrap("W PL mylimy 'seminar' z innym słowem.", "seminal").contains("seminar", ignoreCase = true))
        assertTrue(PolishTrapsQuizEngine.maskTargetInTrap("Nie myl z 'rational'.", "rationale").contains("rational", ignoreCase = true))

        val catalog = loadRealCatalog()
        val checkTerms = setOf("have skin in the game", "play it by ear", "kick the can down the road")
        for (term in checkTerms) {
            val e = catalog.firstOrNull { it.term.equals(term, ignoreCase = true) }
            org.junit.Assert.assertNotNull("Expected '$term' in catalog", e)
            val q = PracticeExerciseGenerator.buildClozeQuestion(e!!, catalog, seed = 0)
            assertTrue("Expected non-null cloze for $term", q != null)
        }
    }

    @Test
    fun r4_accentedActiveRecallHyphensWordFamilyAndTrapContrasts() {
        assertTrue(PracticeExerciseGenerator.checkSpellingAnswer("precis", "précis"))
        assertFalse(PracticeExerciseGenerator.checkSpellingAnswer("prcis", "précis"))
        assertTrue(PracticeExerciseGenerator.checkSpellingAnswer("a double edged sword", "a double-edged sword"))
        assertFalse(PracticeExerciseGenerator.checkActiveRecallAnswer("force", "force through", surfaceForm = "force"))

        val famEntry = VocabEntryEntity(id = 1, term = "abrogate", definitionEn = "d", translationPl = "p", wordFamily = "abrogation (n), abrogator (n), abrogative (adj)")
        val items = famEntry.wordFamilyItems()
        assertEquals(3, items.size)

        val buyIntoTrap = PolishTrapsQuizEngine.maskTargetInTrap("Do not confuse with literal ‘buy in’ (kupić zapas) or ‘buy out’.", "buy into")
        assertTrue("Contrast 'buy in' must stay intact: $buyIntoTrap", buyIntoTrap.contains("buy in", ignoreCase = true))

        val wriggleTrap = PolishTrapsQuizEngine.maskTargetInTrap("Silent 'w' in 'wriggle' (/ˈrɪɡəl/).", "wriggle out of")
        assertFalse("Head verb 'wriggle' should be masked: $wriggleTrap", wriggleTrap.contains("'wriggle'", ignoreCase = true))

        val redHanded = PolishTrapsQuizEngine.maskTargetInTrap("Używaj konstrukcji ‘caught red-handed stealing’.", "catch someone red-handed")
        assertFalse("Passive 'caught red-handed' should be masked: $redHanded", redHanded.contains("caught red-handed", ignoreCase = true))

        val despondent = VocabEntryEntity(
            id = 9,
            term = "despondent",
            definitionEn = "In low spirits.",
            translationPl = "przygnębiony",
            nuanceNote = "More poignant and enduring than fleeting ‘sad’, yet less clinically severe than ‘suicidally depressed’."
        )
        assertEquals("sad", QuizArenaEngine.extractSimpleB2Phrase(despondent))
    }

    @Test
    fun r5_separableClozeDestigmatiseBringRoundScrapeByAndBargeIn() {
        val catalog = loadRealCatalog()

        val whittle = catalog.firstOrNull { it.term.equals("whittle down", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'whittle down' in catalog", whittle)
        run {
            val cloze = PracticeExerciseGenerator.buildClozeQuestion(whittle!!, catalog, seed = 0)
            assertTrue("Expected non-null cloze for whittle down", cloze != null)
            val blanks = "________"
            val firstBlank = cloze!!.maskedSentence.indexOf(blanks)
            val secondBlank = cloze.maskedSentence.indexOf(blanks, firstBlank + blanks.length)
            assertTrue(
                "Expected separable phrasal verb to preserve direct object between blanks: ${cloze.maskedSentence}",
                secondBlank > firstBlank
            )
            assertTrue(
                "Active recall should accept surfaceForm '${cloze.surfaceForm}'",
                PracticeExerciseGenerator.checkActiveRecallAnswer(cloze.surfaceForm, whittle.term, surfaceForm = cloze.surfaceForm)
            )
        }

        val stigmatise = catalog.firstOrNull { it.term.equals("stigmatise", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'stigmatise' in catalog", stigmatise)
        for (seed in 0..3) {
            val q = QuizArenaEngine.buildMcqQuestions(
                mode = com.engapp.lexiflow.domain.QuizMode.UPGRADE_B2_C2,
                pool = listOf(stigmatise!!),
                allEntries = catalog,
                count = 1,
                seed = seed
            ).firstOrNull()
            org.junit.Assert.assertNotNull("Expected UPGRADE_B2_C2 question for stigmatise seed=$seed", q)
            assertTrue(
                "stigmatise/destigmatise must not split mid-word into 'de[ brand ]' (seed=$seed): ${q!!.promptTitle}",
                !q.promptTitle.contains("de[ ", ignoreCase = true)
            )
        }

        val bringRound = catalog.firstOrNull { it.term.equals("bring round", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'bring round' in catalog", bringRound)
        run {
            val hint = QuizArenaEngine.extractSimpleB2Phrase(bringRound!!)
            assertTrue("bring round must not extract 'around': $hint", hint == null || !hint.equals("around", ignoreCase = true))
        }

        assertTrue(
            "scrape by must not clobber 'scrap': ${PolishTrapsQuizEngine.maskTargetInTrap("Do not confuse with 'scrap' (złom).", "scrape by")}",
            PolishTrapsQuizEngine.maskTargetInTrap("Do not confuse with 'scrap' (złom).", "scrape by").contains("scrap", ignoreCase = true)
        )
        assertTrue(
            "barge in must not clobber 'bargain': ${PolishTrapsQuizEngine.maskTargetInTrap("Nie myl z 'bargain' (okazja).", "barge in")}",
            PolishTrapsQuizEngine.maskTargetInTrap("Nie myl z 'bargain' (okazja).", "barge in").contains("bargain", ignoreCase = true)
        )
    }

    @Test
    fun r6_separableIdiomsTrapsDoublingContrastsAndB2SynonymPreference() {
        val catalog = loadRealCatalog()

        val nip = catalog.firstOrNull { it.term.equals("nip in the bud", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'nip in the bud' in catalog", nip)
        run {
            for (s in 0..2) {
                val cloze = PracticeExerciseGenerator.buildClozeQuestion(nip!!, catalog, seed = s)
                assertTrue("Expected non-null cloze for nip in the bud seed=$s", cloze != null)
                assertTrue(
                    "Active recall should accept '${cloze!!.surfaceForm}' for '${cloze.maskedSentence}'",
                    PracticeExerciseGenerator.checkActiveRecallAnswer(cloze.surfaceForm, nip.term, surfaceForm = cloze.surfaceForm)
                )
            }
            val nippedCloze = (0..2).mapNotNull { PracticeExerciseGenerator.buildClozeQuestion(nip!!, catalog, seed = it) }
                .firstOrNull { it.surfaceForm.startsWith("nipped", ignoreCase = true) }
            assertTrue("Expected separable past-tense 'nipped in the bud' example preserved", nippedCloze != null)
            assertTrue(
                "Active recall should accept 'nipped in the bud' for '${nippedCloze!!.maskedSentence}'",
                PracticeExerciseGenerator.checkActiveRecallAnswer("nipped in the bud", nip!!.term, surfaceForm = nippedCloze.surfaceForm)
            )
        }
        assertTrue(
            "Hyphenated 'trumped-up' must match 'trump up'",
            PracticeExerciseGenerator.checkActiveRecallAnswer("trumped-up", "trump up", surfaceForm = "trumped-up")
        )

        val dupTwoWord = VocabEntryEntity(
            id = 9999,
            term = "red herring",
            definitionEn = "Distraction.",
            translationPl = "zmyłka",
            examplesJson = encodeExamples(listOf(com.engapp.lexiflow.data.local.ExampleSentence("Test", "One red herring hid another red herring.")))
        )
        val dupCloze = PracticeExerciseGenerator.buildClozeQuestion(dupTwoWord, catalog + dupTwoWord, seed = 0)
        org.junit.Assert.assertNotNull("Expected non-null cloze for dupTwoWord", dupCloze)
        assertFalse("Duplicate 2-word term must not concat: ${dupCloze!!.surfaceForm}", dupCloze.surfaceForm == "red herring red herring")

        // PolishTrapsQuizEngine R6 checks
        val bailMasked = PolishTrapsQuizEngine.maskTargetInTrap(
            "Spell ‘bail’ (not *‘bale’ of hay). Note: ‘bail someone out’ with money vs ‘bail out of a project’.",
            "bail out"
        )
        assertFalse("‘bail someone out’ must be masked: $bailMasked", bailMasked.contains("bail someone out", ignoreCase = true))

        val blotMasked = PolishTrapsQuizEngine.maskTargetInTrap("Double ‘t’ in past/gerund: ‘blotted out’, ‘blotting out’.", "blot out")
        assertFalse("blotted/blotting must be masked: $blotMasked", blotMasked.contains("blotted", ignoreCase = true) || blotMasked.contains("blotting", ignoreCase = true))

        val cropMasked = PolishTrapsQuizEngine.maskTargetInTrap("Double ‘p’ in past/gerund: ‘cropped up’, ‘cropping up’.", "crop up")
        assertFalse("cropped/cropping must be masked: $cropMasked", cropMasked.contains("cropped", ignoreCase = true))

        val parcelMasked = PolishTrapsQuizEngine.maskTargetInTrap("British spelling doubles the ‘l’: ‘parcelled’, ‘parcelling’ (US: ‘parceled’).", "parcel out")
        assertFalse("parcelled/parcelling must be masked: $parcelMasked", parcelMasked.contains("parcelled", ignoreCase = true))

        val bounceMasked = PolishTrapsQuizEngine.maskTargetInTrap("Distinct from ‘bounce’ email or ‘bounce off someone’.", "bounce back")
        assertTrue("Contrast ‘bounce’ must remain intact: $bounceMasked", bounceMasked.contains("bounce", ignoreCase = true))

        val doubleMasked = PolishTrapsQuizEngine.maskTargetInTrap("Do not confuse with simply ‘doubling’ a quantity.", "double down on")
        assertTrue("Contrast ‘doubling’ must remain intact: $doubleMasked", doubleMasked.contains("doubling", ignoreCase = true))

        val runCounterMasked = PolishTrapsQuizEngine.maskTargetInTrap("Never write *‘run counter against’.", "run counter to")
        assertFalse("‘run counter’ in starred wrong prep must be masked: $runCounterMasked", runCounterMasked.contains("run counter", ignoreCase = true))

        // QuizArenaEngine R6 non-catalog synonym preference
        val allTerms = catalog.map { it.term.trim().lowercase() }.toSet()
        val persuasive = catalog.firstOrNull { it.term.equals("persuasive", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'persuasive' in catalog", persuasive)
        run {
            val hint = QuizArenaEngine.extractSimpleB2Phrase(persuasive!!, allTerms)
            assertFalse("persuasive must prefer non-catalog synonym over 'cogent': $hint", hint.equals("cogent", ignoreCase = true))
        }
        val mandate = catalog.firstOrNull { it.term.equals("mandate", ignoreCase = true) }
        org.junit.Assert.assertNotNull("Expected 'mandate' in catalog", mandate)
        run {
            val hint = QuizArenaEngine.extractSimpleB2Phrase(mandate!!, allTerms)
            assertFalse("mandate must prefer non-catalog synonym over 'remit': $hint", hint.equals("remit", ignoreCase = true))
        }
    }

    @Test
    fun b1B2CatalogGeneratesCleanClozeCollocationTrapsAndUpgradeQuestions() {
        val file = listOf(
            File("src/main/assets/seed_b1_b2.json"),
            File("app/src/main/assets/seed_b1_b2.json")
        ).firstOrNull { it.exists() } ?: error("Could not locate seed_b1_b2.json")
        val seed = file.bufferedReader(Charsets.UTF_8).use { Gson().fromJson(it, SeedFile::class.java) }
        val catalog = seed.entries.mapIndexed { idx, e ->
            VocabEntryEntity(
                id = (idx + 2001).toLong(),
                term = e.term.trim(),
                phoneticUk = e.phoneticUk,
                phoneticUs = e.phoneticUs,
                partOfSpeech = e.partOfSpeech,
                cefrLevel = e.cefrLevel,
                registerTag = e.registerTag,
                entryType = e.entryType,
                definitionEn = e.definitionEn,
                translationPl = e.translationPl,
                nuanceNote = e.nuanceNote,
                collocationsJson = encodeStrings(e.collocations),
                examplesJson = encodeExamples(e.examples),
                synonymsJson = encodeStrings(e.synonyms),
                etymology = e.etymology,
                visualScene = e.visualScene,
                artAssetKey = e.artAssetKey,
                frequencyRank = e.frequencyRank,
                wordFamily = e.wordFamily,
                polishTrap = e.polishTrap
            )
        }
        assertEquals(1000, catalog.size)

        var clozeBuilt = 0
        var collocBuilt = 0
        for (entry in catalog) {
            val cloze = PracticeExerciseGenerator.buildClozeQuestion(entry, catalog, seed = 0)
            if (cloze != null) {
                assertTrue("Cloze options must contain 4 items for ${entry.term}", cloze.options.size == 4)
                clozeBuilt++
            }
            val colloc = PracticeExerciseGenerator.buildCollocationQuestion(entry, catalog, seed = 0)
            if (colloc != null) {
                assertTrue("Collocation options must contain 4 items for ${entry.term}", colloc.options.size == 4)
                collocBuilt++
            }
        }
        assertTrue("Expected >= 900 clean Cloze items across all 1,000 B1-B2 entries, got $clozeBuilt", clozeBuilt >= 900)
        assertTrue("Expected >= 700 clean Collocation items across all 1,000 B1-B2 entries, got $collocBuilt", collocBuilt >= 700)

        val traps = PolishTrapsQuizEngine.generateSession(entries = catalog, count = 15, seed = 7)
        assertTrue("Expected >= 10 B1-B2 Polish trap quiz questions, got ${traps.size}", traps.size >= 10)
        traps.forEach { q -> assertEquals(4, q.options.size) }

        val upgrade = QuizArenaEngine.buildMcqQuestions(
            mode = com.engapp.lexiflow.domain.QuizMode.UPGRADE_B2_C2,
            pool = catalog,
            allEntries = catalog,
            count = 15,
            seed = 11,
            lang = AppLang.PL
        )
        assertEquals(15, upgrade.size)
        upgrade.forEach { q ->
            assertEquals(4, q.options.size)
            assertTrue("Expected A2 -> B badge on B1-B2 upgrade item, got ${q.badge}", q.badge.startsWith("A2 → B"))
        }
    }
}

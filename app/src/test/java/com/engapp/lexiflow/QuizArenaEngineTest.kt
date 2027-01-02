package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.TrackWordCrossRef
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.domain.QuizArenaEngine
import com.engapp.lexiflow.domain.QuizMode
import com.engapp.lexiflow.domain.QuizScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizArenaEngineTest {

    private fun makeEntry(
        id: Long,
        term: String,
        pl: String,
        level: String = "C1",
        state: String = KnowledgeState.UNSEEN,
        artKey: String = "",
        type: String = EntryType.WORD,
        syns: List<String> = listOf("synA$id", "synB$id"),
        collocs: List<String> = listOf("strong $term", "clear $term")
    ) = VocabEntryEntity(
        id = id,
        term = term,
        phoneticUk = "/$term/",
        cefrLevel = level,
        registerTag = "Formal",
        entryType = type,
        definitionEn = "Meaning of $term",
        translationPl = pl,
        knowledgeState = state,
        artAssetKey = artKey,
        synonymsJson = encodeStrings(syns),
        collocationsJson = encodeStrings(collocs),
        examplesJson = encodeExamples(listOf(ExampleSentence("News", "The report highlighted $term clearly.")))
    )

    private val samplePool = (1L..16L).map { i ->
        makeEntry(
            id = i,
            term = "word$i",
            pl = "znaczenie$i",
            level = if (i % 2 == 0L) "C2" else "C1",
            state = if (i <= 5L) KnowledgeState.TO_LEARN else KnowledgeState.UNSEEN,
            artKey = if (i <= 6L) "art_word$i" else ""
        )
    }

    @Test
    fun filterPoolRespectsScopesAndFallsBackOnSmallPool() {
        val c2 = QuizArenaEngine.filterPool(samplePool, QuizScope.C2_ONLY)
        assertTrue(c2.all { it.cefrLevel.contains("C2") })
        assertEquals(8, c2.size)

        val unique = QuizArenaEngine.filterPool(samplePool, QuizScope.UNIQUE_ART)
        assertEquals(6, unique.size)

        val refs = listOf(TrackWordCrossRef("t1", 1L), TrackWordCrossRef("t1", 2L))
        // Only 2 entries match -> safely falls back to full samplePool
        val fallback = QuizArenaEngine.filterPool(samplePool, QuizScope.PRIORITY_TRACKS, listOf("t1"), refs)
        assertEquals(samplePool.size, fallback.size)
    }

    @Test
    fun allMcqModesProduceFourDistinctOptionsContainingAnswer() {
        listOf(
            QuizMode.BLITZ_60S,
            QuizMode.VISUAL_3D,
            QuizMode.SYNONYMS_REGISTER,
            QuizMode.CPE_USE_OF_ENGLISH,
            QuizMode.UPGRADE_B2_C2
        ).forEach { mode ->
            val questions = QuizArenaEngine.buildMcqQuestions(mode, samplePool, samplePool, count = 8, seed = 99)
            assertEquals("Expected 8 questions for ${mode.name}", 8, questions.size)
            questions.forEach { q ->
                assertEquals(4, q.options.size)
                assertEquals(4, q.options.map { it.lowercase() }.toSet().size)
                assertTrue(q.correctOption in q.options)
            }
            if (mode == QuizMode.VISUAL_3D) {
                assertTrue(questions.all { it.showImage })
            }
        }
    }

    @Test
    fun buildMatchPairsRoundsProducesUniqueRoundsOfFive() {
        val rounds = QuizArenaEngine.buildMatchPairsRounds(samplePool, samplePool, rounds = 3, pairsPerRound = 5, seed = 7)
        assertEquals(3, rounds.size)
        val allIds = rounds.flatMap { r -> r.pairs.map { it.wordId } }
        assertEquals(15, allIds.toSet().size)
        rounds.forEach { r ->
            assertEquals(5, r.pairs.size)
            assertEquals(5, r.shuffledTerms.size)
            assertEquals(5, r.shuffledTranslations.size)
        }
    }

    @Test
    fun upgradeB2C2ExtractsContrastAndMasksTargetWithoutLeakage() {
        val withNuance = makeEntry(
            id = 100,
            term = "ubiquitous",
            pl = "wszechobecny",
            level = "C1"
        ).copy(
            nuanceNote = "Stronger and more elevated than 'common'; implies being unavoidable.",
            examplesJson = encodeExamples(listOf(ExampleSentence("Tech", "Smartphones are now ubiquitous across schools.")))
        )
        assertEquals("common", QuizArenaEngine.extractSimpleB2Phrase(withNuance))

        val fallbackOnly = makeEntry(
            id = 101,
            term = "ephemeral",
            pl = "ulotny",
            level = "C2",
            syns = listOf("fleeting", "brief", "short-lived")
        ).copy(nuanceNote = "")
        assertEquals("brief", QuizArenaEngine.extractSimpleB2Phrase(fallbackOnly))

        val questions = QuizArenaEngine.buildMcqQuestions(
            QuizMode.UPGRADE_B2_C2,
            listOf(withNuance) + samplePool,
            listOf(withNuance) + samplePool,
            count = 4,
            seed = 7
        )
        val nuanceQ = questions.first { it.entry.term == "ubiquitous" }
        assertTrue(nuanceQ.promptTitle.contains("[ common ]"))
        assertTrue(!nuanceQ.promptTitle.contains("ubiquitous", ignoreCase = true))
        assertEquals("ubiquitous", nuanceQ.correctOption)
        assertEquals(4, nuanceQ.options.size)
        assertTrue(nuanceQ.explanationPl.contains("Stronger and more elevated"))
    }

    @Test
    fun calculatePointsAndSettingsBestScoreHelperWork() {
        assertEquals(0, QuizArenaEngine.calculatePoints(0, 0, QuizMode.BLITZ_60S))
        assertEquals(125, QuizArenaEngine.calculatePoints(10, 5, QuizMode.BLITZ_60S))
        assertEquals(145, QuizArenaEngine.calculatePoints(10, 5, QuizMode.CPE_USE_OF_ENGLISH))
        assertEquals(145, QuizArenaEngine.calculatePoints(10, 5, QuizMode.UPGRADE_B2_C2))

        val s = AppSettings(quizBestScoresJson = """{"BLITZ_60S":14,"MATCH_PAIRS":15}""")
        assertEquals(14, s.bestScoreFor("BLITZ_60S"))
        assertEquals(15, s.bestScoreFor("MATCH_PAIRS"))
        assertEquals(0, s.bestScoreFor("UNKNOWN"))
    }

    @Test
    fun dailyChallengeProducesFiveDistinctQuestionsWithBonusBase() {
        val daily = QuizArenaEngine.buildDailyChallengeQuestions(samplePool, samplePool, daySeed = 20050)
        assertEquals(5, daily.size)
        assertEquals(5, daily.map { it.entry.id }.toSet().size)
        daily.forEach { q ->
            assertEquals(4, q.options.size)
            assertTrue(q.correctOption in q.options)
        }
        assertEquals(15 * 5 + 5 * 5, QuizArenaEngine.calculatePoints(5, 5, QuizMode.DAILY_CHALLENGE))
    }

    @Test
    fun dailyChallengeDoesNotDuplicateOnFourItemPoolAndUpgradeAvoidsPolishLeak() {
        val four = samplePool.take(4)
        val daily = QuizArenaEngine.buildDailyChallengeQuestions(four, four, daySeed = 123)
        assertEquals(4, daily.size)
        assertEquals(4, daily.map { it.entry.id }.toSet().size)

        val noSyn = four.map { it.copy(synonymsJson = "[]", nuanceNote = "") }
        val upgrade = QuizArenaEngine.buildMcqQuestions(QuizMode.UPGRADE_B2_C2, noSyn, noSyn, count = 4, seed = 5)
        upgrade.forEach { q ->
            assertTrue(!q.promptTitle.contains("proste słowo", ignoreCase = true))
        }
    }

    @Test
    fun r7_nonObjectMiddleIdiomSeparationAndSynonymStemFilter() {
        val causation = makeEntry(
            id = 201,
            term = "causation",
            pl = "przyczynowość",
            level = "C1",
            syns = listOf("causality", "origin")
        ).copy(nuanceNote = "")
        assertEquals("origin", QuizArenaEngine.extractSimpleB2Phrase(causation))

        val seeThrough = makeEntry(
            id = 202,
            term = "see through",
            pl = "przejrzeć",
            level = "C1",
            type = EntryType.PHRASAL_VERB,
            syns = listOf("detect")
        ).copy(
            nuanceNote = "Stronger than 'detect'.",
            examplesJson = encodeExamples(listOf(ExampleSentence("Daily", "I can see right through your bluff.")))
        )
        val ploughThrough = makeEntry(
            id = 203,
            term = "plough through",
            pl = "przedrzeć się przez",
            level = "C1",
            type = EntryType.PHRASAL_VERB,
            syns = listOf("finish")
        ).copy(
            nuanceNote = "More forceful than 'finish'.",
            examplesJson = encodeExamples(listOf(ExampleSentence("Work", "They plough straight through the backlog.")))
        )
        val nipInBud = makeEntry(
            id = 204,
            term = "nip in the bud",
            pl = "zdusić w zarodku",
            level = "C1",
            type = EntryType.IDIOM,
            syns = listOf("stop")
        ).copy(
            nuanceNote = "Stronger than 'stop'.",
            examplesJson = encodeExamples(listOf(ExampleSentence("Work", "Managers nip passive aggression in the bud.")))
        )
        val blindEye = makeEntry(
            id = 205,
            term = "turn a blind eye",
            pl = "przymykać oko",
            level = "C1",
            type = EntryType.IDIOM,
            syns = listOf("ignore")
        ).copy(
            nuanceNote = "More idiomatic than 'ignore'.",
            examplesJson = encodeExamples(listOf(ExampleSentence("Work", "They turned a blind eye to it.")))
        )
        val pool = listOf(seeThrough, ploughThrough, nipInBud, blindEye) + samplePool
        val qs = QuizArenaEngine.buildMcqQuestions(QuizMode.UPGRADE_B2_C2, pool, pool, count = pool.size, seed = 3)
        val seeQ = qs.first { it.entry.term == "see through" }
        assertTrue("Must not reorder 'right': ${seeQ.promptTitle}", seeQ.promptTitle.contains("________ right ________"))
        val ploughQ = qs.first { it.entry.term == "plough through" }
        assertTrue("Must not reorder 'straight': ${ploughQ.promptTitle}", ploughQ.promptTitle.contains("________ straight ________"))
        val nipQ = qs.first { it.entry.term == "nip in the bud" }
        assertTrue("Must preserve direct object in idiom: ${nipQ.promptTitle}", nipQ.promptTitle.contains("________ passive aggression ________"))
        val eyeQ = qs.first { it.entry.term == "turn a blind eye" }
        assertFalse("Must not split bare article 'a' in idiom: ${eyeQ.promptTitle}", eyeQ.promptTitle.contains("________ a ________"))
    }

    @Test
    fun b1B2ScopesAndUpgradeLabelsAdaptByLevelBand() {
        val bPool = listOf(
            makeEntry(id = 301, term = "exhausted", pl = "wyczerpany", level = "B2", syns = listOf("tired")).copy(
                nuanceNote = "More natural than 'very tired'.",
                examplesJson = encodeExamples(listOf(ExampleSentence("Daily", "I was exhausted after the hike.")))
            ),
            makeEntry(id = 302, term = "commute", pl = "dojeżdżać", level = "B1", syns = listOf("travel")),
            makeEntry(id = 303, term = "reliable", pl = "niezawodny", level = "B1", syns = listOf("dependable")),
            makeEntry(id = 304, term = "bargain", pl = "okazja", level = "B1", syns = listOf("deal")),
            makeEntry(id = 305, term = "postpone", pl = "przełożyć", level = "B2", syns = listOf("delay")),
            makeEntry(id = 306, term = "eventually", pl = "w końcu", level = "B2", syns = listOf("finally")),
            makeEntry(id = 307, term = "sensible", pl = "rozsądny", level = "B2", syns = listOf("practical")),
            makeEntry(id = 308, term = "cheerful", pl = "pogodny", level = "B1", syns = listOf("happy"))
        )
        assertEquals(4, com.engapp.lexiflow.domain.QuizArenaEngine.filterPool(bPool, com.engapp.lexiflow.domain.QuizScope.B1_ONLY).size)
        assertEquals(4, com.engapp.lexiflow.domain.QuizArenaEngine.filterPool(bPool, com.engapp.lexiflow.domain.QuizScope.B2_ONLY).size)
        assertEquals(
            "Upgrade A2 → B2",
            QuizMode.UPGRADE_B2_C2.title(com.engapp.lexiflow.ui.i18n.AppLang.PL, com.engapp.lexiflow.data.local.LevelBand.B1_B2)
        )
        val qs = QuizArenaEngine.buildMcqQuestions(QuizMode.UPGRADE_B2_C2, bPool, bPool, count = 4, seed = 7)
        assertTrue(qs.all { it.badge.startsWith("A2 → B") })
    }

    @Test
    fun r8_apostrophePolishAndEllipsisNuanceGuardsAndNoTargetLeak() {
        val takeTime = makeEntry(id = 401, term = "take your time", pl = "nie śpiesz się", level = "B1", syns = listOf("go slowly")).copy(
            nuanceNote = "More polite than 'don't hurry' in British cafés."
        )
        assertEquals("don't hurry", QuizArenaEngine.extractSimpleB2Phrase(takeTime))

        val interview = makeEntry(id = 402, term = "interview", pl = "rozmowa", level = "B1", syns = listOf("meeting")).copy(
            nuanceNote = "Wider than Polish 'interwencja / wywiad'."
        )
        assertEquals("meeting", QuizArenaEngine.extractSimpleB2Phrase(interview))

        val unlessEntry = makeEntry(id = 403, term = "unless", pl = "chyba że", level = "B1", syns = listOf("except when")).copy(
            nuanceNote = "More concise than 'if ... not'."
        )
        assertEquals("except when", QuizArenaEngine.extractSimpleB2Phrase(unlessEntry))

        // Daily challenge with 5+ B1-B2 pool must NEVER leak C1-C2 entries from allEntries
        val bOnly = (1..8).map { idx ->
            makeEntry(id = 500L + idx, term = "bword$idx", pl = "znaczenie$idx", level = "B1", syns = listOf("alt$idx")).copy(
                polishTrap = "Trap $idx",
                examplesJson = encodeExamples(listOf(ExampleSentence("Daily", "Using bword$idx naturally.")))
            )
        }
        val cOnly = (1..8).map { idx ->
            makeEntry(id = 600L + idx, term = "cword$idx", pl = "cmeaning$idx", level = "C2", syns = listOf("calt$idx")).copy(
                polishTrap = "CTrap $idx",
                artAssetKey = "art_cword$idx",
                examplesJson = encodeExamples(listOf(ExampleSentence("Essay", "Using cword$idx sharply.")))
            )
        }
        val daily = QuizArenaEngine.buildDailyChallengeQuestions(pool = bOnly, allEntries = bOnly + cOnly, daySeed = 777)
        assertEquals(5, daily.size)
        assertTrue("Daily challenge must stay inside B1-B2 pool", daily.all { it.entry.cefrLevel == "B1" })
    }

    @Test
    fun r9_nuancePrefixFixWholeWordSynonymsAndVisualMetaphorFallback() {
        val advice = makeEntry(id = 701, term = "advice", pl = "rada", level = "B1", syns = listOf("guidance")).copy(
            nuanceNote = "More formal than 'tip' when writing emails."
        )
        assertEquals("tip", QuizArenaEngine.extractSimpleB2Phrase(advice))

        val platform = makeEntry(id = 702, term = "platform", pl = "peron", level = "B1", syns = listOf("dock")).copy(
            nuanceNote = "Use 'on platform 3' rather than 'at track 3' in the UK."
        )
        assertEquals("dock", QuizArenaEngine.extractSimpleB2Phrase(platform))

        val generation = makeEntry(id = 703, term = "generation", pl = "pokolenie", level = "B1", syns = listOf("era")).copy(
            nuanceNote = ""
        )
        assertEquals("era", QuizArenaEngine.extractSimpleB2Phrase(generation))

        val metaphorPool = (1..5).map { idx ->
            makeEntry(id = 800L + idx, term = "scene$idx", pl = "scena$idx", level = "B1").copy(
                visualScene = "scene_$idx",
                visualMetaphor = "Metaphor clue $idx"
            )
        }
        val visQ = QuizArenaEngine.buildMcqQuestions(QuizMode.VISUAL_3D, metaphorPool, metaphorPool, count = 1, seed = 9).first()
        assertTrue(
            "Entries without bespoke art must display visualMetaphor in promptSubtitle: ${visQ.promptSubtitle}",
            visQ.promptSubtitle.startsWith("Metaphor clue ")
        )
    }

    @Test
    fun quizScopeForBandMatchesActiveLevelBand() {
        val b12 = QuizScope.forBand(com.engapp.lexiflow.data.local.LevelBand.B1_B2)
        val c12 = QuizScope.forBand(com.engapp.lexiflow.data.local.LevelBand.C1_C2)
        val all = QuizScope.forBand(com.engapp.lexiflow.data.local.LevelBand.ALL)

        assertTrue(QuizScope.B1_ONLY in b12 && QuizScope.B2_ONLY in b12)
        assertFalse(QuizScope.C1_ONLY in b12 || QuizScope.C2_ONLY in b12)
        assertTrue(QuizScope.C1_ONLY in c12 && QuizScope.C2_ONLY in c12)
        assertFalse(QuizScope.B1_ONLY in c12 || QuizScope.B2_ONLY in c12)
        assertEquals(QuizScope.entries, all)
    }

    @Test
    fun visual3dMasksVerbatimTargetTermInMetaphor() {
        val masked = QuizArenaEngine.maskTargetInMetaphor("A flour-dusted recipe card pinned on the wall.", "recipe")
        assertFalse("Metaphor clue must not leak 'recipe': $masked", masked.contains("recipe", ignoreCase = true))
        assertTrue("Expected blank placeholder in masked metaphor: $masked", masked.contains("________"))

        val pool = listOf(
            makeEntry(id = 901, term = "recipe", pl = "przepis", level = "B1").copy(visualMetaphor = "A flour-dusted recipe card on a table."),
            makeEntry(id = 902, term = "platform", pl = "peron", level = "B1").copy(visualMetaphor = "A crowded platform under a station clock."),
            makeEntry(id = 903, term = "ferry", pl = "prom", level = "B1").copy(visualMetaphor = "A white ferry crossing calm water."),
            makeEntry(id = 904, term = "gallery", pl = "galeria", level = "B1").copy(visualMetaphor = "A sunlit gallery with framed paintings.")
        )
        val qs = QuizArenaEngine.buildMcqQuestions(QuizMode.VISUAL_3D, pool, pool, count = 4, seed = 7)
        qs.forEach { q ->
            assertFalse(
                "VISUAL_3D promptSubtitle leaked '${q.entry.term}': ${q.promptSubtitle}",
                Regex("(?i)\\b${Regex.escape(q.entry.term)}\\b").containsMatchIn(q.promptSubtitle)
            )
        }
    }

    @Test
    fun maskTargetInMetaphorProtectsStopwordsAndMasksIdiomKeywords() {
        val phrasalMasked = QuizArenaEngine.maskTargetInMetaphor("A calendar pushed off until next week.", "put off")
        assertTrue("Short preposition 'off' must NOT be blanked: $phrasalMasked", phrasalMasked.contains("off"))
        assertFalse("Expected no blank placeholder for lone preposition: $phrasalMasked", phrasalMasked.contains("________"))

        val giveInMasked = QuizArenaEngine.maskTargetInMetaphor("A climber resting in a quiet hut.", "give in")
        assertTrue("Stopword 'in' must NOT be blanked: $giveInMasked", giveInMasked.contains(" in "))

        val idiomMasked = QuizArenaEngine.maskTargetInMetaphor("A lamp glowing through the midnight fog.", "burn the midnight oil")
        assertFalse("Idiom keyword 'midnight' should be masked: $idiomMasked", idiomMasked.contains("midnight", ignoreCase = true))
        assertTrue("Expected blank placeholder for idiom keyword: $idiomMasked", idiomMasked.contains("________"))
    }

    @Test
    fun synonymsRegisterProducesUniqueQuestionsAndSmallPoolDailyChallengeIsSafe() {
        val qs = QuizArenaEngine.buildMcqQuestions(QuizMode.SYNONYMS_REGISTER, samplePool, samplePool, count = 10, seed = 42)
        assertEquals(10, qs.size)
        assertEquals(10, qs.map { it.entry.id }.toSet().size)
        qs.forEach { q ->
            assertEquals(4, q.options.size)
            assertEquals(4, q.options.map { it.lowercase() }.toSet().size)
            assertTrue(q.correctOption in q.options)
        }

        val smallPool = samplePool.take(6)
        val daily = QuizArenaEngine.buildDailyChallengeQuestions(smallPool, allEntries = smallPool, daySeed = 13)
        assertTrue("Daily challenge on small pool should return items", daily.isNotEmpty())
        assertEquals(daily.size, daily.map { it.entry.id }.toSet().size)
        daily.forEach { q ->
            assertEquals(4, q.options.size)
            assertTrue(q.correctOption in q.options)
        }
    }

    @Test
    fun synonymsRegisterFallbackExcludesPoolIdsAndAvoidsDuplicates() {
        val partialPool = samplePool.take(9)
        val qs = QuizArenaEngine.buildMcqQuestions(QuizMode.SYNONYMS_REGISTER, partialPool, samplePool, count = 10, seed = 42)
        assertEquals(10, qs.size)
        assertEquals("Expected 10 distinct entries when safeAll has unused items", 10, qs.map { it.entry.id }.toSet().size)
    }

    @Test
    fun maskTargetInMetaphorHandlesCurlyApostropheAndMatchPairsCarriesPhoneticUs() {
        val masked = QuizArenaEngine.maskTargetInMetaphor("A wolf wearing sheep’s wool in the meadow.", "wolf in sheep's clothing")
        assertFalse("Curly apostrophe token should be masked: $masked", masked.contains("sheep’s", ignoreCase = true))
        assertTrue("Expected blank placeholder: $masked", masked.contains("________"))

        val usPool = samplePool.map { it.copy(phoneticUs = "/us_${it.term}/") }
        val rounds = QuizArenaEngine.buildMatchPairsRounds(usPool, usPool, rounds = 1, pairsPerRound = 5, seed = 11)
        assertTrue(rounds.first().pairs.all { it.phoneticUs.startsWith("/us_") })
    }

    @Test
    fun r14_synonymsRegisterExcludesSharedSynonymDistractors() {
        val pool = listOf(
            makeEntry(id = 901, term = "lucid", pl = "klarowny", level = "C1", syns = listOf("clear", "coherent")),
            makeEntry(id = 902, term = "pellucid", pl = "przejrzysty", level = "C2", syns = listOf("clear", "transparent")),
            makeEntry(id = 903, term = "opaque", pl = "nieprzejrzysty", level = "C1", syns = listOf("obscure", "murky")),
            makeEntry(id = 904, term = "turbulent", pl = "burzliwy", level = "C1", syns = listOf("chaotic", "volatile")),
            makeEntry(id = 905, term = "ephemeral", pl = "ulotny", level = "C2", syns = listOf("fleeting", "transient")),
            makeEntry(id = 906, term = "austere", pl = "surowy", level = "C1", syns = listOf("stark", "spartan"))
        )
        var checked = 0
        for (seed in 0..15) {
            val qs = QuizArenaEngine.buildMcqQuestions(QuizMode.SYNONYMS_REGISTER, listOf(pool[0]), pool, count = 1, seed = seed)
            val q = qs.firstOrNull() ?: continue
            checked++
            val wrong = q.options.filter { it != q.correctOption }
            assertFalse("Shared-synonym term 'pellucid' must not be a wrong distractor for 'lucid': ${q.options}", wrong.any { it.equals("pellucid", ignoreCase = true) })
            assertFalse("Shared synonym 'clear' must not be a wrong distractor for 'lucid': ${q.options}", wrong.any { it.equals("clear", ignoreCase = true) })
            assertFalse("Shared synonym 'transparent' must not be a wrong distractor for 'lucid': ${q.options}", wrong.any { it.equals("transparent", ignoreCase = true) })
        }
        assertTrue("Expected at least one SYNONYMS_REGISTER question checked", checked > 0)
    }
}

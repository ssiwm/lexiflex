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
        syns: List<String> = listOf("synA$id", "synB$id"),
        collocs: List<String> = listOf("strong $term", "clear $term")
    ) = VocabEntryEntity(
        id = id,
        term = term,
        phoneticUk = "/$term/",
        cefrLevel = level,
        registerTag = "Formal",
        entryType = EntryType.WORD,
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
}

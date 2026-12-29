package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.ReviewDeckType
import com.engapp.lexiflow.domain.ReviewPlanner
import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.SrsScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPlannerTest {

    private val day = SrsScheduler.ONE_DAY_MS
    private val now = 1_000_000_000_000L

    private fun entry(
        id: Long,
        term: String,
        state: String = KnowledgeState.TO_LEARN,
        entryType: String = EntryType.WORD,
        rank: Int = id.toInt(),
        ease: Double = 2.5,
        interval: Int = 1,
        reps: Int = 1,
        lapses: Int = 0,
        nextAt: Long = now - 10_000L
    ) = VocabEntryEntity(
        id = id,
        term = term,
        definitionEn = "def $term",
        translationPl = "pl $term",
        knowledgeState = state,
        entryType = entryType,
        frequencyRank = rank,
        srsEaseFactor = ease,
        srsIntervalDays = interval,
        srsRepetitions = reps,
        srsLapses = lapses,
        srsNextReviewAt = nextAt
    )

    @Test
    fun dueNowOrdersByLapsesDescThenOldestDue() {
        val a = entry(1, "alpha", lapses = 0, nextAt = now - 3 * day)
        val b = entry(2, "beta", lapses = 2, nextAt = now - day)
        val c = entry(3, "gamma", lapses = 2, nextAt = now - 5 * day)
        val upcoming = entry(4, "delta", nextAt = now + day)

        val queue = ReviewPlanner.buildReviewQueue(
            deckType = ReviewDeckType.DUE_NOW,
            allEntries = listOf(a, b, c, upcoming),
            sessionLimit = 10,
            nowMillis = now
        )
        assertEquals(listOf("gamma", "beta", "alpha"), queue.map { it.term })
    }

    @Test
    fun smartDecksFilterProperlyAndRespectTrackScope() {
        val leech = entry(1, "leechWord", lapses = 3, ease = 1.8)
        val ahead = entry(2, "aheadWord", nextAt = now + 2 * day)
        val known = entry(3, "knownWord", state = KnowledgeState.KNOWN, reps = 5, interval = 30, nextAt = now + 10 * day)
        val idiom = entry(4, "break the ice", entryType = EntryType.IDIOM, nextAt = now - 1000L)

        val pool = listOf(leech, ahead, known, idiom)

        val leechQ = ReviewPlanner.buildReviewQueue(ReviewDeckType.LEECHES, pool, 10, now)
        assertEquals(listOf("leechWord"), leechQ.map { it.term })

        val aheadQ = ReviewPlanner.buildReviewQueue(ReviewDeckType.AHEAD_7D, pool, 10, now)
        assertEquals(listOf("aheadWord"), aheadQ.map { it.term })

        val knownQ = ReviewPlanner.buildReviewQueue(ReviewDeckType.KNOWN_REFRESH, pool, 10, now)
        assertEquals(listOf("knownWord"), knownQ.map { it.term })

        val idiomQ = ReviewPlanner.buildReviewQueue(ReviewDeckType.IDIOMS_PHRASALS, pool, 10, now)
        assertEquals(listOf("break the ice"), idiomQ.map { it.term })

        val trackQ = ReviewPlanner.buildReviewQueue(ReviewDeckType.DUE_NOW, pool, 10, now, trackWordIds = setOf(4L))
        assertEquals(listOf("break the ice"), trackQ.map { it.term })
    }

    @Test
    fun buildOverviewCalculatesCountsAnd7DayForecast() {
        val todayEpoch = 20_000L
        val entries = listOf(
            entry(1, "overdue2d", nextAt = now - 2 * day, interval = 1, lapses = 3),
            entry(2, "dueToday", nextAt = now - 5_000L, interval = 3),
            entry(3, "day1", nextAt = now + 12 * 3_600_000L, interval = 6),
            entry(4, "day3", nextAt = now + 2 * day + 3_600_000L, interval = 8),
            entry(5, "mastered", state = KnowledgeState.KNOWN, reps = 6, interval = 40, nextAt = now + 20 * day)
        )
        val logs = listOf(
            StudyLogEntity(epochDay = todayEpoch, reviewsDone = 14, pointsEarned = 180),
            StudyLogEntity(epochDay = todayEpoch - 1, reviewsDone = 9, pointsEarned = 120)
        )

        val ov = ReviewPlanner.buildOverview(entries, logs, now, todayEpoch)
        assertEquals(2, ov.dueNowCount)
        assertEquals(1, ov.overdueCount)
        assertEquals(2, ov.learningCount)
        assertEquals(2, ov.consolidatingCount)
        assertEquals(1, ov.masteredCount)
        assertEquals(1, ov.leechCount)
        assertEquals(2, ov.ahead7dCount)
        assertEquals(7, ov.forecast7Days.size)
        assertEquals(2, ov.forecast7Days[0].count)
        assertEquals(1, ov.forecast7Days[1].count)
        assertEquals(0, ov.forecast7Days[2].count)
        assertEquals(1, ov.forecast7Days[3].count)
        assertEquals(14, ov.activity7Days.last().reviewsDone)
    }

    @Test
    fun computeMemoryStrengthRanksMasteredAboveFreshAboveLapsed() {
        val unseen = entry(1, "unseen", state = KnowledgeState.UNSEEN)
        val lapsed = entry(2, "lapsed", interval = 1, ease = 1.6, lapses = 3, nextAt = now - 4 * day)
        val fresh = entry(3, "fresh", interval = 6, ease = 2.5, lapses = 0, nextAt = now + 3 * day)
        val mastered = entry(4, "mastered", state = KnowledgeState.KNOWN, reps = 6, interval = 30, nextAt = now + 15 * day)

        val sUnseen = ReviewPlanner.computeMemoryStrength(unseen, now)
        val sLapsed = ReviewPlanner.computeMemoryStrength(lapsed, now)
        val sFresh = ReviewPlanner.computeMemoryStrength(fresh, now)
        val sMastered = ReviewPlanner.computeMemoryStrength(mastered, now)

        assertEquals(0, sUnseen)
        assertTrue(sLapsed < sFresh)
        assertTrue(sFresh < sMastered)
    }

    @Test
    fun applyAnswerRequeuesAgainCardsAndCapsRedrillsAtTwo() {
        val q = listOf(
            entry(1, "first"),
            entry(2, "second"),
            entry(3, "third"),
            entry(4, "fourth")
        )
        var s = ReviewPlanner.createSession(q)

        // First AGAIN on 'first' -> reinserted at index 2 (after second & third)
        s = ReviewPlanner.applyAnswer(s, ReviewQuality.AGAIN, now)
        assertEquals(listOf("second", "third", "first", "fourth"), s.remainingQueue.map { it.term })
        assertEquals(listOf(1L), s.missedWordIds)
        assertNotNull(s.lastFeedbackBanner)
        assertEquals(0, s.accuracyPercent)
        assertEquals(5, s.pointsEarned)

        // Pass 'second' & 'third'
        s = ReviewPlanner.applyAnswer(s, ReviewQuality.GOOD, now)
        s = ReviewPlanner.applyAnswer(s, ReviewQuality.EASY, now)
        assertEquals("first", s.currentCard?.term)
        assertTrue(s.isCurrentRequeued)

        // Second AGAIN on 'first' -> reinserted once more
        s = ReviewPlanner.applyAnswer(s, ReviewQuality.AGAIN, now)
        assertEquals(2, s.requeueCounts[1L])
        assertEquals(listOf("fourth", "first"), s.remainingQueue.map { it.term })

        // Pass 'fourth'
        s = ReviewPlanner.applyAnswer(s, ReviewQuality.GOOD, now)
        assertEquals("first", s.currentCard?.term)

        // Third AGAIN on 'first' -> NOT reinserted (cap reached so session finishes!)
        s = ReviewPlanner.applyAnswer(s, ReviewQuality.AGAIN, now)
        assertTrue(s.isFinished)
        assertFalse(s.isCurrentRequeued)
        assertEquals(6, s.answeredCount)
        assertEquals(3, s.againCount)
        assertEquals(2, s.goodCount)
        assertEquals(1, s.easyCount)
        assertEquals(50, s.accuracyPercent)
        assertEquals(65, s.pointsEarned)
    }

    @Test
    fun captureUndo_preservesSessionAndCalculatesExactPointsAndPromotion() {
        val q = listOf(
            entry(1, "alpha", state = KnowledgeState.TO_LEARN, reps = 3, interval = 10, ease = 2.5),
            entry(2, "beta", state = KnowledgeState.TO_LEARN, reps = 0, interval = 0, ease = 2.5)
        )
        val initial = ReviewPlanner.createSession(q)
        val undoGood = ReviewPlanner.captureUndo(initial, ReviewQuality.GOOD, now)
        assertNotNull(undoGood)
        assertEquals(15, undoGood!!.pointsDelta)
        assertTrue(undoGood.promotedToKnown)
        assertEquals("alpha", undoGood.previousEntry.term)
        assertEquals(0, undoGood.previousSession.answeredCount)

        val undoAgain = ReviewPlanner.captureUndo(initial, ReviewQuality.AGAIN, now)
        assertNotNull(undoAgain)
        assertEquals(5, undoAgain!!.pointsDelta)
        assertFalse(undoAgain.promotedToKnown)

        // Apply AGAIN (which requeues 'alpha') and confirm restoring previousSession brings back exact state
        val afterAgain = ReviewPlanner.applyAnswer(initial, ReviewQuality.AGAIN, now)
        assertEquals(1, afterAgain.answeredCount)
        assertEquals(5, afterAgain.pointsEarned)
        assertEquals(listOf("beta", "alpha"), afterAgain.remainingQueue.map { it.term })

        val restored = undoAgain.previousSession
        assertEquals(0, restored.answeredCount)
        assertEquals(0, restored.pointsEarned)
        assertEquals(listOf("alpha", "beta"), restored.remainingQueue.map { it.term })
    }

    @Test
    fun buildReviewQueue_emptyTrackSetReturnsEmptyListAndRequeueUpdatesSrsSnapshot() {
        val entries = listOf(
            entry(1, "alpha", state = KnowledgeState.TO_LEARN, reps = 3, interval = 15, ease = 2.5),
            entry(2, "beta", state = KnowledgeState.TO_LEARN, reps = 0, interval = 0, ease = 2.5)
        )
        val emptyTrackQueue = ReviewPlanner.buildReviewQueue(
            deckType = ReviewDeckType.DUE_NOW,
            allEntries = entries,
            trackWordIds = emptySet(),
            nowMillis = now
        )
        assertTrue(emptyTrackQueue.isEmpty())

        val afterAgain = ReviewPlanner.applyAnswer(ReviewPlanner.createSession(entries), ReviewQuality.AGAIN, now)
        val requeuedAlpha = afterAgain.remainingQueue.first { it.term == "alpha" }
        assertEquals(0, requeuedAlpha.srsRepetitions)
        assertEquals(1, requeuedAlpha.srsLapses)
        assertEquals(0, requeuedAlpha.srsIntervalDays)
    }

    @Test
    fun r9_band1CoreInterleavesBAndCLevelsInAllMode() {
        val mixed = listOf(
            entry(1, "b1word", state = KnowledgeState.UNSEEN, rank = 1).copy(cefrLevel = "B1"),
            entry(2, "c1word", state = KnowledgeState.UNSEEN, rank = 1).copy(cefrLevel = "C1"),
            entry(3, "b2word", state = KnowledgeState.UNSEEN, rank = 2).copy(cefrLevel = "B2"),
            entry(4, "c2word", state = KnowledgeState.UNSEEN, rank = 2).copy(cefrLevel = "C2")
        )
        val queue = ReviewPlanner.buildReviewQueue(
            deckType = ReviewDeckType.BAND_1_CORE,
            allEntries = mixed,
            sessionLimit = 4,
            nowMillis = now
        )
        assertEquals(listOf("b1word", "c1word", "b2word", "c2word"), queue.map { it.term })
    }

    @Test
    fun buildOverview_upcomingCountIncludesCardsBeyondSevenDays() {
        val oneDay = SrsScheduler.ONE_DAY_MS
        val items = listOf(
            entry(1, "soon", state = KnowledgeState.TO_LEARN, nextAt = now + 2 * oneDay),
            entry(2, "later", state = KnowledgeState.TO_LEARN, nextAt = now + 14 * oneDay),
            entry(3, "due", state = KnowledgeState.TO_LEARN, nextAt = now - oneDay)
        )
        val overview = ReviewPlanner.buildOverview(items, emptyList(), now, todayEpochDay = 20_400L)
        assertEquals(1, overview.ahead7dCount)
        assertEquals(2, overview.upcomingCount)
    }
}

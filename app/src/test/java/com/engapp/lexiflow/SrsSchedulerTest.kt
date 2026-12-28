package com.engapp.lexiflow

import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.domain.SrsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsSchedulerTest {

    @Test
    fun goodProgressionFollowsSm2Intervals() {
        val now = 1_000_000L
        val s0 = SrsState()

        val s1 = SrsScheduler.schedule(s0, ReviewQuality.GOOD, now)
        assertEquals(1, s1.intervalDays)
        assertEquals(1, s1.repetitions)
        assertEquals(now + SrsScheduler.ONE_DAY_MS, s1.nextReviewAt)

        val s2 = SrsScheduler.schedule(s1, ReviewQuality.GOOD, now)
        assertEquals(6, s2.intervalDays)
        assertEquals(2, s2.repetitions)

        val s3 = SrsScheduler.schedule(s2, ReviewQuality.GOOD, now)
        assertEquals(15, s3.intervalDays)
        assertEquals(3, s3.repetitions)
    }

    @Test
    fun againResetsRepetitionsIncrementsLapsesAndRespectsEaseFloor() {
        val now = 5_000L
        val lowEase = SrsState(easeFactor = 1.35, intervalDays = 10, repetitions = 4, lapses = 2)

        val afterAgain = SrsScheduler.schedule(lowEase, ReviewQuality.AGAIN, now)
        assertEquals(0, afterAgain.repetitions)
        assertEquals(0, afterAgain.intervalDays)
        assertEquals(3, afterAgain.lapses)
        assertEquals(SrsScheduler.MIN_EASE_FACTOR, afterAgain.easeFactor, 0.001)
        assertEquals(now + SrsScheduler.TEN_MINUTES_MS, afterAgain.nextReviewAt)
    }

    @Test
    fun easyBoostsIntervalAndEaseFactor() {
        val s0 = SrsState()
        val s1 = SrsScheduler.schedule(s0, ReviewQuality.EASY, 0L)
        assertEquals(4, s1.intervalDays)
        assertEquals(1, s1.repetitions)
        assertEquals(2.65, s1.easeFactor, 0.001)
    }

    @Test
    fun hardSlightlyIncreasesIntervalAndReducesEase() {
        val state = SrsState(easeFactor = 2.5, intervalDays = 10, repetitions = 2)
        val afterHard = SrsScheduler.schedule(state, ReviewQuality.HARD, 0L)
        assertEquals(12, afterHard.intervalDays)
        assertEquals(2.35, afterHard.easeFactor, 0.001)
    }

    @Test
    fun previewLabelsFormatProperly() {
        val s0 = SrsState()
        assertEquals("10m", SrsScheduler.previewIntervalLabel(s0, ReviewQuality.AGAIN))
        assertEquals("1d", SrsScheduler.previewIntervalLabel(s0, ReviewQuality.HARD))
        assertEquals("1d", SrsScheduler.previewIntervalLabel(s0, ReviewQuality.GOOD))
        assertEquals("4d", SrsScheduler.previewIntervalLabel(s0, ReviewQuality.EASY))

        val mature = SrsState(easeFactor = 2.5, intervalDays = 14, repetitions = 3)
        val label = SrsScheduler.previewIntervalLabel(mature, ReviewQuality.GOOD)
        assertTrue(label.endsWith("mo") || label.endsWith("w"))
    }

    @Test
    fun leechDetectorAndIntervalFuzzingWorkAsExpected() {
        assertTrue(SrsScheduler.isLeech(lapses = 3, easeFactor = 2.2))
        assertTrue(SrsScheduler.isLeech(lapses = 2, easeFactor = 1.45))
        assertTrue(!SrsScheduler.isLeech(lapses = 2, easeFactor = 1.8))
        assertTrue(!SrsScheduler.isLeech(lapses = 0, easeFactor = 2.5))

        // Short intervals (<= 7d) are never fuzzed
        assertEquals(6, SrsScheduler.applyIntervalFuzz(6, seed = 12345L))
        assertEquals(7, SrsScheduler.applyIntervalFuzz(7, seed = 99999L))

        // Long intervals (> 7d) stay within ±10%
        val base = 30
        for (seed in 0L..50L) {
            val fuzzed = SrsScheduler.applyIntervalFuzz(base, seed)
            assertTrue("Expected $fuzzed in 27..33", fuzzed in 27..33)
        }
    }

    @Test
    fun intervalsRemainMonotonicAcrossRepsAndFuzzSeeds() {
        for (reps in 0..4) {
            for (interval in listOf(0, 1, 4, 6, 7, 11, 12, 20, 45)) {
                for (ease in listOf(1.3, 2.0, 2.5)) {
                    val state = SrsState(easeFactor = ease, intervalDays = interval, repetitions = reps)
                    for (seed in listOf(0L, 5L, 17L, 42L, 99L)) {
                        val again = SrsScheduler.schedule(state, ReviewQuality.AGAIN, 0L, applyFuzz = true, fuzzSeed = seed)
                        val hard = SrsScheduler.schedule(state, ReviewQuality.HARD, 0L, applyFuzz = true, fuzzSeed = seed)
                        val good = SrsScheduler.schedule(state, ReviewQuality.GOOD, 0L, applyFuzz = true, fuzzSeed = seed)
                        val easy = SrsScheduler.schedule(state, ReviewQuality.EASY, 0L, applyFuzz = true, fuzzSeed = seed)
                        assertTrue("AGAIN < HARD failed for $state seed=$seed", again.intervalDays < hard.intervalDays)
                        assertTrue("HARD <= GOOD failed for $state seed=$seed: $hard vs $good", hard.intervalDays <= good.intervalDays)
                        assertTrue("GOOD <= EASY failed for $state seed=$seed: $good vs $easy", good.intervalDays <= easy.intervalDays)
                    }
                }
            }
        }
    }

    @Test
    fun r2_againClampsExtremeAndNonFiniteEaseFactors() {
        val tooHigh = SrsScheduler.schedule(SrsState(easeFactor = 9.9, intervalDays = 10, repetitions = 3), ReviewQuality.AGAIN, 0L)
        assertTrue("AGAIN must stay <= MAX_EASE_FACTOR, got ${tooHigh.easeFactor}", tooHigh.easeFactor <= SrsScheduler.MAX_EASE_FACTOR)
        val nanState = SrsScheduler.schedule(SrsState(easeFactor = Double.NaN, intervalDays = 5, repetitions = 2), ReviewQuality.AGAIN, 0L)
        assertTrue("AGAIN must handle NaN safely", nanState.easeFactor.isFinite() && nanState.easeFactor in SrsScheduler.MIN_EASE_FACTOR..SrsScheduler.MAX_EASE_FACTOR)
    }
}

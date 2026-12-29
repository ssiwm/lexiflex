package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.ProgressAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressAnalyticsTest {

    @Test
    fun intensityForDay_mapsBoundariesCorrectly() {
        assertEquals(0, ProgressAnalytics.intensityForDay(0, 0))
        assertEquals(1, ProgressAnalytics.intensityForDay(1, 10))
        assertEquals(2, ProgressAnalytics.intensityForDay(5, 10))
        assertEquals(2, ProgressAnalytics.intensityForDay(1, 50))
        assertEquals(3, ProgressAnalytics.intensityForDay(15, 10))
        assertEquals(3, ProgressAnalytics.intensityForDay(1, 120))
        assertEquals(4, ProgressAnalytics.intensityForDay(30, 10))
        assertEquals(4, ProgressAnalytics.intensityForDay(1, 200))
    }

    @Test
    fun compute_handlesEmptyDataSafely() {
        val summary = ProgressAnalytics.compute(emptyList(), emptyList(), todayEpochDay = 20_400L)
        assertEquals(30, summary.heatmap30Days.size)
        assertEquals(0, summary.activeDaysLast30)
        assertEquals(0, summary.masteryPercent)
        assertNull(summary.retentionPercent)
        assertEquals(0, summary.weakestWords.size)
    }

    @Test
    fun compute_calculatesCefrBreakdownRetentionAndWeakestWords() {
        val today = 20_400L
        val entries = listOf(
            VocabEntryEntity(id = 1, term = "a", definitionEn = "d", translationPl = "p", cefrLevel = "C1", knowledgeState = KnowledgeState.KNOWN, srsRepetitions = 4, srsLapses = 0, srsEaseFactor = 2.6),
            VocabEntryEntity(id = 2, term = "b", definitionEn = "d", translationPl = "p", cefrLevel = "C1", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 2, srsLapses = 2, srsEaseFactor = 2.1),
            VocabEntryEntity(id = 3, term = "c", definitionEn = "d", translationPl = "p", cefrLevel = "C2", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 1, srsLapses = 4, srsEaseFactor = 1.7),
            VocabEntryEntity(id = 4, term = "d", definitionEn = "d", translationPl = "p", cefrLevel = "C2", knowledgeState = KnowledgeState.UNSEEN),
            VocabEntryEntity(id = 5, term = "e", definitionEn = "d", translationPl = "p", cefrLevel = "C1", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 1, srsLapses = 1, srsEaseFactor = 2.0),
            VocabEntryEntity(id = 6, term = "f", definitionEn = "d", translationPl = "p", cefrLevel = "C1", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 1, srsLapses = 3, srsEaseFactor = 1.9),
            VocabEntryEntity(id = 7, term = "g", definitionEn = "d", translationPl = "p", cefrLevel = "C2", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 1, srsLapses = 5, srsEaseFactor = 1.5),
            VocabEntryEntity(id = 8, term = "h", definitionEn = "d", translationPl = "p", cefrLevel = "C2", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 1, srsLapses = 1, srsEaseFactor = 2.3)
        )
        val logs = listOf(
            StudyLogEntity(epochDay = today, reviewsDone = 16, pointsEarned = 140),
            StudyLogEntity(epochDay = today - 2, reviewsDone = 6, pointsEarned = 60),
            StudyLogEntity(epochDay = today - 35, reviewsDone = 99, pointsEarned = 999) // outside 30-day window
        )

        val summary = ProgressAnalytics.compute(entries, logs, todayEpochDay = today)
        assertEquals(30, summary.heatmap30Days.size)
        assertEquals(2, summary.activeDaysLast30)
        assertEquals(22, summary.totalReviewsLast30)
        assertEquals(200, summary.totalPointsLast30)
        assertEquals(3, summary.heatmap30Days.last().intensity)

        assertEquals(4, summary.c1.total)
        assertEquals(1, summary.c1.known)
        assertEquals(3, summary.c1.learning)
        assertEquals(4, summary.c2.total)
        assertEquals(0, summary.c2.known)
        assertEquals(3, summary.c2.learning)
        assertEquals(1, summary.c2.unseen)

        assertEquals(13, summary.masteryPercent) // 1/8 = 12.5 -> 13
        // 30d reviews = 16+6 = 22, lapses = 16 -> successful = max(11, 22-16=6) = 11 -> 11 / 27 = 41%
        assertEquals(41, summary.retentionPercent)

        // Single-lapse resilience: 10 historical reviews & 1 lapse must NOT crash to 0%
        val singleCard = listOf(
            VocabEntryEntity(id = 1, term = "x", definitionEn = "d", translationPl = "p", cefrLevel = "C1", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 0, srsLapses = 1)
        )
        val tenReviewsLog = listOf(StudyLogEntity(epochDay = today, reviewsDone = 10, pointsEarned = 100))
        val resilient = ProgressAnalytics.compute(singleCard, tenReviewsLog, todayEpochDay = today)
        assertEquals(90, resilient.retentionPercent)

        assertEquals(5, summary.weakestWords.size)
        assertEquals(listOf(7L, 3L, 6L, 2L, 5L), summary.weakestWords.map { it.id })
    }

    @Test
    fun calculateStreak_countsPointsOnlyActiveDays() {
        val today = 20_400L
        val logs = listOf(
            StudyLogEntity(epochDay = today, reviewsDone = 0, pointsEarned = 50),
            StudyLogEntity(epochDay = today - 1, reviewsDone = 5, pointsEarned = 60),
            StudyLogEntity(epochDay = today - 2, reviewsDone = 0, pointsEarned = 25)
        )
        assertEquals(3, com.engapp.lexiflow.domain.LexiRepository.calculateStreak(logs, today))
    }

    @Test
    fun r8_computesB1AndB2BandProgressCleanly() {
        val today = 20_400L
        val entries = listOf(
            VocabEntryEntity(id = 1, term = "actually", cefrLevel = "B1", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.KNOWN),
            VocabEntryEntity(id = 2, term = "advice", cefrLevel = "B1", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.TO_LEARN),
            VocabEntryEntity(id = 3, term = "sensible", cefrLevel = "B2", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.KNOWN),
            VocabEntryEntity(id = 4, term = "commute", cefrLevel = "B1/B2", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.UNSEEN)
        )
        val summary = ProgressAnalytics.compute(entries, emptyList(), todayEpochDay = today)
        assertEquals(2, summary.b1.total)
        assertEquals(1, summary.b1.known)
        assertEquals(2, summary.b2.total)
        assertEquals(1, summary.b2.known)
        assertEquals(0, summary.c1.total)
        assertEquals(0, summary.c2.total)

        val mixed = listOf(
            VocabEntryEntity(id = 10, term = "bridge", cefrLevel = "B2/C1", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.KNOWN)
        )
        val mixedSummary = ProgressAnalytics.compute(mixed, emptyList(), todayEpochDay = today)
        assertEquals(1, mixedSummary.b1.total + mixedSummary.b2.total + mixedSummary.c1.total + mixedSummary.c2.total)
        assertEquals(1, mixedSummary.c1.total)
    }

    @Test
    fun activeBandScopesMasteryAndWeakestWordsWithoutInflatingGlobalRetention() {
        val today = 20_400L
        val entries = listOf(
            VocabEntryEntity(id = 1, term = "reliable", cefrLevel = "B1", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.KNOWN, srsRepetitions = 4),
            VocabEntryEntity(id = 2, term = "commute", cefrLevel = "B2", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 1, srsLapses = 2),
            VocabEntryEntity(id = 3, term = "cogent", cefrLevel = "C1", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.TO_LEARN, srsRepetitions = 1, srsLapses = 5),
            VocabEntryEntity(id = 4, term = "perspicacious", cefrLevel = "C2", definitionEn = "d", translationPl = "t", knowledgeState = KnowledgeState.UNSEEN)
        )
        val logs = listOf(StudyLogEntity(epochDay = today, reviewsDone = 20, pointsEarned = 100))
        val summary = ProgressAnalytics.compute(
            entries = entries,
            studyLogs = logs,
            todayEpochDay = today,
            activeBand = com.engapp.lexiflow.data.local.LevelBand.B1_B2
        )
        assertEquals(50, summary.masteryPercent)
        assertEquals(listOf(2L), summary.weakestWords.map { it.id })
        assertEquals(0, summary.c1.total)
        assertEquals(0, summary.c2.total)
        // Global retention uses all 4 entries: reps=6, lapses=7, recentReviews=20 -> max(6, 20-7)=13 -> 13/20 = 65%
        assertEquals(65, summary.retentionPercent)
    }
}

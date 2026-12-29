package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.VocabEntryEntity
import java.time.LocalDate
import kotlin.math.roundToInt

data class ActivityDayCell(
    val epochDay: Long,
    val dayOfMonth: Int,
    val reviewsDone: Int,
    val pointsEarned: Int,
    val intensity: Int
)

data class CefrProgress(
    val level: String,
    val total: Int,
    val known: Int,
    val learning: Int,
    val unseen: Int
) {
    val uncoveredFraction: Float
        get() = if (total <= 0) 0f else ((known + learning).toFloat() / total.toFloat()).coerceIn(0f, 1f)

    val knownFraction: Float
        get() = if (total <= 0) 0f else (known.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

data class LearningAnalyticsSummary(
    val heatmap30Days: List<ActivityDayCell>,
    val activeDaysLast30: Int,
    val totalReviewsLast30: Int,
    val totalPointsLast30: Int,
    val b1: CefrProgress = CefrProgress("B1", 0, 0, 0, 0),
    val b2: CefrProgress = CefrProgress("B2", 0, 0, 0, 0),
    val c1: CefrProgress,
    val c2: CefrProgress,
    val masteryPercent: Int,
    val retentionPercent: Int?,
    val weakestWords: List<VocabEntryEntity>
)

object ProgressAnalytics {

    fun intensityForDay(reviewsDone: Int, pointsEarned: Int): Int = when {
        reviewsDone <= 0 && pointsEarned <= 0 -> 0
        reviewsDone >= 30 || pointsEarned >= 200 -> 4
        reviewsDone >= 15 || pointsEarned >= 120 -> 3
        reviewsDone >= 5 || pointsEarned >= 50 -> 2
        else -> 1
    }

    fun compute(
        entries: List<VocabEntryEntity>,
        studyLogs: List<StudyLogEntity>,
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
        activeBand: LevelBand = LevelBand.ALL
    ): LearningAnalyticsSummary {
        val logByDay = studyLogs.associateBy { it.epochDay }
        val heatmap = (29 downTo 0).map { offset ->
            val epoch = todayEpochDay - offset
            val log = logByDay[epoch]
            val reviews = (log?.reviewsDone ?: 0).coerceAtLeast(0)
            val points = (log?.pointsEarned ?: 0).coerceAtLeast(0)
            ActivityDayCell(
                epochDay = epoch,
                dayOfMonth = LocalDate.ofEpochDay(epoch).dayOfMonth,
                reviewsDone = reviews,
                pointsEarned = points,
                intensity = intensityForDay(reviews, points)
            )
        }

        val activeDays = heatmap.count { it.intensity > 0 }
        val totalReviews30 = heatmap.sumOf { it.reviewsDone }
        val totalPoints30 = heatmap.sumOf { it.pointsEarned }

        val bandEntries = if (activeBand == LevelBand.ALL) entries
        else entries.filter { activeBand.matchesEntry(it) }

        val b1List = mutableListOf<VocabEntryEntity>()
        val b2List = mutableListOf<VocabEntryEntity>()
        val c1List = mutableListOf<VocabEntryEntity>()
        val c2List = mutableListOf<VocabEntryEntity>()
        bandEntries.forEach { e ->
            val lvl = e.cefrLevel
            when {
                lvl.contains("C2", ignoreCase = true) -> c2List.add(e)
                lvl.contains("C1", ignoreCase = true) -> c1List.add(e)
                lvl.contains("B2", ignoreCase = true) -> b2List.add(e)
                lvl.contains("B1", ignoreCase = true) -> b1List.add(e)
            }
        }
        val b1Entries = b1List
        val b2Entries = b2List
        val c1Entries = c1List
        val c2Entries = c2List

        val knownCount = bandEntries.count { it.knowledgeState == KnowledgeState.KNOWN }
        val masteryPct = if (bandEntries.isEmpty()) 0
        else ((knownCount * 100.0) / bandEntries.size).roundToInt().coerceIn(0, 100)

        // Compute retention consistently across global entries vs global 30-day review logs
        var totalReps = 0L
        var totalLapses = 0L
        entries.forEach { e ->
            val r = e.srsRepetitions.coerceAtLeast(0)
            val l = e.srsLapses.coerceAtLeast(0)
            if (r + l > 0) {
                totalReps += r
                totalLapses += l
            }
        }
        val recentReviews = totalReviews30.toLong()
        val retentionPct = if (totalReps + totalLapses <= 0L) {
            null
        } else {
            val successful = if (recentReviews > 0L) {
                maxOf(totalReps, (recentReviews - totalLapses).coerceAtLeast(0L))
            } else {
                totalReps
            }
            ((successful * 100.0) / (successful + totalLapses)).roundToInt().coerceIn(0, 100)
        }

        val weakest = bandEntries
            .filter {
                it.knowledgeState == KnowledgeState.TO_LEARN &&
                    (it.srsLapses > 0 || (it.srsRepetitions > 0 && it.srsEaseFactor < 2.2))
            }
            .sortedWith(
                compareByDescending<VocabEntryEntity> { it.srsLapses }
                    .thenBy { it.srsEaseFactor }
                    .thenBy { it.frequencyRank }
                    .thenBy { it.id }
            )
            .take(5)

        return LearningAnalyticsSummary(
            heatmap30Days = heatmap,
            activeDaysLast30 = activeDays,
            totalReviewsLast30 = totalReviews30,
            totalPointsLast30 = totalPoints30,
            b1 = buildCefrProgress("B1", b1Entries),
            b2 = buildCefrProgress("B2", b2Entries),
            c1 = buildCefrProgress("C1", c1Entries),
            c2 = buildCefrProgress("C2", c2Entries),
            masteryPercent = masteryPct,
            retentionPercent = retentionPct,
            weakestWords = weakest
        )
    }

    private fun buildCefrProgress(level: String, slice: List<VocabEntryEntity>): CefrProgress {
        val known = slice.count { it.knowledgeState == KnowledgeState.KNOWN }
        val learning = slice.count { it.knowledgeState == KnowledgeState.TO_LEARN }
        val unseen = (slice.size - known - learning).coerceAtLeast(0)
        return CefrProgress(
            level = level,
            total = slice.size,
            known = known,
            learning = learning,
            unseen = unseen
        )
    }
}

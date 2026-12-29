package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.StudyLogEntity
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlin.math.min
import kotlin.math.roundToInt

enum class ReviewDeckType(
    val key: String,
    val title: String,
    val subtitlePl: String,
    val titleEn: String = title,
    val subtitleEn: String = subtitlePl
) {
    DUE_NOW("DUE_NOW", "Do powtórki teraz", "Zaległe i zaplanowane na dziś (SM-2)", "Due now", "Overdue & scheduled for today (SM-2)"),
    LEECHES("LEECHES", "Trudne słowa", "Błędy i niski Ease Factor", "Tough words", "Lapses & low Ease Factor"),
    QUICK_SPRINT("QUICK_SPRINT", "Sprint 10 kart", "Szybka 5-minutowa powtórka Smart Mix", "10-Card Sprint", "Quick 5-minute Smart Mix review"),
    AHEAD_7D("AHEAD_7D", "Z wyprzedzeniem", "Nadchodzące powtórki z najbliższych 7 dni", "Review ahead", "Upcoming reviews for the next 7 days"),
    KNOWN_REFRESH("KNOWN_REFRESH", "Odświeżenie znanych", "Utrwalenie opanowanych słów", "Known refresh", "Reinforce mastered vocabulary"),
    IDIOMS_PHRASALS("IDIOMS_PHRASALS", "Idiomy i Phrasale", "Wyrażenia i czasowniki frazowe", "Idioms & Phrasals", "Idioms & phrasal verbs"),
    BAND_1_CORE("BAND_1_CORE", "Pasmo 1 Core", "Top 100 kluczowych haseł", "Band 1 Core", "Top 100 essential items");

    fun title(lang: AppLang): String = lang.pick(title, titleEn)
    fun subtitle(lang: AppLang): String = lang.pick(subtitlePl, subtitleEn)

    companion object {
        fun fromKey(key: String?): ReviewDeckType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DUE_NOW
    }
}

data class DayForecast(
    val dayOffset: Int,
    val label: String,
    val count: Int,
    val isToday: Boolean
)

data class DayActivity(
    val dayOffset: Int,
    val label: String,
    val reviewsDone: Int,
    val pointsEarned: Int
)

data class ReviewOverview(
    val dueNowCount: Int,
    val overdueCount: Int,
    val learningCount: Int,
    val consolidatingCount: Int,
    val masteredCount: Int,
    val leechCount: Int,
    val ahead7dCount: Int,
    val upcomingCount: Int = ahead7dCount,
    val forecast7Days: List<DayForecast>,
    val activity7Days: List<DayActivity>
)

data class ReviewSessionState(
    val remainingQueue: List<VocabEntryEntity>,
    val totalInitialCards: Int,
    val answeredCount: Int = 0,
    val againCount: Int = 0,
    val hardCount: Int = 0,
    val goodCount: Int = 0,
    val easyCount: Int = 0,
    val requeueCounts: Map<Long, Int> = emptyMap(),
    val missedWordIds: List<Long> = emptyList(),
    val pointsEarned: Int = 0,
    val promotedToKnownCount: Int = 0,
    val lastFeedbackBanner: String? = null
) {
    val currentCard: VocabEntryEntity?
        get() = remainingQueue.firstOrNull()

    val isFinished: Boolean
        get() = remainingQueue.isEmpty()

    val isCurrentRequeued: Boolean
        get() = currentCard?.let { (requeueCounts[it.id] ?: 0) > 0 } == true

    val accuracyPercent: Int
        get() = if (answeredCount == 0) 100 else ((hardCount + goodCount + easyCount) * 100) / answeredCount
}

data class ReviewUndoSnapshot(
    val previousSession: ReviewSessionState,
    val previousEntry: VocabEntryEntity,
    val pointsDelta: Int,
    val promotedToKnown: Boolean,
    val recordedEpochDay: Long = java.time.LocalDate.now().toEpochDay()
)

object ReviewPlanner {
    private const val MAX_REQUEUE_PER_CARD = 2

    fun isLeech(entry: VocabEntryEntity): Boolean = SrsScheduler.isLeech(entry)

    fun computeMemoryStrength(entry: VocabEntryEntity, nowMillis: Long): Int {
        return when (entry.knowledgeState) {
            KnowledgeState.UNSEEN -> 0
            KnowledgeState.KNOWN -> {
                val base = 85 + min(15, entry.srsRepetitions * 3)
                val overduePenalty = if (entry.srsNextReviewAt in 1L until nowMillis) {
                    val overdueDays = ((nowMillis - entry.srsNextReviewAt) / SrsScheduler.ONE_DAY_MS).toInt()
                    min(20, overdueDays * 2)
                } else 0
                (base - overduePenalty).coerceIn(50, 100)
            }
            else -> {
                val base = when {
                    entry.srsIntervalDays >= 21 -> 90
                    entry.srsIntervalDays >= 6 -> 72
                    entry.srsIntervalDays >= 1 -> 45
                    else -> 25
                }
                val safeEase = if (entry.srsEaseFactor.isFinite()) entry.srsEaseFactor else 2.5
                val easeAdj = ((safeEase - 2.5) * 12.0).roundToInt()
                val lapsePenalty = entry.srsLapses * 10
                val overduePenalty = if (entry.srsNextReviewAt in 1L until nowMillis) {
                    val overdueDays = ((nowMillis - entry.srsNextReviewAt) / SrsScheduler.ONE_DAY_MS).toInt()
                    min(35, overdueDays * 8)
                } else 0
                (base + easeAdj - lapsePenalty - overduePenalty).coerceIn(5, 98)
            }
        }
    }

    fun buildOverview(
        entries: List<VocabEntryEntity>,
        studyLogs: List<StudyLogEntity>,
        nowMillis: Long,
        todayEpochDay: Long,
        lang: AppLang = AppLang.PL
    ): ReviewOverview {
        val oneDay = SrsScheduler.ONE_DAY_MS
        val toLearn = entries.filter { it.knowledgeState == KnowledgeState.TO_LEARN }

        val dueNowCount = toLearn.count { it.srsNextReviewAt <= nowMillis }
        val overdueCount = toLearn.count { it.srsNextReviewAt in 1L..(nowMillis - oneDay) }
        val learningCount = toLearn.count { it.srsIntervalDays < 6 }
        val consolidatingCount = toLearn.count { it.srsIntervalDays >= 6 }
        val masteredCount = entries.count { it.knowledgeState == KnowledgeState.KNOWN }
        val leechCount = entries.count { isLeech(it) }
        val ahead7dCount = toLearn.count { it.srsNextReviewAt in (nowMillis + 1L)..(nowMillis + 7L * oneDay) }
        val upcomingCount = toLearn.count { it.srsNextReviewAt > nowMillis }

        val forecast7Days = (0..6).map { offset ->
            val count = if (offset == 0) {
                dueNowCount
            } else {
                val lo = nowMillis + (offset - 1) * oneDay + 1L
                val hi = nowMillis + offset * oneDay
                toLearn.count { it.srsNextReviewAt in lo..hi }
            }
            DayForecast(
                dayOffset = offset,
                label = if (offset == 0) lang.pick("Teraz", "Now") else "+${offset}d",
                count = count,
                isToday = offset == 0
            )
        }

        val logsByDay = studyLogs.associateBy { it.epochDay }
        val activity7Days = (-6..0).map { offset ->
            val day = todayEpochDay + offset
            val log = logsByDay[day]
            val label = when (offset) {
                0 -> lang.pick("Dziś", "Today")
                -1 -> lang.pick("Wcz.", "Yest.")
                else -> "${offset}d"
            }
            DayActivity(
                dayOffset = offset,
                label = label,
                reviewsDone = log?.reviewsDone ?: 0,
                pointsEarned = log?.pointsEarned ?: 0
            )
        }

        return ReviewOverview(
            dueNowCount = dueNowCount,
            overdueCount = overdueCount,
            learningCount = learningCount,
            consolidatingCount = consolidatingCount,
            masteredCount = masteredCount,
            leechCount = leechCount,
            ahead7dCount = ahead7dCount,
            upcomingCount = upcomingCount,
            forecast7Days = forecast7Days,
            activity7Days = activity7Days
        )
    }

    fun buildReviewQueue(
        deckType: ReviewDeckType,
        allEntries: List<VocabEntryEntity>,
        sessionLimit: Int = 20,
        nowMillis: Long = System.currentTimeMillis(),
        trackWordIds: Set<Long>? = null
    ): List<VocabEntryEntity> {
        val safeLimit = sessionLimit.coerceAtLeast(1)
        val pool = if (trackWordIds != null) {
            allEntries.filter { it.id in trackWordIds }
        } else {
            allEntries
        }
        if (pool.isEmpty()) return emptyList()

        val dueToLearn = pool
            .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= nowMillis }
            .sortedWith(compareByDescending<VocabEntryEntity> { it.srsLapses }.thenBy { it.srsNextReviewAt })
        val upcomingToLearn = pool
            .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt > nowMillis }
            .sortedBy { it.srsNextReviewAt }
        val unseenRanked = pool
            .filter { it.knowledgeState == KnowledgeState.UNSEEN }
            .sortedBy { it.frequencyRank }

        return when (deckType) {
            ReviewDeckType.DUE_NOW -> {
                val primary = if (dueToLearn.isNotEmpty()) dueToLearn
                else if (upcomingToLearn.isNotEmpty()) upcomingToLearn
                else unseenRanked
                primary.take(safeLimit)
            }
            ReviewDeckType.LEECHES -> {
                val leeches = pool
                    .filter { isLeech(it) }
                    .sortedWith(compareByDescending<VocabEntryEntity> { it.srsLapses }.thenBy { it.srsEaseFactor })
                val primary = if (leeches.isNotEmpty()) leeches else {
                    pool.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
                        .sortedBy { it.srsEaseFactor }
                }
                primary.take(safeLimit)
            }
            ReviewDeckType.QUICK_SPRINT -> {
                val leeches = pool
                    .filter { isLeech(it) }
                    .sortedWith(compareByDescending<VocabEntryEntity> { it.srsLapses }.thenBy { it.srsEaseFactor })
                val combined = (dueToLearn + leeches + upcomingToLearn + unseenRanked)
                    .distinctBy { it.id }
                combined.take(min(safeLimit, 10))
            }
            ReviewDeckType.AHEAD_7D -> {
                val horizon = nowMillis + 7L * SrsScheduler.ONE_DAY_MS
                val next7d = upcomingToLearn.filter { it.srsNextReviewAt <= horizon }
                val primary = if (next7d.isNotEmpty()) next7d
                else if (upcomingToLearn.isNotEmpty()) upcomingToLearn
                else if (dueToLearn.isNotEmpty()) dueToLearn
                else unseenRanked
                primary.take(safeLimit)
            }
            ReviewDeckType.KNOWN_REFRESH -> {
                val known = pool
                    .filter { it.knowledgeState == KnowledgeState.KNOWN }
                    .sortedWith(compareBy<VocabEntryEntity> { it.srsRepetitions }.thenBy { it.srsNextReviewAt })
                val primary = if (known.isNotEmpty()) known else {
                    pool.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
                        .sortedByDescending { it.srsIntervalDays }
                }
                primary.take(safeLimit)
            }
            ReviewDeckType.IDIOMS_PHRASALS -> {
                val specials = pool.filter { it.entryType != EntryType.WORD }
                val sDue = specials
                    .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= nowMillis }
                    .sortedWith(compareByDescending<VocabEntryEntity> { it.srsLapses }.thenBy { it.srsNextReviewAt })
                val sLearn = specials
                    .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt > nowMillis }
                    .sortedBy { it.srsNextReviewAt }
                val sUnseen = specials
                    .filter { it.knowledgeState == KnowledgeState.UNSEEN }
                    .sortedBy { it.frequencyRank }
                val sKnown = specials
                    .filter { it.knowledgeState == KnowledgeState.KNOWN }
                    .sortedBy { it.srsNextReviewAt }
                (sDue + sLearn + sUnseen + sKnown).distinctBy { it.id }.take(safeLimit)
            }
            ReviewDeckType.BAND_1_CORE -> {
                val band1 = pool.filter { it.frequencyRank in 1..100 }
                val tierOrder = compareBy<VocabEntryEntity> { it.frequencyRank }
                    .thenBy { if (it.cefrLevel.contains("B", ignoreCase = true)) 0 else 1 }
                    .thenBy { it.id }
                val bDue = band1
                    .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= nowMillis }
                    .sortedBy { it.srsNextReviewAt }
                val bLearn = band1
                    .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt > nowMillis }
                    .sortedBy { it.srsNextReviewAt }
                val bUnseen = band1
                    .filter { it.knowledgeState == KnowledgeState.UNSEEN }
                    .sortedWith(tierOrder)
                val bKnown = band1
                    .filter { it.knowledgeState == KnowledgeState.KNOWN }
                    .sortedWith(tierOrder)
                (bDue + bLearn + bUnseen + bKnown).distinctBy { it.id }.take(safeLimit)
            }
        }
    }

    fun createSession(queue: List<VocabEntryEntity>): ReviewSessionState {
        return ReviewSessionState(
            remainingQueue = queue,
            totalInitialCards = queue.size
        )
    }

    fun captureUndo(
        state: ReviewSessionState,
        quality: ReviewQuality,
        nowMillis: Long = System.currentTimeMillis(),
        applyFuzz: Boolean = false,
        fuzzSeed: Long = nowMillis,
        recordedEpochDay: Long = java.time.LocalDate.now().toEpochDay()
    ): ReviewUndoSnapshot? {
        val current = state.currentCard ?: return null
        val nextSrs = SrsScheduler.schedule(
            current = SrsState(
                easeFactor = current.srsEaseFactor,
                intervalDays = current.srsIntervalDays,
                repetitions = current.srsRepetitions,
                lapses = current.srsLapses,
                nextReviewAt = current.srsNextReviewAt
            ),
            quality = quality,
            nowMillis = nowMillis,
            applyFuzz = applyFuzz,
            fuzzSeed = fuzzSeed
        )
        val promoted = nextSrs.repetitions >= 4 &&
            nextSrs.intervalDays >= 21 &&
            current.knowledgeState != KnowledgeState.KNOWN
        val points = when (quality) {
            ReviewQuality.AGAIN -> 5
            ReviewQuality.HARD -> 10
            ReviewQuality.GOOD -> 15
            ReviewQuality.EASY -> 20
        }
        return ReviewUndoSnapshot(
            previousSession = state,
            previousEntry = current,
            pointsDelta = points,
            promotedToKnown = promoted,
            recordedEpochDay = recordedEpochDay
        )
    }

    fun applyAnswer(
        state: ReviewSessionState,
        quality: ReviewQuality,
        nowMillis: Long = System.currentTimeMillis(),
        lang: AppLang = AppLang.PL,
        applyFuzz: Boolean = false,
        fuzzSeed: Long = nowMillis
    ): ReviewSessionState {
        val current = state.currentCard ?: return state
        val tail = state.remainingQueue.drop(1).toMutableList()

        val nextSrs = SrsScheduler.schedule(
            current = SrsState(
                easeFactor = current.srsEaseFactor,
                intervalDays = current.srsIntervalDays,
                repetitions = current.srsRepetitions,
                lapses = current.srsLapses,
                nextReviewAt = current.srsNextReviewAt
            ),
            quality = quality,
            nowMillis = nowMillis,
            applyFuzz = applyFuzz,
            fuzzSeed = fuzzSeed
        )
        val promoted = nextSrs.repetitions >= 4 &&
            nextSrs.intervalDays >= 21 &&
            current.knowledgeState != KnowledgeState.KNOWN

        val points = when (quality) {
            ReviewQuality.AGAIN -> 5
            ReviewQuality.HARD -> 10
            ReviewQuality.GOOD -> 15
            ReviewQuality.EASY -> 20
        }

        val updatedRequeue = state.requeueCounts.toMutableMap()
        val updatedMissed = state.missedWordIds.toMutableList()
        var banner: String? = null

        if (quality == ReviewQuality.AGAIN) {
            if (current.id !in updatedMissed) {
                updatedMissed.add(current.id)
            }
            val prevCount = updatedRequeue[current.id] ?: 0
            if (prevCount < MAX_REQUEUE_PER_CARD) {
                updatedRequeue[current.id] = prevCount + 1
                val insertIdx = min(2, tail.size)
                val requeuedCard = current.copy(
                    knowledgeState = KnowledgeState.TO_LEARN,
                    srsEaseFactor = nextSrs.easeFactor,
                    srsIntervalDays = nextSrs.intervalDays,
                    srsRepetitions = nextSrs.repetitions,
                    srsLapses = nextSrs.lapses,
                    srsNextReviewAt = nextSrs.nextReviewAt
                )
                tail.add(insertIdx, requeuedCard)
                val waitCards = insertIdx.coerceAtLeast(1)
                banner = if (insertIdx == 0) {
                    if (lang == AppLang.PL) {
                        "„${current.term}” wróci jako następna karta"
                    } else {
                        "“${current.term}” is up next"
                    }
                } else {
                    val suffix = when (waitCards) {
                        1 -> "1 kartę"
                        in 2..4 -> "$waitCards karty"
                        else -> "$waitCards kart"
                    }
                    if (lang == AppLang.PL) {
                        "„${current.term}” wróci za $suffix"
                    } else {
                        "“${current.term}” returns in $waitCards ${if (waitCards == 1) "card" else "cards"}"
                    }
                }
            }
        }

        return state.copy(
            remainingQueue = tail,
            answeredCount = state.answeredCount + 1,
            againCount = state.againCount + if (quality == ReviewQuality.AGAIN) 1 else 0,
            hardCount = state.hardCount + if (quality == ReviewQuality.HARD) 1 else 0,
            goodCount = state.goodCount + if (quality == ReviewQuality.GOOD) 1 else 0,
            easyCount = state.easyCount + if (quality == ReviewQuality.EASY) 1 else 0,
            requeueCounts = updatedRequeue,
            missedWordIds = updatedMissed,
            pointsEarned = state.pointsEarned + points,
            promotedToKnownCount = state.promotedToKnownCount + if (promoted) 1 else 0,
            lastFeedbackBanner = banner
        )
    }
}

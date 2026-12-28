package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlin.math.roundToInt

enum class ReviewQuality(val q: Int, val label: String) {
    AGAIN(1, "Again"),
    HARD(3, "Hard"),
    GOOD(4, "Good"),
    EASY(5, "Easy");

    fun label(lang: AppLang): String = when (this) {
        AGAIN -> lang.pick("Powtórz", "Again")
        HARD -> lang.pick("Trudne", "Hard")
        GOOD -> lang.pick("Dobrze", "Good")
        EASY -> lang.pick("Łatwe", "Easy")
    }
}

data class SrsState(
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val nextReviewAt: Long = 0L
)

object SrsScheduler {
    const val MIN_EASE_FACTOR = 1.3
    const val MAX_EASE_FACTOR = 3.5
    const val MAX_INTERVAL_DAYS = 3650
    const val LEECH_LAPSE_THRESHOLD = 3
    const val TEN_MINUTES_MS = 10L * 60L * 1000L
    const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

    fun isLeech(lapses: Int, easeFactor: Double): Boolean =
        lapses >= LEECH_LAPSE_THRESHOLD || (lapses >= 2 && easeFactor <= 1.5)

    fun isLeech(entry: VocabEntryEntity): Boolean =
        entry.knowledgeState == KnowledgeState.TO_LEARN &&
            isLeech(entry.srsLapses, entry.srsEaseFactor)

    /**
     * Applies deterministic ±10% fuzzing for intervals > 7 days so large review waves
     * spread across neighboring days instead of clustering on one date.
     */
    fun applyIntervalFuzz(intervalDays: Int, seed: Long): Int {
        if (intervalDays <= 7) return intervalDays
        val maxDelta = (intervalDays * 0.10).roundToInt().coerceAtLeast(1)
        val span = maxDelta * 2 + 1
        val offset = Math.floorMod(seed, span.toLong()).toInt() - maxDelta
        return (intervalDays + offset).coerceIn(8, MAX_INTERVAL_DAYS)
    }

    private fun computeRawInterval(current: SrsState, quality: ReviewQuality): Int {
        val base = current.intervalDays.coerceAtLeast(1)
        val safeEase = current.easeFactor.coerceIn(MIN_EASE_FACTOR, MAX_EASE_FACTOR)
        val hardRaw = if (current.repetitions == 0) {
            1
        } else {
            maxOf(base + 1, (base * 1.2).roundToInt())
        }.coerceAtMost(MAX_INTERVAL_DAYS)
        if (quality == ReviewQuality.HARD) return hardRaw

        val goodRaw = when (current.repetitions) {
            0 -> 1
            1 -> if (current.intervalDays >= 6) maxOf(6, hardRaw + 1) else 6
            else -> maxOf((base * safeEase).roundToInt().coerceAtLeast(1), hardRaw + 1)
        }.coerceAtMost(MAX_INTERVAL_DAYS)
        if (quality == ReviewQuality.GOOD) return goodRaw

        return when (current.repetitions) {
            0 -> 4
            1 -> maxOf(10, goodRaw + 2)
            else -> maxOf((base * safeEase * 1.3).roundToInt().coerceAtLeast(1), goodRaw + 1)
        }.coerceAtMost(MAX_INTERVAL_DAYS)
    }

    fun schedule(
        current: SrsState,
        quality: ReviewQuality,
        nowMillis: Long,
        applyFuzz: Boolean = false,
        fuzzSeed: Long = nowMillis
    ): SrsState {
        val safeEase = if (current.easeFactor.isFinite()) {
            current.easeFactor.coerceIn(MIN_EASE_FACTOR, MAX_EASE_FACTOR)
        } else {
            2.5
        }
        val safeCurrent = current.copy(easeFactor = safeEase)
        return when (quality) {
            ReviewQuality.AGAIN -> {
                val newEase = (safeEase - 0.2).coerceIn(MIN_EASE_FACTOR, MAX_EASE_FACTOR)
                SrsState(
                    easeFactor = round2(newEase),
                    intervalDays = 0,
                    repetitions = 0,
                    lapses = safeCurrent.lapses + 1,
                    nextReviewAt = nowMillis + TEN_MINUTES_MS
                )
            }

            ReviewQuality.HARD -> {
                val hardRaw = computeRawInterval(safeCurrent, ReviewQuality.HARD)
                val newInterval = (if (applyFuzz) applyIntervalFuzz(hardRaw, fuzzSeed) else hardRaw)
                    .coerceIn(1, MAX_INTERVAL_DAYS)
                val newEase = (safeEase - 0.15).coerceIn(MIN_EASE_FACTOR, MAX_EASE_FACTOR)
                SrsState(
                    easeFactor = round2(newEase),
                    intervalDays = newInterval,
                    repetitions = safeCurrent.repetitions.coerceAtLeast(1),
                    lapses = safeCurrent.lapses,
                    nextReviewAt = nowMillis + newInterval * ONE_DAY_MS
                )
            }

            ReviewQuality.GOOD -> {
                val hardFuzzed = computeRawInterval(safeCurrent, ReviewQuality.HARD).let {
                    if (applyFuzz) applyIntervalFuzz(it, fuzzSeed) else it
                }
                val goodRaw = computeRawInterval(safeCurrent, ReviewQuality.GOOD)
                val newInterval = (if (applyFuzz) applyIntervalFuzz(goodRaw, fuzzSeed) else goodRaw)
                    .coerceIn(hardFuzzed, MAX_INTERVAL_DAYS)
                SrsState(
                    easeFactor = round2(safeEase),
                    intervalDays = newInterval,
                    repetitions = safeCurrent.repetitions + 1,
                    lapses = safeCurrent.lapses,
                    nextReviewAt = nowMillis + newInterval * ONE_DAY_MS
                )
            }

            ReviewQuality.EASY -> {
                val hardFuzzed = computeRawInterval(safeCurrent, ReviewQuality.HARD).let {
                    if (applyFuzz) applyIntervalFuzz(it, fuzzSeed) else it
                }
                val goodFuzzed = computeRawInterval(safeCurrent, ReviewQuality.GOOD).let {
                    if (applyFuzz) applyIntervalFuzz(it, fuzzSeed) else it
                }.coerceAtLeast(hardFuzzed)
                val easyRaw = computeRawInterval(safeCurrent, ReviewQuality.EASY)
                val newInterval = (if (applyFuzz) applyIntervalFuzz(easyRaw, fuzzSeed) else easyRaw)
                    .coerceIn(goodFuzzed, MAX_INTERVAL_DAYS)
                val newEase = (safeEase + 0.15).coerceIn(MIN_EASE_FACTOR, MAX_EASE_FACTOR)
                SrsState(
                    easeFactor = round2(newEase),
                    intervalDays = newInterval,
                    repetitions = safeCurrent.repetitions + 1,
                    lapses = safeCurrent.lapses,
                    nextReviewAt = nowMillis + newInterval * ONE_DAY_MS
                )
            }
        }
    }

    fun previewIntervalLabel(current: SrsState, quality: ReviewQuality, lang: AppLang = AppLang.EN): String {
        val next = schedule(current, quality, nowMillis = 0L)
        if (next.intervalDays == 0) return if (lang == AppLang.PL) "10 min" else "10m"
        val days = next.intervalDays
        return when {
            days < 7 -> "${days}d"
            days < 30 -> {
                val weeks = (days / 7.0).roundToInt().coerceAtLeast(1)
                if (lang == AppLang.PL) "${weeks}t" else "${weeks}w"
            }
            days < 365 -> {
                val months = (days / 30.0).roundToInt().coerceAtLeast(1)
                if (lang == AppLang.PL) "${months} mies." else "${months}mo"
            }
            else -> {
                val years = (days / 365.0).roundToInt().coerceAtLeast(1)
                if (lang == AppLang.PL) "${years} r." else "${years}y"
            }
        }
    }

    fun formatDueLabel(nextReviewAt: Long, nowMillis: Long, lang: AppLang = AppLang.EN): String {
        val diff = nextReviewAt - nowMillis
        return when {
            nextReviewAt <= 0L || diff <= 0L -> lang.pick("Teraz", "Due now")
            diff < 60L * 60L * 1000L -> {
                val mins = (diff / 60_000L).coerceAtLeast(1)
                lang.pick("Za $mins min", "In ${mins}m")
            }
            diff < ONE_DAY_MS -> {
                val hrs = (diff / 3_600_000L).coerceAtLeast(1)
                lang.pick("Za ${hrs}g", "In ${hrs}h")
            }
            diff < 30L * ONE_DAY_MS -> {
                val days = (diff / ONE_DAY_MS).coerceAtLeast(1)
                lang.pick("Za ${days}d", "In ${days}d")
            }
            diff < 365L * ONE_DAY_MS -> {
                val months = (diff / (30L * ONE_DAY_MS)).coerceAtLeast(1)
                lang.pick("Za $months mies.", "In ${months}mo")
            }
            else -> {
                val years = (diff / (365L * ONE_DAY_MS)).coerceAtLeast(1)
                lang.pick("Za $years r.", "In ${years}y")
            }
        }
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}

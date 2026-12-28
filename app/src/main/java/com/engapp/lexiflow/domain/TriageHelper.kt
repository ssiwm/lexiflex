package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.AppLang

enum class TriageFilter(val labelPl: String, val labelEn: String) {
    ALL("Wszystkie", "All"),
    UNSEEN("Nowe", "Unseen"),
    TO_LEARN("Do nauki", "To Learn");

    fun label(lang: AppLang): String = lang.pick(labelPl, labelEn)
}

data class TriageUndoSnapshot(
    val wordId: Long,
    val term: String,
    val previousState: String,
    val previousNextReviewAt: Long = 0L,
    val previousIntervalDays: Int = 0,
    val previousRepetitions: Int = 0,
    val awardedPointsDelta: Int = 0,
    val awardedWordsLearnedDelta: Int = 0,
    val filterAtDecision: TriageFilter,
    val recordedEpochDay: Long = java.time.LocalDate.now().toEpochDay()
)

object TriageHelper {

    fun filterEntries(
        orderedEntries: List<VocabEntryEntity>,
        filter: TriageFilter
    ): List<VocabEntryEntity> = when (filter) {
        TriageFilter.ALL -> orderedEntries
        TriageFilter.UNSEEN -> orderedEntries.filter { it.knowledgeState == KnowledgeState.UNSEEN }
        TriageFilter.TO_LEARN -> orderedEntries.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
    }

    /**
     * Returns true when the decided entry stays in the current filtered list,
     * meaning the pager should advance to page + 1.
     * When the entry leaves the filtered list, the next card shifts into the
     * current index automatically, so advancing would skip a card.
     */
    fun shouldAdvancePageAfterDecision(
        filter: TriageFilter,
        targetState: String
    ): Boolean = when (filter) {
        TriageFilter.ALL -> true
        TriageFilter.UNSEEN -> false
        TriageFilter.TO_LEARN -> targetState == KnowledgeState.TO_LEARN
    }

    fun clampPage(currentPage: Int, newSize: Int): Int =
        if (newSize <= 0) 0 else currentPage.coerceIn(0, newSize - 1)
}

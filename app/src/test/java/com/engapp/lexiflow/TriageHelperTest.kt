package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.TriageFilter
import com.engapp.lexiflow.domain.TriageHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TriageHelperTest {

    private fun entry(id: Long, state: String) = VocabEntryEntity(
        id = id,
        term = "word_$id",
        definitionEn = "def",
        translationPl = "pl",
        knowledgeState = state
    )

    @Test
    fun filterEntries_splitsAllUnseenAndToLearn() {
        val list = listOf(
            entry(1, KnowledgeState.UNSEEN),
            entry(2, KnowledgeState.TO_LEARN),
            entry(3, KnowledgeState.KNOWN),
            entry(4, KnowledgeState.UNSEEN),
            entry(5, KnowledgeState.TO_LEARN)
        )
        assertEquals(5, TriageHelper.filterEntries(list, TriageFilter.ALL).size)
        assertEquals(listOf(1L, 4L), TriageHelper.filterEntries(list, TriageFilter.UNSEEN).map { it.id })
        assertEquals(listOf(2L, 5L), TriageHelper.filterEntries(list, TriageFilter.TO_LEARN).map { it.id })
    }

    @Test
    fun shouldAdvancePageAfterDecision_preventsSkippingOnFilteredRemoval() {
        assertTrue(TriageHelper.shouldAdvancePageAfterDecision(TriageFilter.ALL, KnowledgeState.TO_LEARN))
        assertTrue(TriageHelper.shouldAdvancePageAfterDecision(TriageFilter.ALL, KnowledgeState.KNOWN))
        assertFalse(TriageHelper.shouldAdvancePageAfterDecision(TriageFilter.UNSEEN, KnowledgeState.TO_LEARN))
        assertFalse(TriageHelper.shouldAdvancePageAfterDecision(TriageFilter.UNSEEN, KnowledgeState.KNOWN))
        assertTrue(TriageHelper.shouldAdvancePageAfterDecision(TriageFilter.TO_LEARN, KnowledgeState.TO_LEARN))
        assertFalse(TriageHelper.shouldAdvancePageAfterDecision(TriageFilter.TO_LEARN, KnowledgeState.KNOWN))
    }

    @Test
    fun clampPage_handlesEmptyAndShrinkingLists() {
        assertEquals(0, TriageHelper.clampPage(5, 0))
        assertEquals(0, TriageHelper.clampPage(-2, 10))
        assertEquals(2, TriageHelper.clampPage(2, 5))
        assertEquals(3, TriageHelper.clampPage(7, 4))
    }
}

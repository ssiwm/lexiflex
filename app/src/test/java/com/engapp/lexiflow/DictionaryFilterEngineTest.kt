package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.DictFilter
import com.engapp.lexiflow.domain.DictSort
import com.engapp.lexiflow.domain.DictionaryFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class DictionaryFilterEngineTest {

    private val now = 1_798_500_000_000L

    private val entries = listOf(
        VocabEntryEntity(
            id = 1,
            term = "zebra",
            definitionEn = "Striped animal.",
            translationPl = "zebra",
            frequencyRank = 500,
            isFavorite = false,
            userNote = "",
            polishTrap = "False friend warning",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsLapses = 1,
            srsEaseFactor = 2.5,
            srsNextReviewAt = now + 86_400_000L
        ),
        VocabEntryEntity(
            id = 2,
            term = "alpha",
            definitionEn = "First letter.",
            translationPl = "alfa",
            frequencyRank = 10,
            isFavorite = true,
            userNote = "Remember Economist article",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsLapses = 3,
            srsEaseFactor = 1.9,
            srsNextReviewAt = now - 60_000L
        ),
        VocabEntryEntity(
            id = 3,
            term = "middle",
            definitionEn = "Central point.",
            translationPl = "środek",
            frequencyRank = 100,
            isFavorite = false,
            knowledgeState = KnowledgeState.UNSEEN,
            srsLapses = 0,
            srsEaseFactor = 2.5,
            srsNextReviewAt = 0L
        )
    )

    @Test
    fun filtersFavoritesPolishTrapsAndDueSrsAccurately() {
        assertEquals(
            listOf("alpha"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.FAVORITES, DictSort.ALPHA_AZ, now).map { it.term }
        )
        assertEquals(
            listOf("zebra"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.POLISH_TRAPS, DictSort.ALPHA_AZ, now).map { it.term }
        )
        assertEquals(
            listOf("alpha"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.DUE_SRS, DictSort.ALPHA_AZ, now).map { it.term }
        )
    }

    @Test
    fun queryMatchesUserNoteContent() {
        val matches = DictionaryFilterEngine.filterAndSort(entries, "economist", DictFilter.ALL, DictSort.ALPHA_AZ, now)
        assertEquals(listOf("alpha"), matches.map { it.term })
    }

    @Test
    fun allSortModesOrderDeterministically() {
        assertEquals(
            listOf("alpha", "middle", "zebra"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.ALL, DictSort.ALPHA_AZ, now).map { it.term }
        )
        assertEquals(
            listOf("alpha", "middle", "zebra"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.ALL, DictSort.FREQUENCY_RANK, now).map { it.term }
        )
        assertEquals(
            listOf("alpha", "zebra", "middle"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.ALL, DictSort.HARDEST_LAPSES, now).map { it.term }
        )
        assertEquals(
            listOf("alpha", "zebra", "middle"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.ALL, DictSort.DUE_SOONEST, now).map { it.term }
        )
        assertEquals(
            listOf("alpha", "middle", "zebra"),
            DictionaryFilterEngine.filterAndSort(entries, "", DictFilter.ALL, DictSort.FAVORITES_FIRST, now).map { it.term }
        )
    }

    @Test
    fun filtersB1AndB2LevelsAccurately() {
        val mixed = listOf(
            VocabEntryEntity(id = 10, term = "actually", cefrLevel = "B1", definitionEn = "d", translationPl = "t"),
            VocabEntryEntity(id = 11, term = "sensible", cefrLevel = "B2", definitionEn = "d", translationPl = "t"),
            VocabEntryEntity(id = 12, term = "commute", cefrLevel = "B1/B2", definitionEn = "d", translationPl = "t"),
            VocabEntryEntity(id = 13, term = "ubiquitous", cefrLevel = "C1", definitionEn = "d", translationPl = "t")
        )
        assertEquals(
            listOf("actually", "commute"),
            DictionaryFilterEngine.filterAndSort(mixed, "", DictFilter.B1, DictSort.ALPHA_AZ, now).map { it.term }
        )
        assertEquals(
            listOf("commute", "sensible"),
            DictionaryFilterEngine.filterAndSort(mixed, "", DictFilter.B2, DictSort.ALPHA_AZ, now).map { it.term }
        )
    }

    @Test
    fun dictFilterForBandHidesIrrelevantCefrChips() {
        val b12 = DictFilter.forBand(com.engapp.lexiflow.data.local.LevelBand.B1_B2)
        val c12 = DictFilter.forBand(com.engapp.lexiflow.data.local.LevelBand.C1_C2)
        val all = DictFilter.forBand(com.engapp.lexiflow.data.local.LevelBand.ALL)

        org.junit.Assert.assertTrue(DictFilter.B1 in b12 && DictFilter.B2 in b12)
        org.junit.Assert.assertFalse(DictFilter.C1 in b12 || DictFilter.C2 in b12)
        org.junit.Assert.assertTrue(DictFilter.C1 in c12 && DictFilter.C2 in c12)
        org.junit.Assert.assertFalse(DictFilter.B1 in c12 || DictFilter.B2 in c12)
        assertEquals(DictFilter.entries, all)
    }
}

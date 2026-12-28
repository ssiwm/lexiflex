package com.engapp.lexiflow

import com.engapp.lexiflow.commute.CommutePlaylistMode
import com.engapp.lexiflow.commute.CommuteSessionManager
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommuteAndWidgetLogicTest {

    private val now = 1_700_000_000_000L

    private val pool = listOf(
        VocabEntryEntity(id = 1, term = "ubiquitous", entryType = EntryType.WORD, definitionEn = "Everywhere.", translationPl = "wszechobecny", frequencyRank = 1, artAssetKey = "art_ubiquitous", knowledgeState = KnowledgeState.UNSEEN),
        VocabEntryEntity(id = 2, term = "ameliorate", entryType = EntryType.WORD, definitionEn = "Improve.", translationPl = "łagodzić", frequencyRank = 2, knowledgeState = KnowledgeState.TO_LEARN, srsNextReviewAt = now + 86_400_000L),
        VocabEntryEntity(id = 3, term = "commensurate", entryType = EntryType.WORD, definitionEn = "Proportional.", translationPl = "współmierny", frequencyRank = 3, artAssetKey = "art_commensurate", knowledgeState = KnowledgeState.TO_LEARN, srsNextReviewAt = now - 10_000L),
        VocabEntryEntity(id = 4, term = "burn the midnight oil", entryType = EntryType.IDIOM, definitionEn = "Work late.", translationPl = "pracować po nocach", frequencyRank = 4, artAssetKey = "art_midnight_oil", knowledgeState = KnowledgeState.KNOWN),
        VocabEntryEntity(id = 5, term = "iron out", entryType = EntryType.PHRASAL_VERB, definitionEn = "Resolve.", translationPl = "wygładzić", frequencyRank = 5, knowledgeState = KnowledgeState.UNSEEN)
    )

    @Test
    fun buildPlaylistPrioritizesDueItemsInToLearnMode() {
        val list = CommuteSessionManager.buildPlaylist(CommutePlaylistMode.TO_LEARN, pool, nowMillis = now)
        assertEquals(2, list.size)
        assertEquals("commensurate", list[0].term)
        assertEquals("ameliorate", list[1].term)
    }

    @Test
    fun buildPlaylistFallsBackToRankedEntriesWhenNoToLearn() {
        val unseenOnly = pool.filter { it.knowledgeState != KnowledgeState.TO_LEARN }
        val list = CommuteSessionManager.buildPlaylist(CommutePlaylistMode.TO_LEARN, unseenOnly, nowMillis = now)
        assertEquals("ubiquitous", list[0].term)
        assertEquals(unseenOnly.size, list.size)
    }

    @Test
    fun buildPlaylistFiltersIdiomsAndPhrasalsAndShufflesAll() {
        val expr = CommuteSessionManager.buildPlaylist(CommutePlaylistMode.IDIOMS_PHRASALS, pool, nowMillis = now)
        assertEquals(2, expr.size)
        assertTrue(expr.all { it.entryType == EntryType.IDIOM || it.entryType == EntryType.PHRASAL_VERB })

        val shuffled = CommuteSessionManager.buildPlaylist(CommutePlaylistMode.ALL_SHUFFLE, pool, nowMillis = now, seed = 7)
        assertEquals(pool.size, shuffled.size)
        assertEquals(pool.map { it.id }.toSet(), shuffled.map { it.id }.toSet())
    }

    @Test
    fun pickWidgetWordPrioritizesDueThenBespokeAndCyclesWithOffset() {
        val duePick = CommuteSessionManager.pickWidgetWord(pool, offset = 0, dayOfYear = 10, nowMillis = now)
        assertNotNull(duePick)
        assertEquals("commensurate", duePick!!.term)

        val noToLearn = pool.filter { it.knowledgeState != KnowledgeState.TO_LEARN }
        val p0 = CommuteSessionManager.pickWidgetWord(noToLearn, offset = 0, dayOfYear = 0, nowMillis = now)
        val p1 = CommuteSessionManager.pickWidgetWord(noToLearn, offset = 1, dayOfYear = 0, nowMillis = now)
        assertNotNull(p0)
        assertNotNull(p1)
        assertNotEquals(p0!!.id, p1!!.id)
    }

    @Test
    fun buildPlaylistSupportsHardestLeechesAndByTrack() {
        val withLapses = pool.map {
            if (it.id == 2L) it.copy(srsLapses = 4, srsEaseFactor = 1.4)
            else if (it.id == 3L) it.copy(srsLapses = 1, srsEaseFactor = 2.0)
            else it
        }
        val leeches = CommuteSessionManager.buildPlaylist(CommutePlaylistMode.HARDEST_LEECHES, withLapses, nowMillis = now)
        assertEquals(2, leeches.size)
        assertEquals("ameliorate", leeches[0].term)

        val refs = listOf(
            com.engapp.lexiflow.data.local.TrackWordCrossRef("t_exec", 1L),
            com.engapp.lexiflow.data.local.TrackWordCrossRef("t_exec", 5L)
        )
        val byTrack = CommuteSessionManager.buildPlaylist(
            CommutePlaylistMode.BY_TRACK,
            pool,
            nowMillis = now,
            trackId = "t_exec",
            crossRefs = refs
        )
        assertEquals(2, byTrack.size)
        assertEquals(setOf("ubiquitous", "iron out"), byTrack.map { it.term }.toSet())
    }
}

package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.BackupPayload
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.TrackEntity
import com.engapp.lexiflow.data.local.TrackWithProgress
import com.engapp.lexiflow.data.local.UserProfile
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserProfileTest {

    @Test
    fun monogramForHandlesBlankSingleMultiAndPolishNames() {
        assertEquals("LF", ProfileCatalog.monogramFor(""))
        assertEquals("LF", ProfileCatalog.monogramFor("   "))
        assertEquals("Ł", ProfileCatalog.monogramFor("łukasz"))
        assertEquals("MK", ProfileCatalog.monogramFor("michał kowalski"))
        assertEquals("AŚ", ProfileCatalog.monogramFor("  anna   świątek  "))
    }

    @Test
    fun sanitizeProfileValidatesIdsLimitsNameAndTracks() {
        val raw = UserProfile(
            displayName = "   " + "A".repeat(50) + "   ",
            avatarId = "unknown_icon",
            avatarColorKey = "neon_fake",
            levelTarget = "Z9",
            learningGoal = "INVALID",
            focusTrackIds = listOf("cpe_core", "cpe_core", "native_idioms", "executive_business", "law_diplomacy", "academic_rhetoric", "literature_style"),
            preferredPracticeMode = "NOPE",
            onboardingCompleted = true
        )
        val clean = ProfileCatalog.sanitizeProfile(raw)
        assertEquals(32, clean.displayName.length)
        assertEquals("monogram", clean.avatarId)
        assertEquals("purple", clean.avatarColorKey)
        assertEquals("C1_TO_C2", clean.levelTarget)
        assertEquals("FLUENCY", clean.learningGoal)
        assertEquals("ADAPTIVE", clean.preferredPracticeMode)
        assertEquals(5, clean.focusTrackIds.size)
        assertEquals(listOf("cpe_core", "native_idioms", "executive_business", "law_diplomacy", "academic_rhetoric"), clean.focusTrackIds)
        assertEquals(true, clean.onboardingCompleted)
    }

    @Test
    fun prioritizeTracksMovesFocusTracksToFrontInOrder() {
        val tracks = listOf(
            TrackWithProgress(TrackEntity("t1", "One", ""), 10, 0, 0),
            TrackWithProgress(TrackEntity("t2", "Two", ""), 10, 0, 0),
            TrackWithProgress(TrackEntity("t3", "Three", ""), 10, 0, 0),
            TrackWithProgress(TrackEntity("t4", "Four", ""), 10, 0, 0)
        )
        val ordered = ProfileCatalog.prioritizeTracks(tracks, listOf("t4", "t2"))
        assertEquals(listOf("t4", "t2", "t1", "t3"), ordered.map { it.track.id })
    }

    @Test
    fun backupPayloadSupportsLegacyAndProfileJson() {
        val gson = Gson()
        val legacyJson = """{"version":1,"exportedAt":123,"entries":[],"tracks":[]}"""
        val legacy = gson.fromJson(legacyJson, BackupPayload::class.java)
        assertNull(legacy.profile)

        val p = UserProfile(displayName = "Michał", avatarId = "rocket", onboardingCompleted = true)
        val v2 = BackupPayload(version = 2, profile = p)
        val roundTrip = gson.fromJson(gson.toJson(v2), BackupPayload::class.java)
        assertEquals("Michał", roundTrip.profile?.displayName)
        assertEquals("rocket", roundTrip.profile?.avatarId)
        assertEquals(true, roundTrip.profile?.onboardingCompleted)
    }

    @Test
    fun levelBandDefaultsMatchesEntriesAndTracksCleanly() {
        val b1b2 = com.engapp.lexiflow.data.local.LevelBand.B1_B2
        val c1c2 = com.engapp.lexiflow.data.local.LevelBand.C1_C2
        val all = com.engapp.lexiflow.data.local.LevelBand.ALL

        assertEquals(b1b2, com.engapp.lexiflow.data.local.LevelBand.defaultForLevelTarget("B1_TO_B2"))
        assertEquals(all, com.engapp.lexiflow.data.local.LevelBand.defaultForLevelTarget("B2_TO_C1"))
        assertEquals(c1c2, com.engapp.lexiflow.data.local.LevelBand.defaultForLevelTarget("C1_TO_C2"))
        assertEquals(c1c2, com.engapp.lexiflow.data.local.LevelBand.defaultForLevelTarget("C2_MASTERY"))

        val b1Word = com.engapp.lexiflow.data.local.VocabEntryEntity(id = 1, term = "sensible", cefrLevel = "B1", definitionEn = "d", translationPl = "t")
        val c1Word = com.engapp.lexiflow.data.local.VocabEntryEntity(id = 2, term = "ubiquitous", cefrLevel = "C1", definitionEn = "d", translationPl = "t")
        val customWord = com.engapp.lexiflow.data.local.VocabEntryEntity(id = 3, term = "custom", cefrLevel = "C1", definitionEn = "d", translationPl = "t", isCustom = true)

        assertEquals(true, b1b2.matchesEntry(b1Word))
        assertEquals(false, b1b2.matchesEntry(c1Word))
        assertEquals(true, b1b2.matchesEntry(customWord))
        assertEquals(false, c1c2.matchesEntry(b1Word))
        assertEquals(true, c1c2.matchesEntry(c1Word))
        assertEquals(true, all.matchesEntry(b1Word))
        assertEquals(true, all.matchesEntry(c1Word))

        val bTrack = TrackEntity(id = "b1_b2_core", title = "B", description = "", levelRange = "B1–B2")
        val cTrack = TrackEntity(id = "cpe_core", title = "C", description = "", levelRange = "C1–C2")
        assertEquals(true, b1b2.matchesTrack(bTrack))
        assertEquals(false, b1b2.matchesTrack(cTrack))
        assertEquals(false, c1c2.matchesTrack(bTrack))
        assertEquals(true, c1c2.matchesTrack(cTrack))
        assertEquals(true, all.matchesTrack(bTrack))
        assertEquals(true, all.matchesTrack(cTrack))

        val sanitized = ProfileCatalog.sanitizeProfile(UserProfile(levelTarget = "B1_TO_B2", activeLevelBand = "INVALID"))
        assertEquals("B1_TO_B2", sanitized.levelTarget)
        assertEquals("B1_B2", sanitized.activeLevelBand)

        val fceTrack = TrackEntity(id = "fce_core", title = "FCE Core", description = "", levelRange = "B1–B2", isBuiltIn = true)
        val bridgeTrack = TrackEntity(id = "b1_b2_bridge", title = "Bridge", description = "", levelRange = "C1–C2", isBuiltIn = true)
        assertEquals(true, b1b2.matchesTrack(fceTrack))
        assertEquals(false, c1c2.matchesTrack(fceTrack))
        assertEquals(false, b1b2.matchesTrack(bridgeTrack))
        assertEquals(true, c1c2.matchesTrack(bridgeTrack))
    }
}

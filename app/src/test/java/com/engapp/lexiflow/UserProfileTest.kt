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
}

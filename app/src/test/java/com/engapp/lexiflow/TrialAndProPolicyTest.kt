package com.engapp.lexiflow

import com.engapp.lexiflow.domain.ProAccessState
import com.engapp.lexiflow.domain.TrialAndProPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrialAndProPolicyTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val hourMs = 60L * 60L * 1000L
    private val t0 = 1_800_000_000_000L

    @Test
    fun freshInstall_startsWithSevenDayTrial() {
        val state = TrialAndProPolicy.evaluate(
            isProUnlocked = false,
            trialStartedAtMs = 0L,
            lastSeenAtMs = 0L,
            nowMs = t0
        )
        assertTrue(state is ProAccessState.TrialActive)
        val active = state as ProAccessState.TrialActive
        assertEquals(7, active.daysRemaining)
        assertEquals(168, active.hoursRemaining)
        assertEquals(t0 + 7 * dayMs, active.trialEndsAtMs)
        assertTrue(TrialAndProPolicy.hasFullAccess(state))
    }

    @Test
    fun midTrial_reportsRoundedUpRemainingDaysAndHours() {
        val now = t0 + 4 * dayMs + 2 * hourMs // 2d 22h remaining -> 3 days left
        val state = TrialAndProPolicy.evaluate(
            isProUnlocked = false,
            trialStartedAtMs = t0,
            lastSeenAtMs = now,
            nowMs = now
        )
        assertTrue(state is ProAccessState.TrialActive)
        val active = state as ProAccessState.TrialActive
        assertEquals(3, active.daysRemaining)
        assertEquals(70, active.hoursRemaining)
        assertTrue(TrialAndProPolicy.hasFullAccess(state))
    }

    @Test
    fun clockRewindProtection_usesLastSeenAtMs() {
        val lastSeen = t0 + 7 * dayMs + 1000L // already expired
        val rewoundNow = t0 + 1 * dayMs // user turned clock back 6 days
        val state = TrialAndProPolicy.evaluate(
            isProUnlocked = false,
            trialStartedAtMs = t0,
            lastSeenAtMs = lastSeen,
            nowMs = rewoundNow
        )
        assertTrue(state is ProAccessState.TrialExpired)
        assertFalse(TrialAndProPolicy.hasFullAccess(state))
    }

    @Test
    fun exactExpiryBoundary_locksAccess() {
        val justBefore = TrialAndProPolicy.evaluate(
            isProUnlocked = false,
            trialStartedAtMs = t0,
            lastSeenAtMs = t0 + 7 * dayMs - 1L,
            nowMs = t0 + 7 * dayMs - 1L
        )
        assertTrue(justBefore is ProAccessState.TrialActive)
        assertEquals(1, (justBefore as ProAccessState.TrialActive).daysRemaining)
        assertEquals(1, justBefore.hoursRemaining)

        val exact = TrialAndProPolicy.evaluate(
            isProUnlocked = false,
            trialStartedAtMs = t0,
            lastSeenAtMs = t0 + 7 * dayMs,
            nowMs = t0 + 7 * dayMs
        )
        assertTrue(exact is ProAccessState.TrialExpired)
        assertFalse(TrialAndProPolicy.hasFullAccess(exact))
    }

    @Test
    fun proUnlocked_alwaysGrantsFullAccessEvenAfterTrialExpiry() {
        val state = TrialAndProPolicy.evaluate(
            isProUnlocked = true,
            trialStartedAtMs = t0,
            lastSeenAtMs = t0 + 365 * dayMs,
            nowMs = t0 + 365 * dayMs
        )
        assertEquals(ProAccessState.ProUnlocked, state)
        assertTrue(TrialAndProPolicy.hasFullAccess(state))
    }

    @Test
    fun routePolicy_keepsCoreRoutesFreeAndGatesPremiumModules() {
        assertTrue(TrialAndProPolicy.isRouteFreeAfterTrial("learn"))
        assertTrue(TrialAndProPolicy.isRouteFreeAfterTrial("dictionary"))
        assertTrue(TrialAndProPolicy.isRouteFreeAfterTrial("word/42"))
        assertTrue(TrialAndProPolicy.isRouteFreeAfterTrial("settings"))
        assertTrue(TrialAndProPolicy.isRouteFreeAfterTrial("profile"))
        assertTrue(TrialAndProPolicy.isRouteFreeAfterTrial("onboarding"))
        assertTrue(TrialAndProPolicy.isRouteFreeAfterTrial("pro_unlock"))

        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("reviews"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("tracks"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("track/cpe_core"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("idioms"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("phrasals"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("srs_session?mode=ADAPTIVE"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("triage_session?wordId=-1"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("quiz_arena?daily=true"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("polish_traps_quiz"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("audio_commute"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("article_reader"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("writing?wordId=-1"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("roleplay"))
        assertFalse(TrialAndProPolicy.isRouteFreeAfterTrial("art_studio"))
    }
}

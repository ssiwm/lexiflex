package com.engapp.lexiflow

import com.engapp.lexiflow.domain.PlaybackGenTracker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BritishAudioPlayerTest {

    @Test
    fun playbackGenTracker_keepsActiveSpeakCurrentUntilSupersededOrStopped() {
        val tracker = PlaybackGenTracker()

        val firstGen = tracker.nextSpeakGen()
        assertTrue("Fresh speak gen must be current (P0-1 regression guard)", tracker.isCurrent(firstGen))

        val secondGen = tracker.nextSpeakGen()
        assertFalse("Earlier speak gen must be superseded by newer call", tracker.isCurrent(firstGen))
        assertTrue("Newer speak gen must remain current", tracker.isCurrent(secondGen))

        tracker.invalidateAll()
        assertFalse("stop()/clearAudioCache() must invalidate active speak gen", tracker.isCurrent(secondGen))

        val thirdGen = tracker.nextSpeakGen()
        assertTrue("Speak gen after stop() must immediately be current again", tracker.isCurrent(thirdGen))
    }
}

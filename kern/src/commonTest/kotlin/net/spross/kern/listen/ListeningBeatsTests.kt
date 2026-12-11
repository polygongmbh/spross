package net.spross.kern.listen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.catalog.AudioCapability

/** Whether the mode is offered, and where a bedtime ends a run. */
class ListeningBeatsTests {

    /** The seam ends the run only once a bedtime has arrived; a run with none laps on. */
    @Test
    fun onlyAnArrivedBedtimeEndsTheRunAtTheSeam() {
        assertEquals(ListeningSeam.Advance, listeningSeam(null))
        assertEquals(ListeningSeam.Advance, listeningSeam(60_000L))
        assertEquals(ListeningSeam.End, listeningSeam(0L))
    }

    /** Offered over a box with words where both sides of a turn can be heard, and nowhere else. */
    @Test
    fun listeningIsOfferedOnlyWhereBothSidesCanBeHeard() {
        assertTrue(listeningOffered(true, AudioCapability.VoiceOnly, AudioCapability.RecordingsOnly))
        assertFalse(listeningOffered(true, AudioCapability.VoiceOnly, AudioCapability.None))
        assertFalse(listeningOffered(false, AudioCapability.Both, AudioCapability.Both))
    }
}

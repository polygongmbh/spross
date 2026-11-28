package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whether a word may be said, and which branch says it. */
class SoundGateTest {

    /**
     * RULE: the mute holds autoplay and nothing the learner asked for;
     * a screen reader holds every word the screen would be talked over by.
     */
    @Test
    fun aMutedLearnerHoldsAutoplayButNotATap() {
        assertTrue(PronounceTrigger.Auto.held(muted = true, readsScreenAloud = false))
        assertFalse(PronounceTrigger.Tap.held(muted = true, readsScreenAloud = true))
        assertFalse(PronounceTrigger.Essential.held(muted = true, readsScreenAloud = false))
        assertTrue(PronounceTrigger.Essential.held(muted = false, readsScreenAloud = true))
        assertFalse(PronounceTrigger.Listening.held(muted = true, readsScreenAloud = true))
    }

    @Test
    fun aPreferredVoiceSpeaksOverARecording() {
        val branch = soundBranch(prefersSpeech = true, recordingOnly = false, hasVoice = true, hasRecording = true)
        assertEquals(SoundBranch.Speech, branch)
    }

    @Test
    fun otherwiseTheRecordingAnswers() {
        val branch = soundBranch(prefersSpeech = false, recordingOnly = false, hasVoice = true, hasRecording = true)
        assertEquals(SoundBranch.Recording, branch)
    }

    @Test
    fun theVoiceCoversAWordNoRecordingMatched() {
        val branch = soundBranch(prefersSpeech = false, recordingOnly = false, hasVoice = true, hasRecording = false)
        assertEquals(SoundBranch.Speech, branch)
    }

    /** The credits screen plays the file it credits, whatever the learner prefers. */
    @Test
    fun theCreditsRecordingOnlyAskKeepsTheRecording() {
        val branch = soundBranch(prefersSpeech = true, recordingOnly = true, hasVoice = true, hasRecording = true)
        assertEquals(SoundBranch.Recording, branch)
    }
}

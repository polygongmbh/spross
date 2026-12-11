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
        assertFalse(PronounceTrigger.Tap.held(muted = true, readsScreenAloud = false))
        assertTrue(PronounceTrigger.Essential.held(muted = false, readsScreenAloud = true))
    }

    /**
     * A preferred voice speaks over a recording, otherwise the recording answers and the voice
     * covers a word none matched; the credits screen plays the file it credits, whatever the preference.
     */
    @Test
    fun theRecordingAnswersUnlessSpeechIsPreferredOrNothingWasRecorded() {
        fun branch(prefersSpeech: Boolean, recordingOnly: Boolean = false, hasRecording: Boolean = true) =
            soundBranch(prefersSpeech = prefersSpeech, recordingOnly = recordingOnly, hasVoice = true, hasRecording = hasRecording)
        assertEquals(SoundBranch.Speech, branch(prefersSpeech = true))
        assertEquals(SoundBranch.Recording, branch(prefersSpeech = false))
        assertEquals(SoundBranch.Speech, branch(prefersSpeech = false, hasRecording = false))
        assertEquals(SoundBranch.Recording, branch(prefersSpeech = true, recordingOnly = true))
    }
}

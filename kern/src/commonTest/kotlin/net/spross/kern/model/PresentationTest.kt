package net.spross.kern.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which role a review asks in. */
class PresentationTest {

    // A word never seen cannot be produced: its first exposure shows it.
    @Test
    fun firstExposureIsAlwaysRecognition() {
        assertEquals(PresentationRole.Recognize, presentationRole(0, arrived = true, audible = true))
    }

    // A word missed in Produce is asked next by the easier question, whichever cycle it is in.
    @Test
    fun recognitionFollowsEveryProduction() {
        for (arrived in listOf(false, true)) {
            for (count in 1..12) {
                if (presentationRole(count, arrived, audible = true) != PresentationRole.Produce) continue
                assertEquals(
                    PresentationRole.Recognize,
                    presentationRole(count + 1, arrived, audible = true),
                    "arrived $arrived, count $count",
                )
            }
        }
    }

    // A device that cannot play sound never asks by ear.
    @Test
    fun aSilentDeviceNeverAsksByEar() {
        val roles = (0..14).map { presentationRole(it, arrived = true, audible = false) }
        assertTrue(PresentationRole.Hear !in roles, "roles $roles")
    }
}

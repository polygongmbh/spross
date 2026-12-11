package net.spross.kern.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which role a review asks in. */
class PresentationTest {

    // A word never seen cannot be produced: its first exposure shows it.
    @Test
    fun firstExposureIsAlwaysRecognition() {
        for (id in listOf("w01", "w02")) {
            assertEquals(PresentationRole.Recognize, presentationRole(id, 0, arrived = true, audible = true))
        }
    }

    // A device that cannot play sound never asks by ear.
    @Test
    fun aSilentDeviceNeverAsksByEar() {
        for (id in listOf("w01", "w02")) {
            val roles = (0..14).map { presentationRole(id, it, arrived = true, audible = false) }
            assertTrue(PresentationRole.Hear !in roles, "card: $id, roles $roles")
        }
    }
}

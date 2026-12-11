package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Exposure: a suspended word stays out of sight. */
class ExposureTests {
    private val now = Box.day1

    @Test
    fun suspendedCardsAreExcluded() {
        var state = Box.state(listOf(Box.word(1), Box.word(2)))
        state = Box.inject(state, Box.sched("w01", stability = 4.0, dueMillis = now, lastReviewMillis = now, suspended = true))
        state = Box.inject(state, Box.sched("w02", stability = 4.0, dueMillis = now, lastReviewMillis = now))

        val ids = Exposure.exposureCards(state, limit = 10).map { it.id }
        assertFalse("w01" in ids)
        assertTrue("w02" in ids)
    }
}

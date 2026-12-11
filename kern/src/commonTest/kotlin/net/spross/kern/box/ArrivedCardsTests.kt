package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals

/** `BoxEngine.arrivedCardIds` — the drill's word supply: what the shelf holds and what falls off it. */
class ArrivedCardsTests {
    private val now = Box.day1

    private fun growing(cardId: String, stability: Double, suspended: Boolean = false) =
        Box.sched(cardId, stability = stability, dueMillis = Box.plusDays(now, 3.0), lastReviewMillis = now, suspended = suspended)

    @Test
    fun aGrownWordArrivesAndAFreshOrSuspendedOneDoesNot() {
        var state = Box.state((1..3).map { Box.word(it) })
        state = Box.inject(state, growing("w01", stability = 40.0))
        state = Box.inject(state, growing("w02", stability = 1.0))
        state = Box.inject(state, growing("w03", stability = 40.0, suspended = true))

        assertEquals(listOf("w01"), BoxEngine.arrivedCardIds(state))
    }
}

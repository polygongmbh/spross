package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState

/** Whether a round can be opened at all. */
class SessionOfferTests {
    private val now = Box.day1

    private fun state(due: Int, ahead: Int, catalog: Int): BoxState =
        Box.scenario(catalog, due = due, later = ahead, config = Box.config())

    /** Nothing composed and nothing due: the day has nothing to offer. */
    @Test
    fun anEmptyBoxOffersNothing() {
        assertFalse(SessionOffers.offer(Box.state(emptyList()), now, Box.TZ).hasRound)
        assertTrue(SessionOffers.offer(state(0, 0, 30), now, Box.TZ).hasRound)
    }

    /**
     * A round the learner asks for reaches ahead of a due time, so a caught-up box still has
     * one in it. Only a box with nothing left at all answers no.
     */
    @Test
    fun anAskedForRoundOutlastsACaughtUpBox() {
        assertTrue(SessionOffers.canPracticeMore(state(due = 0, ahead = 4, catalog = 4), now, Box.TZ))
        assertFalse(SessionOffers.canPracticeMore(Box.state(emptyList()), now, Box.TZ))
    }
}

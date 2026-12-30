package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.Rating
import net.spross.kern.session.SessionComposer.NEW_CARDS_PER_ROUND

/** Growth: what a round may introduce, and queue — everything in cards. */
class BoxGrowthTests {
    private val now = Box.day1

    @Test
    fun dayOneOffersARoundsWorthOfNewWords() {
        val state = Box.state((1..10).map { Box.word(it) })
        assertEquals(NEW_CARDS_PER_ROUND, Box.candidates(state).newCards.size)
    }

    @Test
    fun theNextRoundStartsWhereThisOneStopped() {
        var state = Box.state((1..20).map { Box.word(it) })
        val first = Box.candidates(state).newCards
        for (id in first) {
            state = Box.answered(state, id, Rating.Good, now)
        }
        assertTrue(Box.candidates(state).newCards.none { it in first })
    }

    /** A box far behind still grows: the reserve keeps a busy box from stalling (`docs/growth-evidence.md`). */
    @Test
    fun aDeepBacklogStillOffersNewWords() {
        var state = Box.state((1..70).map { Box.word(it) })
        for (n in 1..60) {
            state = Box.inject(
                state,
                Box.sched(Box.id(n), dueMillis = now - n * 60_000L, lastReviewMillis = Box.plusDays(now, -1.0)),
            )
        }
        assertTrue(Box.candidates(state).newCards.isNotEmpty())
    }

    @Test
    fun aQueuedWordLeadsTheRound() {
        val state = BoxEngine.queue(Box.state((1..20).map { Box.word(it) }), listOf("w15"), Box.day1)
        assertEquals("w15", Box.candidates(state).newCards.first())
    }

    @Test
    fun aQueuedPhraseSendsItsComponentsFirstAndStaysOutWhileLocked() {
        val state = BoxEngine.queue(
            Box.state((1..10).map { Box.word(it) } + Box.phrase("p1", components = listOf("w08", "w09"))),
            listOf("p1"),
            Box.day1,
        )
        val round = Box.candidates(state).newCards
        assertEquals(setOf("w08", "w09"), round.take(2).toSet())
        assertTrue("p1" !in round)
    }

    @Test
    fun unqueueTakesAQueuedWordBackOut() {
        var state = Box.state((1..3).map { Box.word(it) })
        state = BoxEngine.queue(state, listOf("w01", "w02"), Box.day1)

        state = BoxEngine.unqueue(state, "w01", Box.day1)
        assertEquals(listOf("w02"), state.queued)
    }

    @Test
    fun unqueueAreaTakesOutOnlyThatAreasQueuedCards() {
        var state = Box.state(
            (1..3).map { Box.word(it, area = "kitchen") } + Box.word(4, area = "office"),
        )
        state = BoxEngine.queue(state, listOf("w01", "w03", "w04"), Box.day1)

        state = BoxEngine.unqueueArea(state, "kitchen", Box.day1)
        assertEquals(listOf("w04"), state.queued)
    }
}

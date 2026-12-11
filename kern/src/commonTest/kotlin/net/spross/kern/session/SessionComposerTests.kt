package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.model.Rating

/** Session composition: the growth reserve, when a day is done, the short round, determinism. */
class SessionComposerTests {
    private val now = Box.day1

    /** A backlog bigger than the round still leaves room for growth. */
    @Test
    fun slotReservationForGrowth() {
        val plan = SessionComposer.composeSession(Box.backlogged(), now, Box.TZ)
        assertTrue(plan.newCards.isNotEmpty())
        assertEquals(Box.config().sessionCap, plan.reviews.size + plan.newCards.size)
    }

    @Test
    fun determinismRegardlessOfInputOrder() {
        val cards = (1..30).map { Box.word(it, area = if (it % 2 == 0) "b" else "a") }
        assertEquals(
            SessionComposer.composeSession(Box.state(cards), now, Box.TZ),
            SessionComposer.composeSession(Box.state(cards.shuffled()), now, Box.TZ),
        )
    }

    @Test
    fun theRoundReachesPastTomorrowOnlyWhenNothingElseFillsIt() {
        // Catalog exhausted and nothing due until day five: rather than an empty screen,
        // the round pulls those forward. The niche case, never the everyday one.
        val plan = SessionComposer.composeSession(
            Box.scenario(catalog = 5, soon = 0, later = 5),
            now,
            Box.TZ,
        )
        assertEquals(5, plan.ahead.size)
    }

    /**
     * A day the learner has not really worked is never closed: nothing due plus nothing
     * done means a round, not a finish line. A round's worth of answers is the bar —
     * one tap is not, or a day nobody had worked would close.
     *
     * Nothing comes back for days in this box, so a worked day genuinely has nothing left.
     */
    @Test
    fun aDayIsOnlyDoneOnceARoundsWorthIsDone() {
        val state = Box.scenario(catalog = 30, soon = 0, later = 5)
        val floor = SessionComposer.SESSION_FLOOR_CARDS

        val barelyStarted = Box.workedToday(state, 1, now)
        assertEquals(floor, SessionComposer.composeSession(barelyStarted, now, Box.TZ).cardCount)

        val worked = Box.workedToday(state, floor, now)
        assertTrue(SessionComposer.composeSession(worked, now, Box.TZ).isEmpty)
        // …and the next day opens with a round again.
        val tomorrow = Box.plusDays(now, 1.0)
        assertTrue(SessionComposer.composeSession(worked, tomorrow, Box.TZ).cardCount > 0)
    }

    /**
     * A word missed minutes ago sits on a learning step and comes back in minutes — the
     * day's own unfinished business — so the round is composed rather than withheld.
     */
    @Test
    fun aWordComingBackKeepsTheDayOpen() {
        val worked = Box.workedToday(Box.scenario(catalog = 30, soon = 3, later = 0), SessionComposer.SESSION_FLOOR_CARDS, now)
        assertTrue(SessionComposer.composeSession(worked, now, Box.TZ).ahead.isNotEmpty())
    }

    /**
     * The short round is due work alone, and leads with the same cards the full one does, in
     * the same order — it is the round the card promised, stopped early, never a different pile
     * of words. The first sights and pull-aheads it drops are exactly what a learner short on
     * time did not sit down for.
     */
    @Test
    fun aShortRoundIsThePromisedRoundStoppedEarly() {
        val state = Box.backlogged()
        val full = SessionComposer.composeSession(state, now, Box.TZ)
        val short = SessionComposer.composeShortRound(state, now, Box.TZ)
        assertEquals(full.reviews.take(SessionComposer.SHORT_ROUND_CARDS), short.queue)
    }

    /**
     * A short round is still a round's worth, so the day it works is a worked one — a mini
     * round that quietly failed to pay for the streak would be a trap, not an offer.
     */
    @Test
    fun aShortRoundStillClosesTheDay() {
        // A box holding exactly a short round and nothing behind it: answering it is the
        // whole day, so the day has to read as done afterwards.
        val cards = SessionComposer.SHORT_ROUND_CARDS
        val state = Box.scenario(catalog = cards, due = cards)
        val short = SessionComposer.composeShortRound(state, now, Box.TZ)
        assertEquals(SessionComposer.SHORT_ROUND_CARDS, short.cardCount)

        var answered = state
        for (cardId in short.queue) {
            answered = BoxEngine.answer(answered, cardId, Rating.Good, now)
        }
        assertTrue(SessionComposer.composeSession(answered, now, Box.TZ).isEmpty)
    }

    /** The round cap is what keeps a rested box from arriving as one wall of first sights. */
    @Test
    fun growthNeverExceedsARoundsWorthOfNewCards() {
        val restedBox = Box.state((1..40).map { Box.word(it) })
        assertEquals(
            SessionComposer.NEW_CARDS_PER_ROUND,
            SessionComposer.composeSession(restedBox, now, Box.TZ).newCount,
        )
    }
}

package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.model.Rating

/** Session composition: caps, ordering, growth reserve, the quiet-day balance, determinism. */
class SessionComposerTests {
    private val now = Box.day1

    private fun id(n: Int) = Box.id(n)

    /** A backlog bigger than the round still leaves room for growth, filled in seed order. */
    @Test
    fun slotReservationForGrowth() {
        val plan = SessionComposer.composeSession(Box.backlogged(), now, Box.TZ)
        assertTrue(plan.newCards.isNotEmpty())
        assertEquals(Box.config().sessionCap, plan.reviews.size + plan.newCards.size)
        assertEquals((41 until 41 + plan.newCards.size).map { "w$it" }, plan.newCards)
    }

    /**
     * Whole overdue DAYS are drained in order; the shuffle inside a day is
     * [net.spross.kern.box.DueOrderTests]' subject, so this pins the buckets.
     */
    @Test
    fun reviewsDrainTheOldestDueDayFirst() {
        // 40 dues span three days back from noon: w37..w40, then w13..w36, then w01..w12.
        val plan = SessionComposer.composeSession(Box.backlogged(), now, Box.TZ)
        assertEquals(setOf("w37", "w38", "w39", "w40"), plan.reviews.take(4).toSet())
        val secondDay = (13..36).map { "w$it" }.toSet()
        assertTrue(plan.reviews.drop(4).all { it in secondDay })
    }

    @Test
    fun noReservationWithoutNewWork() {
        // Every card already scheduled → nothing to introduce → reviews take the whole cap.
        val plan = SessionComposer.composeSession(Box.backlogged(spare = 0), now, Box.TZ)
        assertEquals(Box.config().sessionCap, plan.reviews.size)
        assertTrue(plan.newCards.isEmpty())
        assertTrue(plan.unlockedPhrases.isEmpty())
    }

    @Test
    fun determinismRegardlessOfInputOrder() {
        val cards = (1..30).map { Box.word(it, area = if (it % 2 == 0) "b" else "a") }
        val plan1 = SessionComposer.composeSession(Box.state(cards), now, Box.TZ)
        val plan2 = SessionComposer.composeSession(Box.state(cards), now, Box.TZ)
        val plan3 = SessionComposer.composeSession(Box.state(cards.shuffled()), now, Box.TZ)
        assertEquals(plan1, plan2)
        assertEquals(plan1, plan3)
        assertEquals(Box.stamp, plan1.joinStamp)
    }

    @Test
    fun aQuietDayMixesPullAheadsWithMoreNewWords() {
        // Cards coming due inside tomorrow are pulled forward beside the new words,
        // so the round is a mix rather than a wall of first sights.
        val plan = SessionComposer.composeSession(Box.scenario(catalog = 30, soon = 5, later = 0), now, Box.TZ)
        assertTrue(plan.reviews.isEmpty())
        assertTrue(plan.ahead.isNotEmpty())
        assertTrue(plan.newCount > plan.ahead.size, "the pull-aheads supplement the new words, never lead")
        assertEquals(SessionComposer.SESSION_FLOOR_CARDS, plan.cardCount)
    }

    @Test
    fun nothingDueTomorrowMeansNewWordsAlone() {
        // Nothing coming due inside tomorrow also means nothing was recently missed —
        // there is no warm-up to offer, so the round is new words.
        val plan = SessionComposer.composeSession(Box.scenario(catalog = 30, soon = 0, later = 5), now, Box.TZ)
        assertTrue(plan.ahead.isEmpty())
        assertEquals(SessionComposer.NEW_CARDS_PER_ROUND, plan.newCount)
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
        assertEquals(0, plan.newCount)
        assertEquals(5, plan.ahead.size)
        assertEquals(5, plan.cardCount)
    }

    @Test
    fun theFloorTakesWhatTheBoxHasAndNeverInventsWork() {
        // Three active cards and nothing unseen left: three is the whole round.
        val plan = SessionComposer.composeSession(Box.scenario(catalog = 3, soon = 3, later = 0), now, Box.TZ)
        assertEquals(0, plan.newCount)
        assertEquals(3, plan.ahead.size)
        // An empty box stays empty: "come back later" is a real answer.
        val nothing = SessionComposer.composeSession(Box.state(emptyList()), now, Box.TZ)
        assertTrue(nothing.isEmpty)
        assertTrue(nothing.ahead.isEmpty())
    }

    /**
     * A day the learner has not really worked is never closed: nothing due plus nothing
     * done means a round, not a finish line. A round's worth of answers is the bar —
     * one tap is not, or a day nobody had worked would close.
     *
     * Nothing comes back for days in this box, so a worked day genuinely has nothing left;
     * a word returning within hours is the other half of the rule ([aWordComingBackKeepsTheDayOpen]).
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
     * day's own unfinished business. Calling that day finished is a claim the scheduler
     * overturns by itself a moment later, so the round is composed rather than withheld.
     *
     * And it is an ORDINARY round: the returning words lead, the floor tops it up with
     * pull-aheads as on any short day, and growth resumes with it. Nothing here is a
     * special case except the question of whether the day is over.
     */
    @Test
    fun aWordComingBackKeepsTheDayOpen() {
        val worked = Box.workedToday(Box.scenario(catalog = 30, soon = 3, later = 0), SessionComposer.SESSION_FLOOR_CARDS, now)
        val plan = SessionComposer.composeSession(worked, now, Box.TZ)
        assertTrue(plan.ahead.isNotEmpty())
        assertTrue(plan.newCount > 0, "growth resumes with it")
        assertEquals(SessionComposer.SESSION_FLOOR_CARDS, plan.cardCount)
    }

    @Test
    fun aCardADayOutLeavesAWorkedDayClosed() {
        // The span is what makes a card today's, not the calendar: twenty hours out is
        // past any sitting the learner is still in, however the date happens to fall.
        var state = Box.state((1..30).map { Box.word(it) })
        state = Box.inject(
            state,
            Box.sched("w01", dueMillis = Box.plusSeconds(now, 20 * 3_600L), lastReviewMillis = now),
        )
        val worked = Box.workedToday(state, SessionComposer.SESSION_FLOOR_CARDS, now)
        assertTrue(SessionComposer.composeSession(worked, now, Box.TZ).isEmpty)
    }

    /**
     * A finished day composes nothing at all — not even words the learner queued. Queuing IS
     * an explicit ask, which is why it is answered by the round the learner opens rather than
     * by a round appearing behind a screen that says the day is over.
     */
    @Test
    fun wordsQueuedOnAFinishedDayWaitForTheRoundTheLearnerOpens() {
        val state = BoxEngine.queue(Box.scenario(catalog = 30, soon = 0, later = 5), listOf("w20"))
        val worked = Box.workedToday(state, SessionComposer.SESSION_FLOOR_CARDS, now)
        assertTrue(SessionComposer.composeSession(worked, now, Box.TZ).isEmpty)
        assertEquals("w20", SessionComposer.composeRound(worked, now, Box.TZ).newCards.first())
    }

    /**
     * A round asked for on a finished day is a whole one: the tomorrow reservation docks the
     * new-word budget for pull-aheads, so a round that skipped the fill would serve a handful of
     * first sights, no recall, under the floor.
     */
    @Test
    fun anAskedForRoundOnAFinishedDayStillReachesTheFloor() {
        // Three cards back tomorrow but past the returning span — the shape of a box worked
        // this morning.
        var state = Box.state((1..30).map { Box.word(it) })
        listOf(15L, 18L, 20L).forEachIndexed { i, hours ->
            state = Box.inject(
                state,
                Box.sched(
                    id(i + 1),
                    stability = 0.5,
                    dueMillis = Box.plusSeconds(now, hours * 3_600),
                    lastReviewMillis = Box.plusDays(now, -1.0),
                ),
            )
        }
        val queued = BoxEngine.queue(state, (20..26).map { id(it) })
        val worked = Box.workedToday(queued, SessionComposer.SESSION_FLOOR_CARDS, now)
        assertTrue(SessionComposer.composeSession(worked, now, Box.TZ).isEmpty)

        val round = SessionComposer.composeRound(worked, now, Box.TZ)
        assertTrue(round.ahead.isNotEmpty() && round.newCount > 0)
        assertEquals(SessionComposer.SESSION_FLOOR_CARDS, round.cardCount)
    }

    @Test
    fun aBackloggedRoundPullsNothingForward() {
        assertTrue(SessionComposer.composeSession(Box.backlogged(), now, Box.TZ).ahead.isEmpty())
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

    /**
     * Offered only where the two rounds are really different: a round at the floor IS the short
     * round, and a second button handing over what the first one does is a choice for nothing.
     */
    @Test
    fun onlyALongRoundHasSomethingToShorten() {
        assertEquals(
            SessionComposer.SHORT_ROUND_CARDS,
            SessionComposer.shortRoundSize(SessionComposer.composeSession(Box.backlogged(), now, Box.TZ)),
        )
        val quiet = SessionComposer.composeSession(Box.scenario(catalog = 30, soon = 5, later = 0), now, Box.TZ)
        assertEquals(0, SessionComposer.shortRoundSize(quiet))
        assertEquals(0, SessionComposer.shortRoundSize(SessionComposer.composeSession(Box.state(emptyList()), now, Box.TZ)))
    }

    /** The round cap is what keeps a rested box from arriving as one wall of first sights. */
    @Test
    fun growthNeverExceedsARoundsWorthOfNewCards() {
        val restedBox = Box.state((1..40).map { Box.word(it) })
        assertEquals(
            SessionComposer.NEW_CARDS_PER_ROUND,
            SessionComposer.composeSession(restedBox, now, Box.TZ).newCount,
        )
        // Queued cards lead composition, but the round holds them to the same size.
        val queued = restedBox.copy(queued = (1..12).map { id(it) })
        assertEquals(
            SessionComposer.NEW_CARDS_PER_ROUND,
            SessionComposer.composeRound(queued, now, Box.TZ).newCount,
        )
    }
}

package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.box.answerDays
import net.spross.kern.box.dayKey
import net.spross.kern.model.JoinStamp
import net.spross.kern.model.Rating
import net.spross.kern.store.SaveScope

/**
 * The session run: the promise the composed queue makes, the extra round, endless refill,
 * what is booked and saved, and stale joins.
 */
class SessionRunTests {
    private val now = Box.day1

    private fun started(state: BoxState, nowMillis: Long): SessionRunState =
        SessionRun.reduce(SessionRun.idle(state), SessionIntent.Start, nowMillis, Box.TZ).state

    private fun answer(run: SessionRunState, rating: Rating, nowMillis: Long): SessionRunState =
        SessionRun.reduce(run, SessionIntent.Answer(AnswerGrade.right(rating)), nowMillis, Box.TZ).state

    private fun dayReviews(run: SessionRunState): Int =
        answerDays(run.box.scheduling, Box.TZ)[dayKey(now, Box.TZ)] ?: 0

    /**
     * The composed queue IS the run: 20 of 40 due cards enter, and the 20 the cap held back
     * never join while the learner is sitting there — the count on screen is a promise.
     */
    @Test
    fun nothingJoinsARunAlreadyUnderWay() {
        var run = started(Box.backlogged(), now)
        assertEquals(Box.config().sessionCap, run.total)
        while (run.currentCardId != null) {
            run = answer(run, Rating.Good, now)
            assertEquals(Box.config().sessionCap, run.total)
        }
        assertEquals(SessionStep.Completed, run.step)
    }

    /** A card that leaves the box under the run still advances the queue — no stall, no shrink. */
    @Test
    fun anUnknownCardUnderTheRunStillAdvances() {
        val run = started(Box.backlogged(), now)
        val cardId = assertNotNull(run.currentCardId)
        val pruned = SessionRun.withBox(run, run.box.copy(cards = run.box.cards - cardId))
        val after = answer(pruned, Rating.Good, now)
        assertEquals(1, after.answered)
        assertTrue(after.currentCardId != null && after.currentCardId != cardId)
    }

    /** StartExtra opens an active run of the round the box composes. */
    @Test
    fun startExtraOpensAnActiveRunOfTheComposedRound() {
        val state = Box.scenario(catalog = 20, soon = 3)
        val run = SessionRun.reduce(SessionRun.idle(state), SessionIntent.StartExtra, now, Box.TZ).state
        assertEquals(SessionComposer.composeRound(state, now, Box.TZ).queue, run.queue)
        assertTrue(run.active)
        assertFalse(run.finished)
    }

    /** Endless refills only once asked for. */
    @Test
    fun endlessRefillsOnlyOnceAskedFor() {
        var run = started(Box.backlogged(), now)
        while (run.currentCardId != null) run = answer(run, Rating.Good, now)
        assertTrue(run.finished)
        assertFalse(run.endless)

        val more = SessionRun.reduce(run, SessionIntent.ContinueEndless, now, Box.TZ).state
        assertFalse(more.finished)
        assertNotNull(more.currentCardId)
    }

    /** A refill with nothing left to compose from leaves the run on its summary rather than an empty card. */
    @Test
    fun aDryEndlessRefillStaysOnTheSummary() {
        var run = started(Box.state(listOf(Box.word(1))), now)
        run = answer(run, Rating.Good, now)
        val emptied = SessionRun.withBox(run, Box.state(emptyList()))
        val asked = SessionRun.reduce(emptied, SessionIntent.ContinueEndless, now, Box.TZ).state
        assertEquals(SessionStep.Completed, asked.step)
    }

    /** A backgrounded run keeps its streak-bearing reviews: each one is in the box as it lands. */
    @Test
    fun everyAnswerIsCountedOnTheDayAsItLands() {
        var run = started(Box.backlogged(), now)
        repeat(3) { run = answer(run, Rating.Good, now) }
        assertEquals(3, dayReviews(run))

        repeat(2) { run = answer(run, Rating.Good, now) }
        val done = SessionRun.reduce(run, SessionIntent.Finish, now, Box.TZ)
        assertEquals(5, dayReviews(done.state))
        assertTrue(SessionEffect.Save(SaveScope.BOX_AND_SNAPSHOTS) in done.effects)
    }

    /** The join moved under the run (source switch, catalog update) → recompose, keep the count honest. */
    @Test
    fun aMovedJoinRecomposesAgainstTheLiveOne() {
        var run = started(Box.backlogged(), now)
        run = answer(run, Rating.Good, now)
        val rejoined = BoxEngine.rejoin(
            run.box,
            run.box.cards.values.toList(),
            JoinStamp("de", "sw", "fixture-v2"),
        )

        val fresh = SessionRun.reduce(
            SessionRun.withBox(run, rejoined),
            SessionIntent.RecomposeIfStale,
            now,
            Box.TZ,
        ).state
        assertEquals(rejoined.joinStamp, fresh.joinStamp)
        assertNotNull(fresh.currentCardId)
    }

    /** Closing books what was answered. */
    @Test
    fun closingBooksWhatWasAnswered() {
        var run = started(Box.backlogged(), now)
        repeat(2) { run = answer(run, Rating.Good, now) }

        val closed = SessionRun.reduce(run, SessionIntent.Close, now, Box.TZ)
        assertFalse(closed.state.active)
        assertEquals(2, dayReviews(closed.state))
        assertTrue(SessionEffect.DayBooked in closed.effects)
    }

    /** A card showing the same prompt shares the review where the learner has met it; one never met stays new. */
    @Test
    fun aSharedPromptCreditsEveryMetCardShowingIt() {
        val run = started(Box.backlogged(), now)
        val sharer = run.queue[1]
        val unmet = run.box.cards.keys.first { it !in run.box.scheduling }
        val logged = run.box.scheduling.getValue(sharer).log.size

        val after = SessionRun.reduce(run, SessionIntent.Answer(AnswerGrade.right(Rating.Good), listOf(sharer, unmet)), now, Box.TZ).state

        assertEquals(logged + 1, after.box.scheduling.getValue(sharer).log.size)
        assertFalse(sharer in after.queue)
        assertFalse(unmet in after.box.scheduling)
        assertEquals(2, after.answered)
    }

    /** Answers are saved as they land, the box alone; only the fold carries the snapshots. */
    @Test
    fun everyAnswerAsksForASave() {
        val run = started(Box.backlogged(), now)
        val reduction = SessionRun.reduce(run, SessionIntent.Answer(AnswerGrade.right(Rating.Good)), now, Box.TZ)
        assertTrue(SessionEffect.Save(SaveScope.BOX) in reduction.effects)
        assertFalse(SessionEffect.DayBooked in reduction.effects)
    }

    // Taking a word out of the round instead of answering it

    private fun suspended(run: SessionRunState, nowMillis: Long): SessionRunState =
        SessionRun.reduce(run, SessionIntent.SuspendCurrent, nowMillis, Box.TZ).state

    @Test
    fun suspendingTheCurrentCardMovesToTheNextWithoutAnsweringIt() {
        val run = started(Box.backlogged(), now)
        val dropped = assertNotNull(run.currentCardId)

        val next = suspended(run, now)

        assertTrue(next.box.scheduling.getValue(dropped).suspended)
        assertTrue(next.currentCardId != dropped)
    }

    @Test
    fun suspendingTheLastCardFinishesTheRound() {
        var run = started(Box.backlogged(), now)
        while (run.queue.size > 1) run = answer(run, Rating.Good, now)
        val done = suspended(run, now)
        assertTrue(done.finished)
        assertEquals(SessionStep.Completed, done.step)
    }
}

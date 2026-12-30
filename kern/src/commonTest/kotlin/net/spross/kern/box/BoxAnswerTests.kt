package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import net.spross.kern.model.CardPhase
import net.spross.kern.model.Rating

/** Answering: FSRS-6 scheduling, the learning ladder, unknown ids, unqueuing. */
class BoxAnswerTests {
    private val now = Box.day1

    @Test
    fun aPassOnNewGraduatesStraightToDayScale() {
        val state = Box.answered(Box.state(listOf(Box.word(1))), "w01", Rating.Good, now)
        val sched = state.scheduling.getValue("w01")
        assertEquals(CardPhase.Review, sched.phase)
        assertNull(sched.stepIndex)
        assertTrue(sched.due!! >= Box.instant(now) + 1.days)
    }

    @Test
    fun againOnNewComesBackAtTheLaddersFirstStep() {
        var state = Box.state(listOf(Box.word(1)))
        state = Box.answered(state, "w01", Rating.Again, now)
        val sched = state.scheduling.getValue("w01")
        assertEquals(CardPhase.Learning, sched.phase)

        assertTrue(Box.dueIds(state, Box.plusSeconds(now, Box.steps[0] - 1)).isEmpty())
        assertEquals(listOf("w01"), Box.dueIds(state, Box.plusSeconds(now, Box.steps[0])))
    }

    /** A second consecutive Again gives the word more room before its next try, not the same short wait. */
    @Test
    fun consecutiveAgainOnTheStepClimbsIt() {
        var state = Box.state(listOf(Box.word(1)))
        state = Box.answered(state, "w01", Rating.Again, now)
        val retry = Box.plusSeconds(now, Box.steps[0])
        state = Box.answered(state, "w01", Rating.Again, retry)

        val sched = state.scheduling.getValue("w01")
        assertEquals(1, sched.stepIndex)
        assertEquals(Box.instant(retry) + Box.steps[1].seconds, sched.due)
    }

    @Test
    fun againOnReviewLapsesToRelearning() {
        var state = Box.state(listOf(Box.word(1)))
        state = Box.inject(
            state,
            Box.sched("w01", dueMillis = now - 3_600_000, lastReviewMillis = Box.plusDays(now, -10.0)),
        )
        state = Box.answered(state, "w01", Rating.Again, now)
        val sched = state.scheduling.getValue("w01")
        assertEquals(CardPhase.Relearning, sched.phase)
        assertEquals(Box.instant(now) + Box.steps[0].seconds, sched.due)
    }

    @Test
    fun unknownIdLeavesTheStateUntouched() {
        val state = Box.state(listOf(Box.word(1)))
        assertEquals(state, BoxEngine.answer(state, "nope", Rating.Good, now))
    }

    @Test
    fun answeringAQueuedWordUnqueuesIt() {
        var state = Box.state(listOf(Box.word(1)))
        state = BoxEngine.queue(state, listOf("w01"), now)
        state = Box.answered(state, "w01", Rating.Good, now)
        assertTrue(state.queued.isEmpty())
    }
}

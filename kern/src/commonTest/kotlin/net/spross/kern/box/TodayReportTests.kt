package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.Rating

/** The day's own report: what was answered and met, and whether it is going badly. */
class TodayReportTests {
    private val now = Box.day1

    private fun boxOf(count: Int) = Box.state((1..count).map { Box.word(it) })

    /** A box of [count] words, the first [met] of them met and recalled [daysAgo] days ago. */
    private fun metBefore(count: Int, met: Int = count, daysAgo: Double = 1.0): BoxState {
        var state = boxOf(count)
        for (n in 1..met) state = Box.answered(state, Box.id(n), Rating.Good, Box.plusDays(now, -daysAgo))
        return state
    }

    /** Today's report after recalling [of] words met [daysAgo] days ago, the first [misses] of them missed. */
    private fun answering(misses: Int, of: Int, daysAgo: Double = 1.0): TodayReport {
        var state = metBefore(30, daysAgo = daysAgo)
        for (n in 1..of) {
            state = Box.answered(state, Box.id(n), if (n <= misses) Rating.Again else Rating.Good, now)
        }
        return BoxEngine.today(state, now, Box.TZ)
    }

    @Test
    fun countsAnswersMissesAndFirstMeetings() {
        var state = boxOf(3)
        state = Box.answered(state, "w01", Rating.Good, now)
        state = Box.answered(state, "w02", Rating.Again, now)
        state = Box.answered(state, "w03", Rating.Good, now)

        val today = BoxEngine.today(state, now, Box.TZ)
        assertEquals(3, today.answers)
        assertEquals(3, today.introduced)
        assertEquals(1, today.missed)
    }

    @Test
    fun recallNeedsEnoughAnswersToMeanAnything() {
        val early = answering(misses = 2, of = 3)
        assertNull(early.recall)
        assertFalse(early.recallStrained)
    }

    @Test
    fun recallStrainedOnceTheDayIsClearlyGoingBadly() {
        assertTrue(answering(misses = 8, of = 12).recallStrained)
        // A couple of slips on words the schedule expected back is an ordinary day.
        assertFalse(answering(misses = 2, of = 12).recallStrained)
    }

    /** Missing a word on the day it is met is how it is learned, not a sign the day is going badly. */
    @Test
    fun newWordsAndTheirRetriesNeverEnterTheRecall() {
        var state = metBefore(40, met = 12)
        for (n in 1..12) state = Box.answered(state, Box.id(n), Rating.Good, now)
        for (n in 13..40) state = Box.answered(state, Box.id(n), Rating.Again, now)
        // A recalled word missed and retried counts once, as the recall it was.
        state = Box.answered(state, Box.id(1), Rating.Again, Box.plusDays(now, 0.01))
        val today = BoxEngine.today(state, now, Box.TZ)
        assertEquals(1.0, today.recall)
        assertFalse(today.recallStrained)
    }

    /** Long-overdue words are expected back less often, so missing half of them is no surprise. */
    @Test
    fun theExpectationFollowsTheWordsAsked() {
        assertFalse(answering(misses = 10, of = 20, daysAgo = 60.0).recallStrained)
        // The same half missed on words met yesterday is clearly off.
        assertTrue(answering(misses = 10, of = 20).recallStrained)
    }
}

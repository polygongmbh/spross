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

    private fun answering(misses: Int, of: Int): TodayReport {
        var state = boxOf(30)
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
        // A day merely under target is not a day going badly.
        assertFalse(answering(misses = 2, of = 12).recallStrained)
    }
}

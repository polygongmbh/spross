package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.model.Rating
import net.spross.kern.session.AnswerOutcome

class RecentReviewsTests {
    @Test
    fun answeredWordsAreListedOnceByTheirLatestAnswer() {
        var state = Box.state((1..3).map { Box.word(it) })
        state = Box.answered(state, "w01", Rating.Again, Box.day1)
        state = Box.answered(state, "w02", Rating.Good, Box.plusSeconds(Box.day1, 60))
        state = Box.answered(state, "w01", Rating.Good, Box.plusSeconds(Box.day1, 3_600))

        val recent = RecentReviews.of(state)

        assertEquals(listOf("w01", "w02"), recent.map { it.card.id })
        assertEquals(listOf(AnswerOutcome.Wrong, AnswerOutcome.Right), recent.first().outcomes)
    }

    @Test
    fun aSuspendedWordKeepsItsHistoryAndNamesNoReturn() {
        var state = Box.answered(Box.state(listOf(Box.word(1))), "w01", Rating.Good, Box.day1)
        state = BoxEngine.setSuspended(state, "w01", true, Box.day1)

        assertEquals(listOf<Long?>(null), RecentReviews.of(state).map { it.dueAtEpochMillis })
    }
}

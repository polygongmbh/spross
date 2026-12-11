package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.model.Rating

/** Answers per day, counted off the logs and the drill tally: the streak's input, and every strip built on it. */
class AnswerDaysTests {

    @Test
    fun everyAnswerCountsOnTheDayItWasGiven() {
        var state = Box.state(listOf(Box.word(1), Box.word(2)))
        state = Box.answered(state, "w01", Rating.Good, Box.day1)
        state = Box.answered(state, "w02", Rating.Good, Box.day1)
        state = Box.answered(state, "w01", Rating.Again, Box.plusSeconds(Box.day1, 600))
        state = Box.answered(state, "w01", Rating.Good, Box.plusDays(Box.day1, 2.0))

        assertEquals(
            mapOf("2026-07-01" to 3, "2026-07-03" to 1),
            answerDays(state.scheduling, Box.TZ),
        )
    }

    /** Growing is one commitment: a day earns it whichever language it was spent on. */
    @Test
    fun mergingSumsTheSameDayAcrossLanguages() {
        assertEquals(
            mapOf("2026-07-01" to 5, "2026-07-02" to 1),
            mergeAnswerDays(listOf(mapOf("2026-07-01" to 2), mapOf("2026-07-01" to 3, "2026-07-02" to 1))),
        )
    }

    /** A day spent only drilling keeps the run going, yet spends nothing of a round's budget. */
    @Test
    fun drillAnswersCountForTheStreakButNotTheRound() {
        var state = Box.state(listOf(Box.word(1)))
        state = Box.answered(state, "w01", Rating.Good, Box.day1)
        val nextDay = Box.plusDays(Box.day1, 1.0)
        state = BoxEngine.bookDrillAnswers(state, 7, nextDay, Box.TZ)

        assertEquals(2, BoxEngine.statistics(state, nextDay, Box.TZ).streak)
        assertEquals(0, answersOn(state.scheduling, nextDay, Box.TZ))
    }
}

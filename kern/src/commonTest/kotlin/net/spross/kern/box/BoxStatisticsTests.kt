package net.spross.kern.box

import net.spross.kern.model.CardScheduling
import net.spross.kern.model.MemoryState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Statistics: the streak, its health, and the headline counts. */
class BoxStatisticsTests {
    private val now = Box.day1

    /** A box whose logs carry five answers on each named July day. */
    private fun statsState(reviewDays: List<Int>): BoxState =
        reviewDays.fold(Box.state(listOf(Box.word(1)))) { state, day ->
            Box.inject(
                state,
                Box.sched(
                    "d$day",
                    dueMillis = Box.millis(2026, 7, day),
                    lastReviewMillis = Box.millis(2026, 7, day),
                    logCount = 5,
                ),
            )
        }

    private fun streak(days: List<Int>, today: Int) =
        BoxEngine.statistics(statsState(days), Box.millis(2026, 7, today), Box.TZ).streak

    @Test
    fun streakSingleGapForgiven() {
        assertEquals(3, streak(listOf(1, 2, 4), today = 4))
    }

    @Test
    fun streakTwoDayGapBreaks() {
        assertEquals(1, streak(listOf(1, 2, 5), today = 5))
    }

    @Test
    fun streakTodayInProgressIsNoMissAtAll() {
        assertEquals(3, streak(listOf(2, 3, 4), today = 5))
    }

    @Test
    fun streakHealthSaysWhatTodayCanStillSave() {
        fun health(days: List<Int>, today: Int) =
            BoxEngine.statistics(statsState(days), Box.millis(2026, 7, today), Box.TZ).streakHealth

        assertEquals(StreakHealth.Earned, health(listOf(1, 2, 3), today = 3))
        assertEquals(StreakHealth.Bridgeable, health(listOf(1, 2, 3), today = 4))
        // 1, 2 earned · 3 bridged · today (4) empty — a second empty day would end the run.
        assertEquals(StreakHealth.Ending, health(listOf(1, 2), today = 4))
        assertEquals(StreakHealth.NoRun, health(listOf(1, 2), today = 5))
    }

    @Test
    fun streakCombinesReviewsFromOtherTargetLanguages() {
        val siblings = mapOf("2026-07-01" to 5, "2026-07-02" to 5, "2026-07-03" to 5)
        val combined = BoxEngine.statistics(
            statsState(listOf(4)),
            Box.millis(2026, 7, 4),
            Box.TZ,
            otherLanguagesAnswerDays = siblings,
        )
        assertEquals(4, combined.streak)
    }

    @Test
    fun headlineNumbersReflectClockAndSuspension() {
        var state = Box.state((1..4).map { Box.word(it) })
        state = Box.inject(state, Box.sched("w01", dueMillis = now - 60_000, lastReviewMillis = Box.plusDays(now, -1.0)))
        state = Box.inject(state, Box.sched("w02", dueMillis = Box.plusDays(now, 1.0), lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w03", dueMillis = now, lastReviewMillis = now, suspended = true))

        val stats = BoxEngine.statistics(state, now, Box.TZ)
        assertEquals(2, stats.activeCount)
        assertEquals(1, stats.dueCount)
    }

    @Test
    fun aHardWordStrugglesUntilItSettles() {
        fun word(stability: Double) = CardScheduling("w", memory = MemoryState(stability = stability, difficulty = 9.0))
        assertTrue(Statistics.isStruggling(word(stability = 3.0)))
        assertFalse(Statistics.isStruggling(word(stability = 60.0)))
    }
}

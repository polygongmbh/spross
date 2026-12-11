package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The trailing activity window: the streak rule told day by day, and the same
 * answer as [Statistics.streak] told as a number.
 */
class StreakWindowTests {

    /** July days with 5 answers each; everything else is an empty day. */
    private fun julyDays(vararg days: Int): Map<String, Int> =
        days.associate { "2026-07-" + it.toString().padStart(2, '0') to 5 }

    @Test
    fun aMissedDayBetweenEarnedDaysIsBridged() {
        val window = streakWindow(julyDays(1, 2, 4), days = 4, nowEpochMillis = Box.millis(2026, 7, 4), tzId = Box.TZ)
        assertEquals(
            listOf(StreakRole.Earned, StreakRole.Earned, StreakRole.Bridged, StreakRole.Earned),
            window.map { it.role },
        )
    }

    @Test
    fun statisticsStreakAndTheWindowNeverDisagree() {
        val state = Box.state(listOf(Box.word(1)))
        val now = Box.millis(2026, 7, 9)
        for (days in listOf(julyDays(1, 2, 4, 5, 7, 8, 9), julyDays(2, 3, 9))) {
            val window = streakWindow(days, days = 14, nowEpochMillis = now, tzId = Box.TZ)
            val streak = BoxEngine.statistics(state, now, Box.TZ, otherLanguagesAnswerDays = days).streak
            assertEquals(streak, window.count { it.role == StreakRole.Earned })
        }
    }
}

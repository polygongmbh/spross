package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals

/** Day keys: ISO in the caller's zone, and the horizon a reminder counts to. */
class DayKeyTests {

    @Test
    fun theCallersZoneCutsTheDay() {
        // 02:00 UTC: still yesterday evening in New York.
        val earlyUtc = Box.millis(2026, 7, 1, 2, 0)
        assertEquals("2026-07-01", dayKey(earlyUtc, "UTC"))
        assertEquals("2026-06-30", dayKey(earlyUtc, "America/New_York"))
    }

    @Test
    fun dueThroughTomorrowEndsAtTheSecondLocalMidnight() {
        var state = Box.state(listOf(Box.word(1), Box.word(2), Box.word(3)))
        val now = Box.millis(2026, 7, 1, 20, 0)
        state = Box.inject(state, Box.sched("w01", dueMillis = now, lastReviewMillis = now))
        // Tomorrow evening: inside the horizon. Day after: outside it.
        state = Box.inject(state, Box.sched("w02", dueMillis = Box.millis(2026, 7, 2, 22, 0), lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w03", dueMillis = Box.millis(2026, 7, 3, 10, 0), lastReviewMillis = now))

        val horizon = endOfTomorrow(now, Box.TZ).toEpochMilliseconds()
        assertEquals(listOf("w01", "w02"), Box.dueIds(state, horizon).sorted())
    }
}

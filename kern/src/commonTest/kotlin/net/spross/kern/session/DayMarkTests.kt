package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DayMarkTests {

    @Test
    fun noRunIsNeverCounted() {
        assertFalse(DayMark.offer(streak = 0).counted)
        assertFalse(DayMark.done(worked = true, streak = 0).counted)
        assertFalse(DayMark.lead(streak = 0).counted)
    }

    @Test
    fun aDayNotWorkedIsNeverCelebrated() {
        assertNotEquals(DayMark.done(worked = true, streak = 3).emoji, DayMark.done(worked = false, streak = 3).emoji)
    }

    /** The card's own emoji gives way to the run's flame, which carries the count. */
    @Test
    fun aStandingRunShowsTheFlame() {
        val withRun = DayMark.offer(streak = 4)
        assertNull(withRun.emoji)
        assertTrue(withRun.counted)
        assertNotNull(DayMark.offer(streak = 0).emoji)
    }
}

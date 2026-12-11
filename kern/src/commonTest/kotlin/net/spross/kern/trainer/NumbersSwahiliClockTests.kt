package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Swahili clock readings beyond what `trainer-golden.json` pins: the quarter words, the
 * additive reading past the half hour, and the parts of the day.
 */
class NumbersSwahiliClockTests {

    private fun clock(hour: Int, minute: Int) = Numbers.clock(hour, minute, "sw")

    @Test
    fun theQuarterHoursHaveTheirOwnWords() {
        assertEquals("Saa tisa na robo mchana", clock(15, 15).display)
        assertEquals("Saa kumi kasorobo mchana", clock(15, 45).display)
        // The spelled-out register stays accepted beside them.
        assertTrue("Saa tisa na dakika kumi na tano" in clock(15, 15).accepted)
    }

    /**
     * Past the half hour the additive reading counts on the CURRENT saa hour — one hour
     * before the countdown's. Getting this backwards is a one-hour error in 720 times.
     */
    @Test
    fun theAdditiveReadingKeepsTheCurrentSaaHourPastTheHalf() {
        val quarterToTwelve = clock(23, 45)
        assertTrue("Saa tano na dakika arobaini na tano" in quarterToTwelve.accepted)
        assertTrue("Saa sita kasorobo" in quarterToTwelve.accepted)
    }

    @Test
    fun theDayPartsCoverDawnAndTheDeadOfNight() {
        // Four in the morning is already dawn, and the night it just left is still accepted.
        assertEquals("Saa kumi alfajiri", clock(4, 0).display)
        assertTrue("Saa kumi usiku" in clock(4, 0).accepted)
        // alasiri is the late afternoon only, and never leads.
        assertEquals("Saa kumi jioni", clock(16, 0).display)
        assertTrue("Saa kumi alasiri" in clock(16, 0).accepted)
    }
}

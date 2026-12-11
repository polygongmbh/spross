package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * English pack: the teens, the hundreds and thousands joins, the "and"/hyphen spelling axes,
 * the pair-vs-cardinal year split, and the clock's past/to forms including midnight and noon.
 */
class NumbersEnglishTests {

    private fun display(n: Long) = Numbers.number(n, "en").display
    private fun accepted(n: Long) = Numbers.number(n, "en").accepted

    @Test
    fun cardinalsJoinTeensTensHundredsAndThousands() {
        assertEquals("thirteen", display(13))
        assertEquals("twenty-one", display(21))
        assertEquals("three hundred forty-seven", display(347))
        assertEquals("two thousand three hundred forty-five", display(2345))
        assertEquals(
            "nine billion nine hundred ninety-nine million " +
                "nine hundred ninety-nine thousand nine hundred ninety-nine",
            display(9_999_999_999),
        )
    }

    @Test
    fun bothSpellingAxesAreAccepted() {
        assertTrue("three hundred and forty seven" in accepted(347))
        assertTrue("one thousand and five" in accepted(1005))
    }

    @Test
    fun yearsSplitPairReadingFromFullCardinal() {
        val y1978 = Numbers.year(1978, "en")
        assertEquals("nineteen seventy-eight", y1978.display)
        assertTrue("one thousand nine hundred seventy-eight" in y1978.accepted)

        val y2005 = Numbers.year(2005, "en")
        assertEquals("two thousand five", y2005.display)
        assertTrue("twenty oh five" in y2005.accepted)

        assertEquals("nineteen hundred", Numbers.year(1900, "en").display)
        assertEquals("nineteen oh five", Numbers.year(1905, "en").display)
    }

    @Test
    fun clockReadsPastAndTo() {
        assertEquals("two o'clock", Numbers.clock(14, 0, "en").display)
        assertEquals("quarter past two", Numbers.clock(14, 15, "en").display)
        assertEquals("half past two", Numbers.clock(14, 30, "en").display)
        assertEquals("twenty-five to three", Numbers.clock(14, 35, "en").display)
        assertEquals("quarter to three", Numbers.clock(14, 45, "en").display)
        // Off the five-minute grid a clock is read out, not counted from the hour.
        assertEquals("two seventeen", Numbers.clock(14, 17, "en").display)
        assertTrue("seventeen past two" in Numbers.clock(14, 17, "en").accepted)
        assertTrue("two fifteen" in Numbers.clock(14, 15, "en").accepted)
        assertTrue("half two" in Numbers.clock(14, 30, "en").accepted)
    }

    /** Where the hour sits in the day, and the registers beside the past/to forms. */
    @Test
    fun clockAcceptsTheDayPartAndTheTwentyFourHourReading() {
        val quarterToFive = Numbers.clock(16, 45, "en").accepted
        assertTrue("quarter to five in the afternoon" in quarterToFive)
        assertTrue("sixteen forty-five" in quarterToFive)
        // The small hours are the morning, never "at night".
        assertTrue("two o'clock in the morning" in Numbers.clock(2, 0, "en").accepted)
        // "of" is one edit from the digital "oh", so a numeric "ten of three" would
        // grade correct at 3:10 — only the quarter takes it.
        assertTrue(Numbers.clock(14, 50, "en").accepted.none { " of " in it })
    }

    @Test
    fun midnightAndNoonAreNamed() {
        assertEquals("midnight", Numbers.clock(0, 0, "en").display)
        assertEquals("noon", Numbers.clock(12, 0, "en").display)
        assertTrue("quarter past midnight" in Numbers.clock(0, 15, "en").accepted)
        assertTrue("quarter to noon" in Numbers.clock(11, 45, "en").accepted)
        // Only the exact hour is named; 00:30 reads as a time.
        assertEquals("half past twelve", Numbers.clock(0, 30, "en").display)
    }
}

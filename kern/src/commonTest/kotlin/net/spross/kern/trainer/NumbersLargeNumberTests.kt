package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Hand-picked assertions for millions and billions (beyond the golden
 * fixture, which stops at 999 999). Canonical forms verified against
 * standard readings in each language; 10-digit values prove the Long
 * arithmetic (Kotlin Int is 32-bit on every platform).
 */
class NumbersLargeNumberTests {

    private fun display(n: Long, lang: String): String = Numbers.number(n, lang).display

    @Test
    fun germanMillionsAndBillions() {
        assertEquals("zwei Millionen", display(2_000_000, "de"))
        assertEquals("eine Milliarde", display(1_000_000_000, "de"))
        assertEquals(
            "eine Million zweihundertvierunddreißigtausendfünfhundertsiebenundsechzig",
            display(1_234_567, "de"),
        )
    }

    @Test
    fun swahiliMillionsAndBillions() {
        assertEquals("bilioni moja", display(1_000_000_000, "sw"))
        assertEquals("milioni moja na mia tano", display(1_000_500, "sw"))
    }

    @Test
    fun ukrainianMillionsAndBillions() {
        assertEquals("два мільйони", display(2_000_000, "uk"))
        assertEquals("п'ять мільйонів", display(5_000_000, "uk"))
        assertEquals("двадцять один мільйон", display(21_000_000, "uk"))
    }

    /** The top of the range still reads in words, never the digit fallback. */
    @Test
    fun largeGeneratorsNeverFallBackToDigits() {
        for (lang in Numbers.languages) {
            val word = display(9_999_999_999L, lang)
            assertTrue(word.isNotEmpty() && word != "9999999999", "$lang fell back to digits")
        }
    }

    /** Past the ceiling every generator hands back the digits, never a throw. */
    @Test
    fun valuesPastTheCeilingFallBackToDigits() {
        for (lang in Numbers.languages) {
            assertEquals("10000000000", Numbers.pack(lang).number(10_000_000_000).first(), lang)
        }
    }

    /** A negative has one reading, the Forms one; the cardinal refuses it rather than answer in digits. */
    @Test
    fun theCardinalRefusesANegative() {
        for (lang in Numbers.languages) {
            assertFailsWith<IllegalArgumentException>(lang) { Numbers.pack(lang).number(-7) }
        }
    }
}

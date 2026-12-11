package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Esperanto pack: the welded tens and hundreds against the spaced rest, the x-system twins,
 * the scale NOUNS, and the clock's ordinal hour with its countdown past the half.
 */
class NumbersEsperantoTests {

    private fun display(n: Long) = Numbers.number(n, "eo").display
    private fun accepted(n: Long) = Numbers.number(n, "eo").accepted

    /** The tens and the hundreds weld; every other seam is a space. */
    @Test
    fun cardinalsComposeWithTheScaleNouns() {
        assertEquals("dek kvin", display(15))
        assertEquals("tricent kvardek sep", display(347))
        assertEquals("dudek unu mil", display(21_000))
        // miliono and miliardo are nouns: a numeral counts them and they pluralize.
        assertEquals("du milionoj", display(2_000_000))
    }

    /** A keyboard without ŭ writes the x-system, which is two edits away and must be listed. */
    @Test
    fun theXSystemSpellingIsAcceptedAndNeverShown() {
        assertEquals(listOf("naŭdek naŭ", "nauxdek naux"), accepted(99))
    }

    /** The hour is an ordinal with `horo` elided, and it carries its own article. */
    @Test
    fun theClockNamesTheHourAsAnOrdinal() {
        assertEquals("la dua kaj duono posttagmeze", Numbers.clock(14, 30, "eo").display)
        assertEquals("la unua kaj kvarono posttagmeze", Numbers.clock(13, 15, "eo").display)
        assertEquals("la dua kaj dek sep posttagmeze", Numbers.clock(14, 17, "eo").display)
        // A compound hour closes up with a hyphen.
        assertEquals("la dek-unua antaŭtagmeze", Numbers.clock(11, 0, "eo").display)
        assertTrue("kvarono post la dua" in Numbers.clock(14, 15, "eo").accepted)
    }

    /** Past the half the coming hour is counted down to; `minus` is the quarter's alone. */
    @Test
    fun theCountdownNamesTheComingHour() {
        assertEquals("kvarono antaŭ la tria posttagmeze", Numbers.clock(14, 45, "eo").display)
        assertTrue("la tria minus kvarono" in Numbers.clock(14, 45, "eo").accepted)
        assertEquals("unu minuto antaŭ la tria posttagmeze", Numbers.clock(14, 59, "eo").display)
    }

    /** The part of the day belongs to the hour the reading NAMES, and stays optional. */
    @Test
    fun theDayPartFollowsTheNamedHour() {
        assertEquals("la kvina matene", Numbers.clock(5, 0, "eo").display)
        // 19:45 reads as eight in the evening while the clock still says seven.
        assertEquals("kvarono antaŭ la oka vespere", Numbers.clock(19, 45, "eo").display)
        assertTrue("kvarono antaŭ la kvina" in Numbers.clock(16, 45, "eo").accepted)
    }

    /** Timetables run 0–23 and name no part of the day. */
    @Test
    fun theTimetableRegisterIsAccepted() {
        assertTrue("la dek-kvara kaj tridek" in Numbers.clock(14, 30, "eo").accepted)
    }

    @Test
    fun middayAndMidnightAreNamed() {
        assertEquals("noktomezo", Numbers.clock(0, 0, "eo").display)
        assertEquals("tagmezo", Numbers.clock(12, 0, "eo").display)
        // Only the exact hour is named; half past midnight reads as a time.
        assertEquals("la dek-dua kaj duono nokte", Numbers.clock(0, 30, "eo").display)
    }
}

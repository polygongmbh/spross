package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Spanish pack: the twenties written as one word, the cien/ciento split, the -cientos
 * agreement, the bare "mil", the apocopated multipliers, the long-scale billion,
 * and the clock's singular hour plus the countdown past the half hour.
 */
class NumbersSpanishTests {

    private fun display(n: Long) = Numbers.number(n, "es").display
    private fun accepted(n: Long) = Numbers.number(n, "es").accepted

    @Test
    fun cardinalsJoinTeensTensHundredsAndThousands() {
        assertEquals("dieciséis", display(16))
        assertEquals("veintidós", display(22))
        assertEquals("treinta y uno", display(31))
        assertEquals("cien", display(100))
        assertEquals("ciento uno", display(101))
        assertEquals("quinientos", display(500))
        assertEquals("mil novecientos setenta y ocho", display(1978))
        assertEquals("veintiún mil", display(21_000))
        assertEquals("dos millones", display(2_000_000))
        // No short-scale billion — 10^9 is "mil millones".
        assertEquals("mil millones", display(1_000_000_000))
    }

    @Test
    fun agreementFormsAreAccepted() {
        assertTrue("una" in accepted(1))
        assertTrue("veintiún" in accepted(21))
        assertTrue("quinientas treinta y una" in accepted(531))
    }

    @Test
    fun clockAgreesWithTheNamedHour() {
        assertEquals("son las dos y media de la tarde", Numbers.clock(14, 30, "es").display)
        assertEquals("es la una y cuarto de la tarde", Numbers.clock(13, 15, "es").display)
        // The copula follows the hour the reading names, not the clock's hour.
        assertEquals("es la una menos cuarto de la tarde", Numbers.clock(12, 45, "es").display)
        assertEquals("son las tres menos veinticinco de la tarde", Numbers.clock(14, 35, "es").display)
        assertEquals("son las dos y diecisiete de la tarde", Numbers.clock(14, 17, "es").display)
        assertTrue("son las dos y cuarenta y cinco" in Numbers.clock(14, 45, "es").accepted)
    }

    /** The part of the day belongs to the hour the reading NAMES, and is optional. */
    @Test
    fun theDayPartFollowsTheNamedHourAndStaysOptional() {
        assertEquals("son las cinco de la madrugada", Numbers.clock(5, 0, "es").display)
        // 19:45 reads as eight o'clock, and eight is de la noche.
        assertEquals("son las ocho menos cuarto de la noche", Numbers.clock(19, 45, "es").display)
        assertTrue("son las cinco menos cuarto" in Numbers.clock(16, 45, "es").accepted)
    }

    /** "veinte para las tres" — the countdown as America says it. */
    @Test
    fun theAmericanCountdownIsAccepted() {
        assertTrue("faltan veinte para las tres" in Numbers.clock(14, 40, "es").accepted)
        assertTrue("cuarto para la una" in Numbers.clock(12, 45, "es").accepted)
    }

    /** Timetables, news and announcements run 0–23 and name no part of the day. */
    @Test
    fun theTimetableRegisterIsAccepted() {
        assertTrue("son las catorce treinta" in Numbers.clock(14, 30, "es").accepted)
        // One o'clock stays singular even here.
        assertTrue("es la una treinta" in Numbers.clock(1, 30, "es").accepted)
    }

    /** A minute is counted with its noun, never with a bare "uno". */
    @Test
    fun oneMinuteIsCountedWithTheNoun() {
        assertEquals("son las dos y un minuto de la tarde", Numbers.clock(14, 1, "es").display)
        assertTrue("son las dos y veintiún minutos" in Numbers.clock(14, 21, "es").accepted)
    }

    @Test
    fun middayAndMidnightAreNamed() {
        assertEquals("son las doce de la noche", Numbers.clock(0, 0, "es").display)
        assertTrue("es medianoche" in Numbers.clock(0, 0, "es").accepted)
        assertEquals("son las doce del mediodía", Numbers.clock(12, 0, "es").display)
    }
}

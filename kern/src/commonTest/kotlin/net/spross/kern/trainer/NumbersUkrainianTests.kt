package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Hand-picked Ukrainian assertions (no golden fixture exists for uk).
 * Canonical = masculine counting form, feminine (одна/дві) accepted.
 */
class NumbersUkrainianTests {

    private fun number(n: Long) = Numbers.number(n, "uk")
    private fun clock(h: Int, m: Int) = Numbers.clock(h, m, "uk")

    /** A teen welds its unit to -надцять; один, чотири and the units ending in ь reshape their stem. */
    @Test
    fun cardinalsJoinTeensTensAndHundreds() {
        assertEquals("чотирнадцять", number(14).display)
        assertEquals("п'ятнадцять", number(15).display)
        assertEquals("шістдесят сім", number(67).display)
        assertEquals("двісті", number(200).display)
        assertEquals("триста сорок п'ять", number(345).display)
    }

    @Test
    fun feminineVariantsForOneAndTwo() {
        assertEquals(listOf("двадцять один", "двадцять одна"), number(21).accepted)
        assertEquals(listOf("тридцять два", "тридцять дві"), number(32).accepted)
        // teens never take the feminine split
        assertEquals(listOf("дванадцять"), number(12).accepted)
    }

    /** 1 тисяча / 2–4 тисячі / 5+ тисяч, always with the feminine multiplier. */
    @Test
    fun thousandAgreement() {
        assertEquals("двадцять одна тисяча", number(21_000).display)
        assertEquals("дві тисячі триста сорок п'ять", number(2_345).display)
        assertEquals("одинадцять тисяч", number(11_000).display)
        assertEquals("двадцять п'ять тисяч", number(25_000).display)
        // "тисяча" without "одна" is an accepted colloquial reading for 1xxx
        assertTrue("тисяча" in number(1_000).accepted)
    }

    @Test
    fun aYearNameDropsOdnaTheBareNumberKeepsIt() {
        val year = Numbers.year(1978, "uk")
        assertEquals("тисяча дев'ятсот сімдесят вісім", year.display)
        assertTrue("одна тисяча дев'ятсот сімдесят вісім" in year.accepted)
        assertEquals("одна тисяча дев'ятсот сімдесят вісім", number(1_978).display)
    }

    /** The full hour is ordinal + година + the part of the day, and either word can drop. */
    @Test
    fun theFullHourIsTheOrdinalWithDroppableHodynaAndDayPart() {
        val two = clock(14, 0)
        assertEquals("дру́га годи́на дня", two.display)
        assertTrue("дру́га" in two.accepted)
    }

    /** The half hour is пів на + the accusative of the next hour. */
    @Test
    fun theHalfHourIsPivNaTheNextHour() {
        assertEquals("пів на тре́тю но́чі", clock(2, 30).display)
        assertTrue("пів тре́тьої" in clock(2, 30).accepted)
    }

    /** Before the half, the minutes count on to the next hour in the accusative: чверть на, хвилин на. */
    @Test
    fun beforeTheHalfTheMinutesCountOnToTheNextHour() {
        assertEquals("чверть на тре́тю но́чі", clock(2, 15).display)
        assertEquals("двадцять хвили́н на тре́тю дня", clock(14, 20).display)
    }

    /** Past the half, за counts the minutes down to the next hour in the nominative. */
    @Test
    fun pastTheHalfZaCountsDownToTheNextHour() {
        assertEquals("за двадцять п'ять тре́тя дня", clock(14, 35).display)
        assertTrue("чверть до тре́тьої" in clock(2, 45).accepted)
    }

    @Test
    fun aMinuteOffTheGridIsReadOut() {
        assertEquals("дру́га сімнадцять дня", clock(14, 17).display)
    }

    /** Minutes count хвилина, which is feminine — "дві", never "два". */
    @Test
    fun minutesAreCountedAsTheFeminineNounTheyAre() {
        assertTrue("дві хвили́ни на тре́тю" in clock(14, 2).accepted)
        assertTrue("за одну́ хвили́ну тре́тя" in clock(14, 59).accepted)
        val masculine = clock(14, 2).accepted.filter { "два" in it.split(' ') }
        assertTrue(masculine.isEmpty(), masculine.toString())
    }

    /**
     * The part of the day belongs to the hour the reading NAMES: 11:45 names noon,
     * so it is дня, not ранку — and 17:45 names six in the evening, not the afternoon.
     */
    @Test
    fun theDayPartFollowsTheHourTheReadingNames() {
        assertEquals("за чверть двана́дцята дня", clock(11, 45).display)
        assertEquals("за чверть шо́ста ве́чора", clock(17, 45).display)
        // Overlapping boundaries accept both readings.
        assertTrue("тре́тя годи́на но́чі" in clock(3, 0).accepted)
        assertTrue("тре́тя годи́на ра́нку" in clock(3, 0).accepted)
    }

    @Test
    fun midnightAndNoonAreNamedAndTheOfficialClockIsAccepted() {
        assertEquals("пі́вніч", clock(0, 0).display)
        assertTrue("по́лудень" in clock(12, 0).accepted)
        // Timetables and news run 0–23, and never name a part of the day.
        assertTrue("шістна́дцята сорок п'ять" in clock(16, 45).accepted)
    }

    /** Saying WHEN, «о» governs the locative — «об» before a vowel — in both registers. */
    @Test
    fun theTimeWhenTakesTheLocativeAfterO() {
        assertTrue("о четве́ртій дня" in clock(16, 0).accepted)
        assertTrue("о шістна́дцятій тридцять" in clock(16, 30).accepted)
        assertTrue("об одина́дцятій" in clock(11, 0).accepted)
    }
}

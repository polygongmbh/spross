package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.catalog.dateDrillContent

/**
 * The CONTENT SPEC for the assembled date, against the SHIPPING calendars — what
 * a language says, read back off the drill that grades it
 * rather than off the JSON. A reading that changes here is a claim about the language.
 *
 * Swahili sources:
 * Kamusi Project, "Dates — Tarehe Gani?" (https://kamusi.org/content/dates) for `tarehe mosi` beside `tarehe moja` and `mwezi wa nane`;
 * Almasi et al., *Swahili Grammar*, ch. 21 "Days, Months, and Dates"
 * (https://hist.hse.ru/data/2019/06/16/1485884965/21.%20Days,%20Months,%20and%20Dates%20in%20Swahili.pdf);
 * University of Kansas Kiswahili lessons 15 and 16 for the weekday count and the months
 * (https://kiswahili.ku.edu/sites/kiswahili/files/documents/lessons/lesson_15.pdf, …/lesson_16.pdf).
 *
 * The day-of-month numeral has its own spec ([NumbersDateReadingTests], on the packs); this
 * one is about the pattern the calendar wraps around it and the names it fills in.
 */
class RealCatalogDateDrillTest {

    private fun content(source: String, target: String) =
        assertNotNull(RealCatalog.catalog.dateDrillContent(source, target), "$source→$target: no calendar")

    /**
     * `Jumanne, tarehe tatu Machi mwaka wa elfu mbili na ishirini na sita` — the year hangs
     * off the date with `mwaka wa` and the reveal teaches it, while the `wa`-less form and
     * the headline register that drops `mwaka` altogether only grade.
     */
    @Test
    fun theSwahiliYearHangsOffTheDateWithMwakaWa() {
        val sw = content("de", "sw")
        val task = DateDrillTasks.fullDateWithYear(sw, 3, 2, 2026, weekdayFree = false)
        assertEquals("Jumanne, tarehe tatu Machi mwaka wa elfu mbili na ishirini na sita", task.display)
        assertContains(task.accepted, "Jumanne, tarehe tatu Machi elfu mbili na ishirini na sita")
    }

    /**
     * Swahili counts its months as well as naming them, so `Mwezi wa Tatu` grades wherever
     * `Machi` does — but the reveal keeps the borrowed name a learner will meet in print.
     * The counted name can only be authored: its `wa` is the associative concord slot the
     * pack refuses to invent for a bare numeral ([SwahiliForms]).
     */
    @Test
    fun theSwahiliMonthsCountAsWellAsName() {
        val sw = content("de", "sw")
        val march = DateDrillTasks.name(DateTaskKind.Month, sw.months[2], reverse = false)
        assertEquals("Machi", march.display)
        assertContains(march.accepted, "Mwezi wa Tatu")
    }

    /**
     * The short conversational order drops `tarehe` and puts the month first. It grades and
     * is never taught: the reveal is the one reading a learner should come away saying.
     */
    @Test
    fun theSwahiliShorthandOrderGradesWithoutBeingTaught() {
        val sw = content("de", "sw")
        val task = DateDrillTasks.dayMonth(sw, 9, 8)
        assertEquals("tarehe tisa Septemba", task.display)
        assertContains(task.accepted, "Septemba tisa")
    }

    /** `tarehe mosi`, the archaic one the numerals never reach; the cardinal grades beside it. */
    @Test
    fun theSwahiliFirstOfTheMonthIsMosi() {
        val sw = content("de", "sw")
        val task = DateDrillTasks.dayMonth(sw, 1, 0)
        assertEquals("tarehe mosi Januari", task.display)
        assertContains(task.accepted, "tarehe moja Januari")
    }

    /** Italian elides `il` to `l'` before vowel-initial day readings (`otto`, `undici`) only. */
    @Test
    fun theItalianDayMonthElidesBeforeVowels() {
        val it = content("de", "it")
        val eighth = DateDrillTasks.dayMonth(it, 8, 2)
        assertEquals("l'otto marzo", eighth.display)
        assertEquals(listOf("l'otto marzo"), eighth.accepted)

        val eleventh = DateDrillTasks.dayMonth(it, 11, 2)
        assertEquals("l'undici marzo", eleventh.display)

        val third = DateDrillTasks.dayMonth(it, 3, 2)
        assertEquals("il tre marzo", third.display)
        assertEquals(listOf("il tre marzo"), third.accepted)

        val dated = DateDrillTasks.fullDateWithYear(it, 8, 2, 2026, weekdayFree = true)
        assertEquals(true, dated.display.startsWith("l'otto marzo "))
    }

}

package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Calendar parsing and the dates join over the synthetic [DatesFixture]. */
class CatalogDatesFixtureTest {
    private val catalog = DatesFixture.catalog()

    /** A calendar joins no card, so editing one must never restamp a running box. */
    @Test
    fun calendarsStayOutOfTheFingerprint() {
        assertEquals(Fixture.catalog().fingerprint, catalog.fingerprint)
    }

    /** pt authors German and English notes, no Ukrainian: the uk reader gets the English. */
    @Test
    fun aReaderWithoutOwnNotesGetsTheEnglishOnes() {
        assertEquals(listOf(DatesFixture.PT_ENGLISH_NOTE), catalog.dateNotes("pt", "uk"))
    }

    @Test
    fun theJoinPairsBothSidesNamesInIsoOrder() {
        val march = assertNotNull(catalog.dateDrillContent("de", "uk")).months[2]
        assertEquals("März", march.source.text)
        assertEquals("березень", march.target.text)
    }

    /** The prompt is written in the SOURCE's digits, the answer spelled with the TARGET's assembly. */
    @Test
    fun theDigitsAreTheSourcesAndThePatternsAreTheTargets() {
        val content = assertNotNull(catalog.dateDrillContent("uk", "de"))
        assertEquals("{d}.{m}.{y}", content.numeric)
        assertEquals("{weekday}, der {day} {month}", content.patterns.date.text)
    }

    @Test
    fun aPairWithoutACalendarOnEitherSideHasNoDrill() {
        assertNull(catalog.dateDrillContent("de", "en"))
    }

    /** The day of the month is generated, so a language without a trainer pack supplies prompts only. */
    @Test
    fun aTargetWithoutATrainerPackSuppliesPromptsOnly() {
        assertNull(catalog.dateDrillContent("de", "pt"))
        assertNotNull(catalog.dateDrillContent("pt", "de"))
    }

    /** Each de calendar breaks one parse rule; the load fails naming the problem. */
    @Test
    fun aMalformedCalendarFailsTheParseNamingTheProblem() {
        val sixWeekdays = """
          { "text": "Dienstag", "abbr": "Di" }, { "text": "Mittwoch", "abbr": "Mi" },
          { "text": "Donnerstag", "abbr": "Do" }, { "text": "Freitag", "abbr": "Fr" },
          { "text": "Samstag", "abbr": "Sa" }, { "text": "Sonntag", "abbr": "So" }"""
        fun rejects(fragment: String, load: () -> Catalog) {
            val message = assertFailsWith<CatalogFormatException>(fragment) { load() }.message.orEmpty()
            assertTrue(fragment in message, message)
        }
        rejects("expected 7, got 6") { DatesFixture.deCalendar(weekdays = sixWeekdays) }
        rejects("missing \"abbr\"") { DatesFixture.deCalendar(weekdays = """{ "text": "Montag" }, $sixWeekdays""") }
        rejects("takes no {year}") {
            DatesFixture.deCalendar(
                patterns = """{ "dayMonth": { "text": "der {day} {month}" },
                                "date": { "text": "{weekday}, der {day} {month} {year}" } }""",
            )
        }
        rejects("missing \"date\"") { DatesFixture.deCalendar(patterns = """{ "dayMonth": { "text": "der {day} {month}" } }""") }
    }
}

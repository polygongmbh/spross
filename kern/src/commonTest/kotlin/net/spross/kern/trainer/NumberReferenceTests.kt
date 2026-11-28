package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The reference page is generated, which makes it the app's most public claim about
 * a language. The invariant that keeps that safe is asserted here: every reading is
 * the reading the drill itself would grade, for every authored language.
 */
class NumberReferenceTests {

    @Test
    fun everySectionHasEntriesAndEveryEntryAReading() {
        for (language in Numbers.languages) {
            for (section in Numbers.reference(language)) {
                assertTrue(section.entries.isNotEmpty(), "$language ${section.key}")
                for (entry in section.entries) {
                    assertTrue(entry.reading.isNotBlank(), "$language ${entry.value}")
                }
            }
        }
    }

    /**
     * The forms band exists exactly where the Forms drill does, and never offers a form
     * the language cannot read — the reach that keeps a form out of the drill keeps it
     * off the page, so nothing is written down that could not also be asked.
     */
    @Test
    fun theFormsBandFollowsTheLanguagesOwnReach() {
        for (language in Numbers.languages) {
            val band = Numbers.reference(language).firstOrNull { it.key == "forms" }
            if (!Numbers.supportsForms(language)) {
                assertNull(band, language)
                continue
            }
            val rows = assertNotNull(band, language).entries
            val reads = NumberForm.entries.count { it in Numbers.pack(language).formLimits.forms }
            assertTrue(rows.isNotEmpty() && rows.size <= reads, "$language: ${rows.size} of $reads")
            for (row in rows) assertTrue(row.reading.isNotBlank(), "$language ${row.value}")
        }
    }

    /** The decimal row carries the language's own separator, and the price row wears the language's own tag. */
    @Test
    fun theDecimalRowCarriesThePacksOwnMarkAndThePriceRowItsTag() {
        for (language in Numbers.languages) {
            val pack = Numbers.pack(language)
            val rows = Numbers.reference(language).first { it.key == "forms" }.entries.map { it.value }
            val decimal = Regex("\\d[${pack.decimalMark}]\\d")
            val currency = assertNotNull(pack.formLimits.currency, language)
            val (prices, others) = rows.partition { currency.marks(it) }
            assertTrue(prices.isNotEmpty(), "$language: $rows")
            assertTrue(others.any { decimal.containsMatchIn(it) }, "$language: $others")
        }
    }

    /** The table cannot drift from the generator, because it IS the generator. */
    @Test
    fun everyReadingIsWhatTheDrillWouldAsk() {
        for (language in Numbers.languages) {
            for (section in Numbers.reference(language).filterNot { it.key == "forms" }) {
                for (entry in section.entries) {
                    val value = entry.value.filter { it.isDigit() }.toLong()
                    assertEquals(
                        Numbers.number(value, language).display,
                        entry.reading,
                        "$language ${section.key} ${entry.value}",
                    )
                }
            }
        }
    }

    @Test
    fun longValuesAreWrittenGroupedAsAPromptIs() {
        val values = Numbers.reference("de").filterNot { it.key == "forms" }.flatMap { it.entries }.map { it.value }
        for (value in values) {
            assertEquals(Numbers.number(value.filter { it.isDigit() }.toLong(), "de").promptDisplay, value)
        }
        assertTrue(values.any { GROUP_SEPARATOR in it }, "$values")
    }

    /**
     * The band a language only gets when it needs it: 16–30 is shown where the language
     * does not simply combine what the bands above it already spell out, and nowhere
     * else. es welds the whole run, de clips two teen stems (sechzehn, siebzehn), uk
     * drops the soft sign (шість → шістнадцять), it turns the seam around at sixteen
     * (sedici against diciassette), fr has a suppletive seize before the dix- compounds
     * start at seventeen; en, sw and eo compose the band from parts a learner has already
     * read, and are spared fifteen rows that teach nothing.
     */
    @Test
    fun theIrregularBandIsOfferedOnlyWhereTheLanguageIsIrregular() {
        val shown = Numbers.languages.filter { language ->
            Numbers.reference(language).any { it.key == "irregulars" }
        }
        assertEquals(listOf("de", "es", "fr", "it", "uk"), shown.sorted())
        val fr = Numbers.reference("fr").first { it.key == "irregulars" }.entries
        assertEquals("seize", fr.first().reading)
        assertEquals("dix-sept", fr.first { it.value == "17" }.reading)
        val es = Numbers.reference("es").first { it.key == "irregulars" }.entries
        assertEquals("dieciséis", es.first().reading)
        assertEquals("veintiséis", es.first { it.value == "26" }.reading)
        assertEquals("sechzehn", Numbers.reference("de").first { it.key == "irregulars" }
            .entries.first().reading)
    }

    /**
     * The Swahili tens, the reason the table exists at all, read exactly inside the page every
     * language gets. 10 sits in the base band, which is where its own generator puts it.
     */
    @Test
    fun swahilisTensLookUpSurvivesInsideTheTable() {
        val rows = Numbers.reference("sw").flatMap { it.entries }.associate { it.value to it.reading }
        val expected = listOf(
            "10" to "kumi", "20" to "ishirini", "30" to "thelathini", "40" to "arobaini",
            "50" to "hamsini", "60" to "sitini", "70" to "sabini", "80" to "themanini",
            "90" to "tisini",
        )
        for ((value, reading) in expected) {
            assertEquals(reading, rows[value], "tens row $value")
        }
    }

    /**
     * The word a form ADDS, per language — what the drill shows the first time it asks
     * one. These are claims about the language, so they are written out rather than
     * derived twice: the rule that produces them is in `formMarker`, and a change here
     * means a language reads a mark differently, not that the code moved.
     *
     * Swahili ranks nothing without the noun it ranks, so it has no ordinal to name.
     */
    @Test
    fun everyFormNamesTheWordItsLanguageAdds() {
        val expected = mapOf(
            "de" to listOf("minus", "Komma", "Prozent", "mal", "ein halb", "erste", "Euro"),
            "en" to listOf("minus", "point", "percent", "times", "half", "first", "dollars and cents"),
            "es" to listOf("menos", "coma", "por ciento", "veces", "un medio", "primero", "euros con"),
            "it" to listOf("meno", "virgola", "per cento", "volte", "un mezzo", "primo", "euro e"),
            "sw" to listOf("hasi", "nukta", "asilimia", "mara", "nusu", null, "shilingi"),
            "uk" to listOf("мінус", "цілих десятих", "відсотків", "рази", "одна друга", "перший", "гривні копійок"),
            // Esperanto adds affixes, not words: -ono makes a fraction and -a an ordinal,
            // and the derivation hands the learner exactly those.
            "eo" to listOf("minus", "komo", "procentoj", "fojojn", "ono", "a", "eŭroj kaj cendoj"),
            "fr" to listOf("moins", "virgule", "pour cent", "fois", "demi", "premier", "euros"),
        )
        for ((language, words) in expected) {
            assertEquals(
                words,
                NumberForm.entries.map { Numbers.formHint(it.key, language) },
                language,
            )
        }
    }

    /** A key kern never emits names nothing — the app must not print a slug. */
    @Test
    fun anUnknownFormKeyNamesNothing() {
        assertNull(Numbers.formHint("cardinal", "de"))
        assertNull(Numbers.formHint("", "de"))
    }
}

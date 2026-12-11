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

    /**
     * The word a form ADDS, per language — what the drill shows the first time it asks
     * one. These are claims about the language, so they are written out rather than
     * derived twice: the rule that produces them is in `formMarker`.
     *
     * Swahili ranks nothing without the noun it ranks, so it has no ordinal to name.
     */
    @Test
    fun everyFormNamesTheWordItsLanguageAdds() {
        val expected = mapOf(
            "de" to listOf("minus", "Komma", "Prozent", "mal", "ein halb", "erste", "Euro"),
            "sw" to listOf("hasi", "nukta", "asilimia", "mara", "nusu", null, "shilingi"),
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
    }
}

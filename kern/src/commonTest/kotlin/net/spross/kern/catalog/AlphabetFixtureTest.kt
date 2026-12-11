package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Alphabet parsing and example resolution over the synthetic [AlphabetFixture]. */
class AlphabetFixtureTest {
    private val catalog = AlphabetFixture.catalog()
    private val de = catalog.alphabet("de") ?: throw AssertionError("no de alphabet")
    private val uk = catalog.alphabet("uk") ?: throw AssertionError("no uk alphabet")

    private fun Alphabet.row(ref: String): AlphabetEntry =
        entry(ref) ?: throw AssertionError("no entry \"$ref\" in ${entries.map { it.ref }}")

    // -- parsed values -----------------------------------------------------------------

    /** A row without `kind` or `drill` is a drillable letter; a rule row is prose, whatever its `drill` says. */
    @Test
    fun lettersDrillByDefaultAndRuleRowsNever() {
        assertEquals(AlphabetKind.Letter, de.row("m").kind)
        assertTrue(de.row("m").drill)
        assertEquals(AlphabetKind.Rule, de.row("b d g").kind)
        assertEquals(false, de.row("b d g").drill)
    }

    /** A row read in a language nobody wrote for it falls back to English rather than blank. */
    @Test
    fun teachingAidsFollowTheReaderThenEnglish() {
        assertEquals("wie in Maus", de.row("m").hint("de"))
        assertEquals("as in mouse", de.row("m").hint("uk"))
    }

    /** Three de rows share the glyph `ch`: each answers to its id, and the glyph names none of them. */
    @Test
    fun aRowsIdNotItsGlyphIsItsRef() {
        assertEquals("ch", de.row("ch-ich").glyph)
        assertNull(de.entry("ch"))
    }

    @Test
    fun rowsResolveToTheirSection() {
        assertEquals(listOf("ch-ich", "ch-ach", "ch-chef"), de.entries("ch").map { it.ref })
    }

    // -- derived tables ----------------------------------------------------------------

    @Test
    fun confusionSetsCloseBothWaysPerAxis() {
        assertEquals(listOf("m"), de.row("n").confusableLook) // never authored
        // The axes stay apart: ch-chef looks like ch-ich but never sounds like it.
        assertEquals(listOf("ch-ich"), de.row("ch-chef").confusableLook)
        assertEquals(emptyList(), de.row("ch-chef").confusableSound)
    }

    /** Groups are the identical IPA string, never an authored table. */
    @Test
    fun homophonesAreDerivedFromIdenticalIpa() {
        assertEquals(listOf("ss"), de.homophones("ß").map { it.ref })
        assertEquals(emptyList(), uk.homophones("и").map { it.ref }) // ɪ and i differ
    }

    // -- example resolution -----------------------------------------------------------

    @Test
    fun theExampleWordComesFromTheAlphabetsOwnLanguage() {
        assertEquals(AlphabetExample("mouse", "Maus", "🐭"), catalog.alphabetExample(de.row("m"), "de"))
    }

    /**
     * The uk `дж` row names an `example` uk never realizes and an `exampleText`: the slug
     * resolves to null, so no recording of `greet` plays over "джерело" on screen.
     */
    @Test
    fun anUnrealizedExampleSlugDegradesToPlainTextNotToTheSlug() {
        assertNull(catalog.alphabetExample(uk.row("дж"), "uk"))
    }

    // -- gap words ---------------------------------------------------------------------

    @Test
    fun theGapReplacesTheWholeGraphemeWithOneMarker() {
        assertEquals("Wa＿er", gapText("Wasser", "ss"))
        assertEquals("＿ef", gapText("Chef", "ch")) // case-insensitive
    }

    /** The de door realization is authored decomposed; the glyph is composed. */
    @Test
    fun gapMatchingIsNfcInsensitive() {
        val door = catalog.alphabetExample(de.row("ü"), "de")?.text ?: throw AssertionError("no example")
        assertEquals("T＿r", gapText(door, "ü"))
    }

    /** Alphabets store U+02BC; a realization keeping the typewriter one still matches. */
    @Test
    fun gapMatchingFoldsTheApostropheClass() {
        assertEquals("де＿ять", gapText("дев'ять", "вʼ"))
    }

    /** Exactly one occurrence, or there is no answerable gap. */
    @Test
    fun onlyASingleOccurrenceYieldsAGapWord() {
        val ch = de.row("ch-ich")
        assertNull(ch.gapWord("Kochbuch"))
        assertEquals("Na＿t", ch.gapWord("Nacht"))
    }

    // -- parse errors ------------------------------------------------------------------

    /** Each de alphabet breaks one parse rule; the load fails naming the problem. */
    @Test
    fun aMalformedAlphabetFailsTheParseNamingTheProblem() {
        fun sectioned(entries: String) =
            """{ "sections": [ { "id": "one", "title": { "en": "One" } },
                               { "id": "two", "title": { "en": "Two" } } ],
                 "entries": [$entries] }"""
        val cases = listOf(
            """{ "entries": [{ "glyph": "a", "ipa": "a", "audio": "a.mp3" }] }""" to "audio",
            """{ "entries": [{ "glyph": "a" }] }""" to "needs an ipa or a hint",
            """{ "entries": [{ "glyph": "ch", "id": "ch-ich", "ipa": "ç" }, { "glyph": "ch", "ipa": "ʃ" }] }""" to "authored 2 times",
            """{ "entries": [{ "glyph": "a", "ipa": "a", "confusable": { "sound": ["q"] } }] }""" to "matches no entry",
            sectioned("""{ "glyph": "a", "ipa": "a", "section": "three" }""") to "undeclared section",
            sectioned(
                """{ "glyph": "a", "ipa": "a", "section": "one" }, { "glyph": "b", "ipa": "b", "section": "two" },
                   { "glyph": "c", "ipa": "c", "section": "one" }""",
            ) to "resumes after a break",
        )
        for ((alphabet, fragment) in cases) {
            val message = assertFailsWith<CatalogFormatException>(fragment) {
                AlphabetFixture.catalogWith("alphabet/de.json", alphabet)
            }.message.orEmpty()
            assertTrue("alphabet/de.json" in message && fragment in message, message)
        }
    }
}

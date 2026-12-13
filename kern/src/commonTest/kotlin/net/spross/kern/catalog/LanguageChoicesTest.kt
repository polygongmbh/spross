package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.catalog.LanguageChoices.Selection

/**
 * The picker rules: what the target side offers, and how a tap moves the pair.
 * Catalogs here are generated because the offer turns on the 50-concept
 * coverage threshold — the shared [Fixture] is deliberately below it.
 */
class LanguageChoicesTest {

    /** The source joins the target choices as the swap row only while a joinable pair can swap. */
    @Test
    fun targetChoicesOfferTheSourceAsTheSwapRowOnlyWhenItCanSwap() {
        assertTrue("en" in LanguageChoices.targetChoices(catalog, Selection("en", "de")))
        assertFalse("en" in LanguageChoices.targetChoices(catalog, Selection("en", null)))
        // uk teaches nothing back, so there is no swapped pair to offer a row for.
        assertFalse("en" in LanguageChoices.targetChoices(catalog, Selection("en", "uk")))
    }

    /** Picking the source on the target side swaps; with no target chosen there is nothing to exchange. */
    @Test
    fun pickingTheSourceAsTargetSwapsThePair() {
        assertEquals(Selection("de", "en"), LanguageChoices.pickTarget(Selection("en", "de"), "en"))
        assertEquals(Selection("en", null), LanguageChoices.pickTarget(Selection("en", null), "en"))
    }

    /** A source tap swaps, keeps a still learnable target, or falls to the first learnable one. */
    @Test
    fun aSourceTapNeverLeavesThePairUnlearnable() {
        assertEquals(Selection("de", "en"), LanguageChoices.pickSource(catalog, Selection("en", "de"), "de"))
        assertEquals(Selection("de", "sw"), LanguageChoices.pickSource(catalog, Selection("en", "sw"), "de"))
        // uk is learnable from en but not from sw.
        assertEquals(Selection("sw", "en"), LanguageChoices.pickSource(catalog, Selection("en", "uk"), "sw"))
        assertEquals(Selection("en", "de"), LanguageChoices.pickSource(catalog, Selection("en", null), "en"))
    }

    /** A tile adds the language's name as the reader says it, the English one where the reader's table has none, nothing where it repeats the own name. */
    @Test
    fun aTileAddsTheReadersNameForTheLanguage() {
        assertEquals("Ukrainisch", LanguageChoices.tileSubtitle(catalog, "uk", reader = "de"))
        assertEquals("Swahili", LanguageChoices.tileSubtitle(catalog, "sw", reader = "en"))
        assertNull(LanguageChoices.tileSubtitle(catalog, "de", reader = "de"))
    }

    /** `xx` stands for a language no chrome table holds: the app reads English, an immersion subtitle none. */
    @Test
    fun aLanguageWithoutChromeReadsEnglishButIsNotHandedIt() {
        assertEquals("de", LanguageChoices.chromeLanguage("de"))
        assertEquals("en", LanguageChoices.chromeLanguage("xx"))
        assertFalse(LanguageChoices.hasChrome("xx"))
    }

    private companion object {
        const val SHARED = 50

        /**
         * A catalog whose pairs are deliberately lopsided:
         * en, de and sw share [SHARED] concepts, and en and uk share [SHARED] more
         * whose English side names the language being learned — and English's own table
         * names Ukrainian but not English, so en teaches uk while uk teaches nothing at all.
         * Declaration order is en, de, sw, uk — [Catalog.availableTargets] answers in it.
         */
        val catalog: Catalog = run {
            val concepts =
                (0 until SHARED).map { """{ "slug": "a$it", "kind": "noun" }""" } +
                    (0 until SHARED).map { """{ "slug": "c$it", "kind": "noun" }""" }
            Catalog.load(
                MapCatalogSource(
                    mapOf(
                        "areas.json" to
                            """[{ "group": "g", "emoji": "📦", "titles": {}, "areas": [{ "area": "core", "emoji": "📦" }] }]""",
                        "languages.json" to """
                            {
                             "en": { "name": "English", "englishName": "English", "flag": "🇬🇧" },
                             "de": { "name": "Deutsch", "englishName": "German", "flag": "🇩🇪" },
                             "sw": { "name": "Kiswahili", "englishName": "Swahili", "flag": "🇹🇿" },
                             "uk": { "name": "Українська", "englishName": "Ukrainian", "flag": "🇺🇦" }
                            }
                        """.trimIndent(),
                        "language-names/en.json" to
                            """{ "languageNames": { "uk": { "name": "Ukrainian", "in": "in Ukrainian" } } }""",
                        "language-names/de.json" to """
                            { "languageNames": {
                             "de": { "name": "Deutsch", "in": "auf Deutsch" },
                             "uk": { "name": "Ukrainisch", "in": "auf Ukrainisch" } } }
                        """.trimIndent(),
                        "areas/core/concepts.json" to concepts.joinToString(",", "[", "]"),
                        "areas/core/en.json" to words(
                            "en",
                            (0 until SHARED).map { "a$it" } + (0 until SHARED).map { "c$it" },
                        ) { if (it.startsWith("c")) "en-$it {language}" else "en-$it" },
                        "areas/core/de.json" to words("de", (0 until SHARED).map { "a$it" }),
                        "areas/core/sw.json" to words("sw", (0 until SHARED).map { "a$it" }),
                        "areas/core/uk.json" to words("uk", (0 until SHARED).map { "c$it" }),
                    ),
                ),
            )
        }

        fun words(code: String, slugs: List<String>, text: (String) -> String = { "$code-$it" }): String =
            slugs.joinToString(
                separator = ",",
                prefix = """{ "title": "Core", "words": {""",
                postfix = "} }",
            ) { """"$it": { "text": "${text(it)}" }""" }
    }
}

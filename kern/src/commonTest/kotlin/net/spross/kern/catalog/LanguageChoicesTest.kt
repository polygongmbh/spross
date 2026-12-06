package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.catalog.LanguageChoices.Selection
import net.spross.kern.model.LanguageInfo

/**
 * The picker rules: how a language is named, what the target side offers, and how a tap
 * moves the pair. Catalogs here are generated because the offer turns on the 50-concept
 * coverage threshold — the shared [Fixture] is deliberately below it.
 */
class LanguageChoicesTest {

    /** A row names the language in its own words and in English — a flag alone is not identifiable. */
    @Test
    fun aPickerRowNamesBothWhereTheyDiffer() {
        val uk = LanguageInfo(code = "uk", name = "Українська", englishName = "Ukrainian", flag = "🇺🇦")
        val row = LanguageChoices.pickerRow("uk", uk)
        assertTrue("Українська" in row && "Ukrainian" in row, row)
    }

    @Test
    fun aPickerRowNamesOneWhereTheyAgree() {
        val en = LanguageInfo(code = "en", name = "English", englishName = "English", flag = "🇬🇧")
        val row = LanguageChoices.pickerRow("en", en)
        assertEquals(2, row.split("English").size, row)
    }

    @Test
    fun aLanguageTheCatalogDoesNotDeclareIsNamedByItsCode() {
        assertTrue(LanguageChoices.pickerRow("xx", null).contains("xx", ignoreCase = true))
    }

    /** A grid tile keeps the one name its own speakers use — the flag carries the rest. */
    @Test
    fun aPickerTileNamesTheLanguageInItsOwnWords() {
        val uk = LanguageInfo(code = "uk", name = "Українська", englishName = "Ukrainian", flag = "🇺🇦")
        val tile = LanguageChoices.tileLabel("uk", uk)
        assertEquals("🇺🇦 Українська", tile)
        assertFalse("Ukrainian" in tile, tile)
    }

    @Test
    fun aTileForALanguageTheCatalogDoesNotDeclareIsItsCode() {
        assertEquals("XX", LanguageChoices.tileLabel("xx", null))
    }

    /** The chosen target's own row stays, and the source joins it as the swap. */
    @Test
    fun targetChoicesIncludeTheCurrentSourceAsTheSwapRow() {
        assertEquals(
            listOf("de", "en", "sw", "uk"),
            LanguageChoices.targetChoices(catalog, Selection("en", "de")),
        )
    }

    @Test
    fun targetChoicesOmitTheSourceWhileNoTargetIsChosen() {
        assertEquals(
            listOf("de", "sw", "uk"),
            LanguageChoices.targetChoices(catalog, Selection("en", null)),
        )
    }

    /** uk teaches nothing back, so there is no swapped pair to offer a row for. */
    @Test
    fun targetChoicesOmitTheSourceWhenTheSwappedPairIsNotJoinable() {
        assertEquals(
            listOf("de", "sw", "uk"),
            LanguageChoices.targetChoices(catalog, Selection("en", "uk")),
        )
    }

    @Test
    fun pickingTheSourceOnTheTargetSideSwaps() {
        assertEquals(
            Selection("de", "en"),
            LanguageChoices.pickTarget(Selection("en", "de"), "en"),
        )
    }

    @Test
    fun pickingAnotherTargetJustRetargets() {
        assertEquals(
            Selection("en", "sw"),
            LanguageChoices.pickTarget(Selection("en", "de"), "sw"),
        )
    }

    @Test
    fun pickingTheTargetOnTheSourceSideSwaps() {
        assertEquals(
            Selection("de", "en"),
            LanguageChoices.pickSource(catalog, Selection("en", "de"), "de"),
        )
    }

    @Test
    fun sourceChangeKeepsAStillLearnableTarget() {
        assertEquals(
            Selection("de", "sw"),
            LanguageChoices.pickSource(catalog, Selection("en", "sw"), "de"),
        )
    }

    @Test
    fun sourceChangeFallsBackToTheFirstTargetWhenThePickTurnsInvalid() {
        // uk is learnable from en but not from sw → fall back to sw's first target.
        assertEquals(
            Selection("sw", "en"),
            LanguageChoices.pickSource(catalog, Selection("en", "uk"), "sw"),
        )
    }

    /** Nothing is chosen yet, so there is nothing to exchange — the tap must not blank the source. */
    @Test
    fun swappingWhileNoTargetIsChosenChangesNothing() {
        assertEquals(
            Selection("en", null),
            LanguageChoices.pickTarget(Selection("en", null), "en"),
        )
    }

    /** A source tap never leaves the pair half-chosen: the first learnable target fills in. */
    @Test
    fun aSourceTapLeavesALearnableTarget() {
        assertEquals(
            Selection("en", "de"),
            LanguageChoices.pickSource(catalog, Selection("en", null), "en"),
        )
    }

    /** `xx` stands for a language no chrome table holds. */
    @Test
    fun chromeReadsTheKnownLanguageWhereItExistsAndEnglishOtherwise() {
        assertEquals("de", LanguageChoices.chromeLanguage("de"))
        assertEquals("en", LanguageChoices.chromeLanguage("xx"))
    }

    /** An immersion subtitle asks this and has no fallback: absent means no subtitle, never an English one. */
    @Test
    fun aLanguageWithoutChromeIsNotHandedEnglishChrome() {
        assertTrue(LanguageChoices.hasChrome("de"))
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
                            """[{ "group": "g", "titles": {}, "areas": [{ "area": "core", "emoji": "📦" }] }]""",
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

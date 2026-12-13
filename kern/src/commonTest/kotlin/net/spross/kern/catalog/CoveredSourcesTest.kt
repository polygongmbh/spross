package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.Language

/**
 * The launch rules: which sources may be offered, and what a device gets handed.
 * Catalogs here are generated because coverage turns on the 50-concept threshold —
 * the shared [Fixture] is deliberately below it.
 */
class CoveredSourcesTest {

    @Test
    fun coveredSourcesAreSortedAndExcludeLanguagesWithoutATarget() {
        // fr is declared but realizes nothing, so nothing joins from or to it.
        val catalog = catalog(declared = listOf("fr", "en", "de"), realized = listOf("de", "en"))
        assertEquals(listOf("de", "en"), catalog.coveredSources())
    }

    @Test
    fun coveredSourceExcludesALanguageThatIsTooThinToLearnFrom() {
        // sw realizes only 10 concepts: it joins, but under the 50-concept bar.
        val catalog = catalog(
            declared = listOf("de", "en", "sw"),
            realized = listOf("de", "en"),
            partial = mapOf("sw" to 10),
        )
        assertEquals(listOf("de", "en"), catalog.coveredSources())
        assertTrue(catalog.availableTargets("sw").isEmpty())
    }

    /** A device language the catalog cannot teach from, declared or not, falls to English. */
    @Test
    fun theDeviceLanguageIsTheDefaultSourceWhereTheCatalogTeachesFromIt() {
        val catalog = catalog(declared = listOf("de", "en", "fr"), realized = listOf("de", "en"))
        assertEquals("de", catalog.defaultSource("de"))
        assertEquals("en", catalog.defaultSource("it"))
        assertEquals("en", catalog.defaultSource("fr"))
    }

    @Test
    fun withoutEnglishTheDefaultIsStillASourceWithTargets() {
        val catalog = catalog(declared = listOf("uk", "de", "sw"), realized = listOf("de", "sw"))
        assertEquals("de", catalog.defaultSource("it"))
        assertTrue(catalog.availableTargets(catalog.defaultSource("it")).isNotEmpty())
    }

    private companion object {
        const val CONCEPTS = 60

        /**
         * A one-area catalog: [declared] languages in `languages.json` order, each of
         * [realized] carrying all [CONCEPTS] words, each of [partial] carrying that many.
         */
        fun catalog(
            declared: List<Language>,
            realized: List<Language>,
            partial: Map<Language, Int> = emptyMap(),
        ): Catalog {
            val languages = declared.joinToString(",", "{", "}") { code ->
                """"$code": { "name": "$code", "englishName": "$code", "flag": "🇺🇳" }"""
            }
            val files = mutableMapOf(
                "areas.json" to """[{ "group": "g", "emoji": "📦", "titles": {}, "areas": [{ "area": "core", "emoji": "📦" }] }]""",
                "languages.json" to languages,
                "areas/core/concepts.json" to (0 until CONCEPTS).joinToString(",", "[", "]") {
                    """{ "slug": "w$it", "kind": "noun" }"""
                },
            )
            for ((code, count) in realized.associateWith { CONCEPTS } + partial) {
                files["areas/core/$code.json"] = (0 until count).joinToString(
                    separator = ",",
                    prefix = """{ "title": "Core", "words": {""",
                    postfix = "} }",
                ) { """"w$it": { "text": "$code-w$it" }""" }
            }
            return Catalog.load(MapCatalogSource(files))
        }
    }
}

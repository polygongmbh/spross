package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Join RULES spot-checked against the real catalog. Expectations are derived from the
 * catalog or exercised through a representative entry — never pinned field values, which
 * would measure content rather than code. Exact values belong in [CatalogFixtureTest],
 * which owns its fixture; content validity in [CatalogLintTest]. README §7.
 */
class RealCatalogJoinTest {
    private val catalog get() = RealCatalog.catalog

    /**
     * The join RULE, asserted relationally: a concept emits a card iff the target
     * realizes it and the source realizes either it or — for a feminine — its base,
     * and whichever realization is used can name the target language where it says so.
     * Deriving the expectation from the catalog keeps this green across ordinary
     * content edits while still catching join regressions (dropped feminine
     * fallback, duplicates, wrong seed order). Pinned totals would only ever
     * measure how recently someone bumped them.
     */
    @Test
    fun joinEmitsExactlyTheConceptsBothLanguagesRealize() {
        for (target in listOf("en", "eo", "es", "fr", "it", "sw", "uk")) {
            fun RawRealization?.resolvable(reader: String): Boolean {
                if (this == null) return false
                val marked = (listOf(text) + teaches + accepts).any { LanguageNames.hasLanguageMarker(it) }
                return !marked || catalog.languageName(reader, target) != null
            }
            val expected = catalog.areas.flatMap { area ->
                val sourceWords = area.realizations["de"].orEmpty()
                val targetWords = area.realizations[target].orEmpty()
                area.concepts.filter { concept ->
                    val prompt = sourceWords[concept.slug]
                    targetWords[concept.slug].resolvable(target) && prompt.resolvable("de")
                }.map { it.id }
            }
            assertEquals(expected, catalog.join("de", target).map { it.id }, "de→$target join")
        }
    }

    /** Catastrophe guard: a loose floor, deliberately NOT a pinned per-pair count. */
    @Test
    fun everyGermanPairJoinsSubstantialCoverage() {
        for (target in listOf("en", "eo", "es", "fr", "it", "sw", "uk")) {
            val size = catalog.join("de", target).size
            assertTrue(size > 300, "de→$target joined only $size cards")
        }
    }

    /** A target's concept count is the size of the join it offers. */
    @Test
    fun eachTargetsConceptCountEqualsItsJoinSize() {
        for (target in catalog.availableTargets("de")) {
            assertEquals(catalog.join("de", target.code).size, target.conceptCount, "de→${target.code}")
        }
    }

    @Test
    fun everyLanguagePairIsMutuallyAvailable() {
        for (source in catalog.languages.keys) {
            val codes = catalog.availableTargets(source).map { it.code }
            assertEquals((catalog.languages.keys - source).sorted(), codes.sorted())
        }
    }
}

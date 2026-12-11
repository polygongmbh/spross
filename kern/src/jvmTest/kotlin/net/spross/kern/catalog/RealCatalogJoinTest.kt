package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Join rules checked against the real catalog, relationally rather than by pinned values;
 * exact values belong in [CatalogFixtureTest], content validity in [CatalogLintTest].
 */
class RealCatalogJoinTest {
    private val catalog get() = RealCatalog.catalog

    /** Every declared language can be learned from every other, so the picker offers every pair. */
    @Test
    fun everyLanguagePairIsMutuallyAvailable() {
        for (source in catalog.languages.keys) {
            val codes = catalog.availableTargets(source).map { it.code }
            assertEquals((catalog.languages.keys - source).sorted(), codes.sorted())
        }
    }
}

package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertTrue
import net.spross.kern.catalog.RealCatalog

/** The opposites drill against the SHIPPING catalog, every card past every bar. */
class RealCatalogOppositesTest {

    private fun report(source: String, target: String): OppositesAvailability.Report {
        val catalog = RealCatalog.catalog
        return OppositesAvailability.report(ScrambleFixture.box(catalog.join(source, target)), catalog.oppositePairs)
    }

    @Test
    fun everyLanguageFillsTheDrill() {
        for (target in listOf("de", "en", "eo", "es", "fr", "it", "sw", "uk")) {
            val source = if (target == "en") "de" else "en"
            assertTrue(report(source, target).drillAvailable, "$target has too few pairs")
        }
    }
}

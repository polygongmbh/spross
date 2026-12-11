package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.catalog.countryDrillContent

/**
 * The drill run against the SHIPPING atlas — rules only, never a pinned draw:
 * what must survive every content edit, in every direction the app can be pointed.
 */
class RealCatalogCountryDrillTest {
    private val catalog get() = RealCatalog.catalog

    private fun pairs(): List<Pair<String, String>> =
        catalog.languages.keys.flatMap { source ->
            catalog.languages.keys.filter { it != source }.map { source to it }
        }

    /**
     * Two hundred draws a Sprosse, both directions, every pair: what this catches is a pool
     * that empties out or a task the builder cannot finish — the failures that would land
     * mid-run rather than on the overview.
     */
    @Test
    fun everySprosseSamplesCleanlyInBothDirections() {
        for ((source, target) in pairs()) {
            val content = assertNotNull(catalog.countryDrillContent(source, target), "$source→$target: no atlas")
            for (sprosse in 1..CountryDrill.MAX_SPROSSE) {
                for (reverse in listOf(false, true)) {
                    val rng = Random(sprosse.toLong())
                    var last: String? = null
                    repeat(200) {
                        val task = assertNotNull(
                            CountryDrill.sample(content, sprosse, reverse, last, emptySet(), rng),
                        )
                        // A flag question shows no name at all, so what every task owes is
                        // SOMETHING to go on: a name, or the flag standing in for one.
                        assertTrue(
                            (task.promptText?.isNotBlank() ?: (task.promptEmoji != null)) &&
                                task.display.isNotBlank(),
                            "$source→$target Sprosse $sprosse: blank question",
                        )
                        assertTrue(
                            task.display in task.accepted,
                            "$source→$target Sprosse $sprosse: ${task.id} does not accept its own reveal",
                        )
                        last = task.id
                    }
                }
            }
        }
    }
}

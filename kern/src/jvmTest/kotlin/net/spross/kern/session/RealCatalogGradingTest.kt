package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.model.article

/** Grading against the real catalog: every gendered card accepts the citation form it teaches. */
class RealCatalogGradingTest {
    private val catalog get() = RealCatalog.catalog

    @Test
    fun everyGenderedCardAcceptsTheCitationFormItTeaches() {
        var examined = 0
        for (source in catalog.languages.keys) {
            for (target in catalog.availableTargets(source).map { it.code }) {
                val normalizer = AnswerNormalizer(catalog.languages.getValue(target))
                for (card in catalog.join(source, target)) {
                    val article = card.target.article ?: continue
                    // why: an elided article writes onto its noun — the citation an
                    // it/fr reveal teaches is "l'acqua", never a spaced "l' acqua",
                    // and the authored elided variant is what accepts it.
                    val citation =
                        if (article.endsWith("'")) "$article${card.target.text}" else "$article ${card.target.text}"
                    examined++
                    assertEquals(
                        Match.Exact,
                        normalizer.evaluate(citation, card),
                        "$source→$target ${card.id}: \"$citation\" is not graded exact",
                    )
                }
            }
        }
        assertTrue(examined > 0, "no gendered card was swept at all")
    }
}

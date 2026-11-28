package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.model.article

/**
 * Grading against the real catalog: gendered cards accept their citation forms,
 * an elided article never demotes a correct answer, and the merge index keeps case apart.
 */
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

    /**
     * The elision ruling, end to end on the shipping catalog: an elided article (`l'`)
     * is set apart as a word of its own, so it is stripped and read back like `la`,
     * and a correct typed answer is never demoted.
     */
    @Test
    fun theElidedItalianArticleNeverDemotesACorrectAnswer() {
        val cards = catalog.join("de", "it")
        val normalizer = AnswerNormalizer(catalog.languages.getValue("it"))
        val water = cards.first { it.id == "water" }
        assertEquals(Match.Exact, normalizer.evaluate("acqua", water))
        assertEquals(Match.Exact, normalizer.evaluate("l'acqua", water))
        // A spaced article IS readable — and `la` disagrees with the authored `l'`.
        assertIs<Match.Typo>(normalizer.evaluate("la acqua", water))
        // Spaced articles need no variant: stripping and the read-back just work.
        val sugar = cards.first { it.id == "sugar" }
        assertEquals(Match.Exact, normalizer.evaluate("zucchero", sugar))
        assertEquals(Match.Exact, normalizer.evaluate("lo zucchero", sugar))
        // A synonym carries its own article: the card's `il` never demotes it.
        val vaccination = cards.first { it.id == "vaccination" }
        assertEquals(Match.Exact, normalizer.evaluate("la vaccinazione", vaccination))
    }

    /** The same ruling in French: l'eau grades Exact, la eau demotes, le sucre strips. */
    @Test
    fun theElidedFrenchArticleNeverDemotesACorrectAnswer() {
        val cards = catalog.join("de", "fr")
        val normalizer = AnswerNormalizer(catalog.languages.getValue("fr"))
        val water = cards.first { it.id == "water" }
        assertEquals(Match.Exact, normalizer.evaluate("eau", water))
        assertEquals(Match.Exact, normalizer.evaluate("l'eau", water))
        assertIs<Match.Typo>(normalizer.evaluate("la eau", water))
        val sugar = cards.first { it.id == "sugar" }
        assertEquals(Match.Exact, normalizer.evaluate("sucre", sugar))
        assertEquals(Match.Exact, normalizer.evaluate("le sucre", sugar))
        // An accepted word of the other gender carries its own article.
        val vaccination = cards.first { it.id == "vaccination" }
        assertEquals(Match.Exact, normalizer.evaluate("le vaccin", vaccination))
    }

    /**
     * Case is the difference between two words, and the merge index must keep it.
     * Only a PROMPT form can collide: two concepts that PRINT one word are ambiguous,
     * while one that merely accepts it is not — de `he` takes `sie` because Swahili
     * `yeye` is neither male nor female, and `they` still owns the word it prints.
     */
    @Test
    fun aGermanNounIsNotItsOwnVerb() {
        val cards = catalog.join("en", "de")
        val grader = CatalogAnswerGrader(AnswerNormalizer(catalog.languages.getValue("de")), cards)
        for (card in cards) {
            for (other in grader.conceptsSharing(card.target.text, card)) {
                if (card.target.text !in listOf(other.target.text) + other.target.teaches) continue
                assertEquals(
                    card.target.text, other.target.text,
                    "${card.id} and ${other.id} were merged across a case difference",
                )
            }
        }
    }
}

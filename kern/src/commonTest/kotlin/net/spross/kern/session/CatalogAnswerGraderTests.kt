package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import net.spross.kern.catalog.Fixture
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Realization

/**
 * Catalog-wide produce grading: a form another concept owns is that word, not a
 * slip of the prompted answer. Fixture cards where the join provides the pair,
 * hand-built ones for near-twins the fixture has no reason to carry.
 */
class CatalogAnswerGraderTests {
    private val catalog = Fixture.catalog()
    private val sw = AnswerNormalizer(catalog.languages.getValue("sw"))
    private val uk = AnswerNormalizer(catalog.languages.getValue("uk"))
    private val deToUk = catalog.join("de", "uk")

    private fun joined(cards: List<Card>, id: String): Card = cards.first { it.id == id }

    private fun card(
        id: String,
        source: String,
        target: String,
        kind: CardKind = CardKind.Verb,
        seedIndex: Int = 0,
        lang: String = "sw",
    ): Card = Card(
        id = id, kind = kind, area = "test", emoji = null, seedIndex = seedIndex,
        components = emptyList(),
        source = Realization(lang = "de", text = source),
        target = Realization(lang = lang, text = target),
    )

    @Test
    fun anotherConceptsWordNeverPassesAsATypo() {
        val close = card("close", "schließen", "kufunga", seedIndex = 0)
        val open = card("open", "öffnen", "kufungua", seedIndex = 1)
        // One card at a time, the missing "u" sits inside the budget — the bug.
        assertIs<Match.Typo>(sw.evaluate("kufunga", open))

        val verdict = CatalogAnswerGrader(sw, listOf(close, open)).grade("kufunga", open)
        assertIs<Match.OtherWord>(verdict)
        assertEquals("kufunga", verdict.word)
        assertEquals(listOf("schließen"), verdict.meanings)
    }

    @Test
    fun aWordTheCatalogDoesNotKnowKeepsItsOneCardVerdict() {
        val close = card("close", "schließen", "kufunga")
        val open = card("open", "öffnen", "kufungua", seedIndex = 1)
        val grader = CatalogAnswerGrader(sw, listOf(close, open))
        assertIs<Match.Typo>(grader.grade("kufunguq", open))
    }

    @Test
    fun theRightAnswerWinsOverAFormTwoConceptsShare() {
        val one = card("one", "zumachen", "kufunga", seedIndex = 0)
        val two = card("two", "schließen", "kufunga", seedIndex = 1)
        val grader = CatalogAnswerGrader(sw, listOf(one, two))
        assertEquals(Match.Exact, grader.grade("kufunga", two))
    }

    @Test
    fun teachesAndAcceptsOfOtherConceptsCountAsOwned() {
        val grader = CatalogAnswerGrader(uk, deToUk)
        val door = joined(deToUk, "door")
        // uk mouse carries the variant "мишка".
        val verdict = grader.grade("мишка", door)
        assertIs<Match.OtherWord>(verdict)
        assertEquals("миша", verdict.word)
    }
}

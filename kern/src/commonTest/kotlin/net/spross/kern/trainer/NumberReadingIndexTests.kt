package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.catalog.Fixture
import net.spross.kern.model.LanguageInfo
import net.spross.kern.session.AnswerNormalizer

/**
 * The index resolves a reading to the value it names — pinned on the shapes the
 * collision check depends on: a cardinal, a whole-answer form twin,
 * and the ordinal/cardinal identity split.
 */
class NumberReadingIndexTests {

    @Test
    fun spanishCardinalResolvesToItsValue() {
        assertEquals(setOf<NumberIdentity>(NumberIdentity.Cardinal(70)), lookup(index("es"), "setenta"))
    }

    @Test
    fun ordinalAndCardinalAreDistinctIdentities() {
        val index = index("es")
        assertEquals(
            setOf<NumberIdentity>(NumberIdentity.Cardinal(4)),
            lookup(index, "cuatro"),
        )
        val cuarto = lookup(index, "cuarto")
        assertTrue(cuarto.isNotEmpty(), "cuarto should be indexed as a form reading")
        assertTrue(cuarto.none { it is NumberIdentity.Cardinal }, "cuarto is no cardinal: $cuarto")
    }

    @Test
    fun spanishFractionAndOrdinalTwinsSplitApart() {
        val index = index("es")
        val fraction = lookup(index, "un décimo")
        val ordinal = lookup(index, "undécimo")
        assertTrue(fraction.isNotEmpty() && ordinal.isNotEmpty())
        assertTrue((fraction intersect ordinal).isEmpty(), "1/10 and 11th must be disjoint")
    }

    @Test
    fun aWordThatNamesNoValueResolvesEmpty() {
        assertEquals(emptySet(), lookup(index("es"), "menos"))
        assertEquals(emptySet(), lookup(index("es"), "setnta"))
    }

    private fun lookup(index: NumberReadingIndex, raw: String): Set<NumberIdentity> =
        index.values(index.normalizer.comparisonForms(raw, verbLeniency = false).first())

    private fun index(language: String): NumberReadingIndex {
        val info = Fixture.catalog().languages[language]
            ?: LanguageInfo(language, language, language, "🏳️")
        return NumberReadingIndex(language, AnswerNormalizer.drill(info))
    }
}

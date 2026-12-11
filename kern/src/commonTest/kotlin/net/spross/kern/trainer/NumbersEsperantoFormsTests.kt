package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The vocabulary spec for Esperanto's number forms, authored from the language research.
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersEsperantoFormsTests {

    @Test
    fun esperantoNegativesAreMinusPlusTheCardinal() {
        assertCanonical("eo", NumberValue.Negative(45), "minus kvardek kvin")
        // The x-system spelling grades behind the form word exactly as it does bare.
        assertAccepts("eo", NumberValue.Negative(9), "minus naux")
    }

    @Test
    fun esperantoDecimalsReadEachDigitAfterKomo() {
        assertCanonical("eo", NumberValue.Decimal(3, "45"), "tri komo kvar kvin")
        assertAccepts("eo", NumberValue.Decimal(3, "45"), "tri komo kvardek kvin")
    }

    /** procento is a counted noun, so it pluralizes. */
    @Test
    fun esperantoPercentCountsTheNoun() {
        assertCanonical("eo", NumberValue.Percent(1), "unu procento")
        assertCanonical("eo", NumberValue.Percent(25), "dudek kvin procentoj")
    }

    /**
     * Frequency is the adverbial accusative, which every numeral takes; the -foje adverb
     * rides along only where the numeral is one word, since that is as far as it welds.
     */
    @Test
    fun esperantoMultiplicativesCountFojoInTheAccusative() {
        assertCanonical("eo", NumberValue.Multiplicative(1), "unu fojon")
        assertCanonical("eo", NumberValue.Multiplicative(21), "dudek unu fojojn")
        assertAccepts("eo", NumberValue.Multiplicative(3), "trifoje")
        assertRejects("eo", NumberValue.Multiplicative(21), "dudek unufoje")
    }

    @Test
    fun esperantoFractionsAreOnNouns() {
        assertCanonical("eo", NumberValue.Fraction(1, 2), "duono")
        assertCanonical("eo", NumberValue.Fraction(2, 3), "du trionoj")
        // A compound denominator closes up: spaced, "dek duono" would name ten halves.
        assertCanonical("eo", NumberValue.Fraction(5, 12), "kvin dek-duonoj")
    }

    /** The ordinal is the whole numeral hyphenated and given -a, with no ceiling to author. */
    @Test
    fun esperantoOrdinalsSuffixTheWholeNumeral() {
        assertCanonical("eo", NumberValue.Ordinal(3), "tria")
        assertCanonical("eo", NumberValue.Ordinal(21), "dudek-unua")
    }

    /**
     * A forms task names the form it asks, so the app can introduce a mark the first time
     * it appears instead of leaving it to be discovered in a failure. Every other kind
     * leaves the key null — nothing else has a notation to introduce.
     */
    @Test
    fun everyFormsTaskNamesItsForm() {
        val rng = Random(41)
        val keys = mutableSetOf<String>()
        repeat(400) {
            val task = Numbers.sample(NumbersReading.Form, "de", FORMS_MAX_SPROSSE, rng)
            keys += assertNotNull(task.formKey, task.prompt)
        }
        assertEquals(NumberForm.entries.map { it.key }.toSet(), keys)
        for (kind in listOf(NumbersReading.Cardinal, NumbersReading.Year, NumbersReading.Clock)) {
            assertNull(Numbers.sample(kind, "de", 1, Random(7)).formKey, "$kind")
        }
    }

    /** eŭro and cendo are counted nouns, so both pluralize. */
    @Test
    fun esperantoPricesNameBothAmounts() {
        val euro = Currency.Euro
        assertCanonical("eo", NumberValue.Price(3, 50, euro), "tri eŭroj kaj kvindek cendoj")
        assertAccepts("eo", NumberValue.Price(3, 50, euro), "tri euxroj kaj kvindek cendoj")
        assertCanonical("eo", NumberValue.Price(0, 1, euro), "unu cendo")
    }
}

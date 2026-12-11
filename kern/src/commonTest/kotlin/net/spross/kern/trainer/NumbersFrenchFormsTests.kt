package net.spross.kern.trainer

import kotlin.test.Test

/**
 * The vocabulary spec for French's number forms, authored from the Académie française,
 * Grevisse and the BDL.
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersFrenchFormsTests {

    @Test
    fun frenchNegativesAreMoinsPlusTheCardinal() {
        assertCanonical("fr", NumberValue.Negative(45), "moins quarante-cinq")
    }

    @Test
    fun frenchDecimalsReadEachDigitAndOfferTheRunTogetherOne() {
        assertCanonical("fr", NumberValue.Decimal(3, "45"), "trois virgule quatre cinq")
        assertAccepts("fr", NumberValue.Decimal(3, "45"), "trois virgule quarante-cinq")
        // A leading zero after the mark has no run-together reading.
        assertRejects("fr", NumberValue.Decimal(0, "05"), "zéro virgule cinq")
    }

    @Test
    fun frenchPercentIsTwoWords() {
        assertCanonical("fr", NumberValue.Percent(21), "vingt et un pour cent")
    }

    /** fois is feminine, so the numeral agrees: "vingt et une fois", never "vingt et un fois". */
    @Test
    fun frenchMultiplicativesCountFoisInTheFeminine() {
        assertCanonical("fr", NumberValue.Multiplicative(21), "vingt et une fois")
        assertRejects("fr", NumberValue.Multiplicative(21), "vingt et un fois")
    }

    /** Halves, thirds and quarters are suppletive; from a fifth the fraction noun IS the ordinal. */
    @Test
    fun frenchFractionsAreOrdinalsWithDemiTiersAndQuartSuppleted() {
        assertCanonical("fr", NumberValue.Fraction(1, 2), "un demi")
        assertAccepts("fr", NumberValue.Fraction(1, 2), "la moitié")
        assertCanonical("fr", NumberValue.Fraction(2, 3), "deux tiers")
        assertCanonical("fr", NumberValue.Fraction(3, 4), "trois quarts")
        assertCanonical("fr", NumberValue.Fraction(5, 8), "cinq huitièmes")
    }

    /** -ième lands on the last segment, and only the first is suppletive. */
    @Test
    fun frenchOrdinalsAddIemeToTheLastSegment() {
        assertCanonical("fr", NumberValue.Ordinal(1), "premier")
        assertCanonical("fr", NumberValue.Ordinal(2), "deuxième")
        assertAccepts("fr", NumberValue.Ordinal(2), "second")
        assertCanonical("fr", NumberValue.Ordinal(9), "neuvième")
        assertCanonical("fr", NumberValue.Ordinal(21), "vingt et unième")
        // The plural mark of a multiplied vingt goes.
        assertCanonical("fr", NumberValue.Ordinal(80), "quatre-vingtième")
    }

    /** euro and centime pluralize, and a multiplied vingt or cent keeps its -s before them. */
    @Test
    fun frenchPricesAreReadTheWayATillSaysThem() {
        val euro = Currency.Euro
        assertCanonical("fr", NumberValue.Price(3, 50, euro), "trois euros cinquante")
        assertAccepts("fr", NumberValue.Price(3, 50, euro), "trois euros et cinquante centimes")
        assertCanonical("fr", NumberValue.Price(1, 0, euro), "un euro")
        assertCanonical("fr", NumberValue.Price(80, 0, euro), "quatre-vingts euros")
        assertCanonical("fr", NumberValue.Price(0, 50, euro), "cinquante centimes")
    }
}

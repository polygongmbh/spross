package net.spross.kern.trainer

import kotlin.test.Test

/**
 * The vocabulary spec for German's number forms, authored from Duden, DWDS and Wikipedia's
 * "Zahlwort".
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersGermanFormsTests {

    @Test
    fun germanNegativesAreMinusPlusTheCardinal() {
        assertCanonical("de", NumberValue.Negative(45), "minus fünfundvierzig")
    }

    @Test
    fun germanDecimalsReadEachDigitAndOfferTheRunTogetherOne() {
        assertCanonical("de", NumberValue.Decimal(3, "45"), "drei Komma vier fünf")
        assertAccepts("de", NumberValue.Decimal(3, "45"), "drei Komma fünfundvierzig")
        // The standalone "eins" is right here and nowhere else — no noun follows the comma.
        assertCanonical("de", NumberValue.Decimal(1, "5"), "eins Komma fünf")
        assertRejects("de", NumberValue.Decimal(0, "05"), "null Komma fünf")
    }

    @Test
    fun germanPercentTakesTheAttributiveOne() {
        assertCanonical("de", NumberValue.Percent(1), "ein Prozent")
        assertCanonical("de", NumberValue.Percent(45), "fünfundvierzig Prozent")
    }

    @Test
    fun germanMultiplicativesAreOneLowercaseWord() {
        assertCanonical("de", NumberValue.Multiplicative(3), "dreimal")
        assertAccepts("de", NumberValue.Multiplicative(3), "drei Mal")
    }

    @Test
    fun germanFractionsBuildTheDenominatorFromTheOrdinalStem() {
        // A half is suppletive.
        assertCanonical("de", NumberValue.Fraction(1, 2), "ein halb")
        assertAccepts("de", NumberValue.Fraction(1, 2), "die Hälfte")
        assertCanonical("de", NumberValue.Fraction(2, 3), "zwei Drittel")
        assertCanonical("de", NumberValue.Fraction(1, 7), "ein Siebtel")
        assertCanonical("de", NumberValue.Fraction(5, 12), "fünf Zwölftel")
    }

    @Test
    fun germanOrdinalsSwitchFromTeToSteAtTwenty() {
        assertCanonical("de", NumberValue.Ordinal(1), "erste")
        assertCanonical("de", NumberValue.Ordinal(3), "dritte")
        assertCanonical("de", NumberValue.Ordinal(19), "neunzehnte")
        assertCanonical("de", NumberValue.Ordinal(21), "einundzwanzigste")
    }

    /** What a till says — Euro and Cent never pluralize, and the count before them is "ein". */
    @Test
    fun germanPricesAreReadTheWayATillSaysThem() {
        val euro = Currency.Euro
        assertCanonical("de", NumberValue.Price(3, 50, euro), "drei Euro fünfzig")
        assertAccepts("de", NumberValue.Price(3, 50, euro), "drei fünfzig")
        assertCanonical("de", NumberValue.Price(1, 50, euro), "ein Euro fünfzig")
        assertCanonical("de", NumberValue.Price(0, 50, euro), "fünfzig Cent")
        assertCanonical("de", NumberValue.Price(3, 5, euro), "drei Euro fünf Cent")
    }
}

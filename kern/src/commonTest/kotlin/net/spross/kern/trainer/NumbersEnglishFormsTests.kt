package net.spross.kern.trainer

import kotlin.test.Test

/**
 * The vocabulary spec for English's number forms, authored from Wikipedia's "English numerals"
 * and Wiktionary's "per cent".
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersEnglishFormsTests {

    @Test
    fun englishNegativesReadMinusAndNegative() {
        assertCanonical("en", NumberValue.Negative(45), "minus forty-five")
        assertAccepts("en", NumberValue.Negative(45), "negative forty-five")
    }

    @Test
    fun englishDecimalsSpellEveryDigitAfterThePoint() {
        assertCanonical("en", NumberValue.Decimal(3, "45"), "three point four five")
        assertAccepts("en", NumberValue.Decimal(0, "05"), "nought point oh five")
    }

    @Test
    fun englishPercentTakesBothSpellingsOfTheWord() {
        assertCanonical("en", NumberValue.Percent(45), "forty-five percent")
        assertAccepts("en", NumberValue.Percent(45), "forty-five per cent")
    }

    @Test
    fun englishMultiplicativesAreOnceTwiceThenTimes() {
        assertCanonical("en", NumberValue.Multiplicative(1), "once")
        assertCanonical("en", NumberValue.Multiplicative(2), "twice")
        assertCanonical("en", NumberValue.Multiplicative(3), "three times")
    }

    @Test
    fun englishFractionsAreOrdinalsWithHalfAndQuarterSuppleted() {
        assertCanonical("en", NumberValue.Fraction(1, 2), "one half")
        assertCanonical("en", NumberValue.Fraction(3, 4), "three quarters")
        assertAccepts("en", NumberValue.Fraction(3, 4), "three fourths")
        assertCanonical("en", NumberValue.Fraction(5, 8), "five eighths")
    }

    @Test
    fun englishOrdinalsChangeOnlyTheLastSegment() {
        assertCanonical("en", NumberValue.Ordinal(12), "twelfth")
        assertCanonical("en", NumberValue.Ordinal(20), "twentieth")
        assertCanonical("en", NumberValue.Ordinal(21), "twenty-first")
        assertCanonical("en", NumberValue.Ordinal(100), "one hundredth")
    }

    @Test
    fun englishPricesNameTheDollarsAndTheCents() {
        val dollar = Currency.Dollar
        assertCanonical("en", NumberValue.Price(3, 50, dollar), "three dollars and fifty cents")
        assertAccepts("en", NumberValue.Price(3, 50, dollar), "three fifty")
        assertCanonical("en", NumberValue.Price(1, 0, dollar), "one dollar")
        assertCanonical("en", NumberValue.Price(0, 50, dollar), "fifty cents")
    }
}

package net.spross.kern.trainer

import kotlin.test.Test

/**
 * The vocabulary spec for Italian's number forms, authored from the language research.
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersItalianFormsTests {

    @Test
    fun italianNegativesAreMenoPlusTheCardinal() {
        assertCanonical("it", NumberValue.Negative(45), "meno quarantacinque")
    }

    @Test
    fun italianDecimalsReadEachDigitAndOfferTheRunTogetherOne() {
        assertCanonical("it", NumberValue.Decimal(3, "45"), "tre virgola quattro cinque")
        assertAccepts("it", NumberValue.Decimal(3, "45"), "tre virgola quarantacinque")
        // punto names the thousands dot in Italian, so reading it would say another number.
        assertRejects("it", NumberValue.Decimal(3, "7"), "tre punto sette")
    }

    /** «per cento» is a preposition plus a noun, so uno neither apocopates nor welds. */
    @Test
    fun italianPercentKeepsTheNumeralWhole() {
        assertCanonical("it", NumberValue.Percent(21), "ventuno per cento")
    }

    /** volta is feminine, and from 21 the numeral apocopates before the noun it counts. */
    @Test
    fun italianMultiplicativesCountVolteAndApocopateBeforeThem() {
        assertCanonical("it", NumberValue.Multiplicative(1), "una volta")
        assertCanonical("it", NumberValue.Multiplicative(2), "due volte")
        assertCanonical("it", NumberValue.Multiplicative(21), "ventun volte")
    }

    @Test
    fun italianFractionsApocopateTheNumeratorAndPluralizeTheDenominator() {
        assertCanonical("it", NumberValue.Fraction(1, 2), "un mezzo")
        assertAccepts("it", NumberValue.Fraction(1, 2), "la metà")
        assertCanonical("it", NumberValue.Fraction(1, 3), "un terzo")
        assertCanonical("it", NumberValue.Fraction(5, 8), "cinque ottavi")
        // Past ten the fraction noun IS the -esimo ordinal.
        assertCanonical("it", NumberValue.Fraction(5, 12), "cinque dodicesimi")
    }

    @Test
    fun italianOrdinalsAreSuppletiveToTenAndProductiveAfterIt() {
        assertCanonical("it", NumberValue.Ordinal(3), "terzo")
        assertCanonical("it", NumberValue.Ordinal(11), "undicesimo")
        assertCanonical("it", NumberValue.Ordinal(21), "ventunesimo")
        // The suffix eats the cardinal's last vowel — except where that vowel is stressed
        // (ventitré) or part of a diphthong (ventisei), which both survive it.
        assertCanonical("it", NumberValue.Ordinal(23), "ventitreesimo")
        assertCanonical("it", NumberValue.Ordinal(26), "ventiseiesimo")
    }

    /** euro is invariable, and a count ending in uno apocopates before it. */
    @Test
    fun italianPricesAreEuroECents() {
        val euro = Currency.Euro
        assertCanonical("it", NumberValue.Price(3, 50, euro), "tre euro e cinquanta")
        assertAccepts("it", NumberValue.Price(3, 50, euro), "tre e cinquanta")
        assertCanonical("it", NumberValue.Price(2, 0, euro), "due euro")
        assertCanonical("it", NumberValue.Price(21, 0, euro), "ventun euro")
        assertCanonical("it", NumberValue.Price(0, 1, euro), "un centesimo")
    }
}

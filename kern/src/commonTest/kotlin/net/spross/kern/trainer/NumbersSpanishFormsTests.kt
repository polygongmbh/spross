package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The vocabulary spec for Spanish's number forms, authored from the RAE's DPD, Ortografía and
 * Nueva gramática.
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersSpanishFormsTests {

    @Test
    fun spanishNegativesAreMenosPlusTheCardinal() {
        assertCanonical("es", NumberValue.Negative(45), "menos cuarenta y cinco")
    }

    @Test
    fun spanishDecimalsTakeBothSeparatorWordsAndBothReadings() {
        assertCanonical("es", NumberValue.Decimal(3, "45"), "tres coma cuatro cinco")
        assertAccepts("es", NumberValue.Decimal(3, "45"), "tres punto cuarenta y cinco")
        assertRejects("es", NumberValue.Decimal(0, "05"), "cero coma cinco")
    }

    /** RAE: uno apocopates only immediately before a noun, and «por ciento» is not one. */
    @Test
    fun spanishPercentRefusesTheApocopatedNumeral() {
        assertCanonical("es", NumberValue.Percent(21), "veintiuno por ciento")
        assertRejects("es", NumberValue.Percent(21), "veintiún por ciento")
    }

    /** vez is feminine, so the numeral agrees: "veintiuna veces", never "veintiún veces". */
    @Test
    fun spanishMultiplicativesCountVecesInTheFeminine() {
        assertCanonical("es", NumberValue.Multiplicative(1), "una vez")
        assertCanonical("es", NumberValue.Multiplicative(21), "veintiuna veces")
    }

    @Test
    fun spanishFractionsApocopateTheNumeratorAndOfferTheParteForm() {
        assertCanonical("es", NumberValue.Fraction(1, 2), "un medio")
        assertAccepts("es", NumberValue.Fraction(1, 2), "la mitad")
        assertCanonical("es", NumberValue.Fraction(1, 3), "un tercio")
        assertCanonical("es", NumberValue.Fraction(2, 3), "dos tercios")
        assertAccepts("es", NumberValue.Fraction(2, 3), "dos terceras partes")
        assertCanonical("es", NumberValue.Fraction(5, 8), "cinco octavos")
        // From 11 the productive -avo leads and the etymological ordinal grades beside it.
        assertCanonical("es", NumberValue.Fraction(5, 12), "cinco doceavos")
        assertAccepts("es", NumberValue.Fraction(5, 12), "cinco duodécimos")
    }

    @Test
    fun spanishOrdinalsAreAnAuthoredTableThroughTwelve() {
        assertCanonical("es", NumberValue.Ordinal(3), "tercero")
        assertAccepts("es", NumberValue.Ordinal(3), "tercera")
        assertCanonical("es", NumberValue.Ordinal(11), "undécimo")
        assertAccepts("es", NumberValue.Ordinal(11), "decimoprimero")
        // -avo forms are exclusively fractional (DPD: «el onceavo aniversario» is wrong).
        assertRejects("es", NumberValue.Ordinal(11), "onceavo")
        // Past the authored table Spanish reaches for the cardinal, so there is no reading.
        assertEquals(emptyList(), readings("es", NumberValue.Ordinal(20)))
    }

    /** euro and céntimo are masculine nouns, so a count before either apocopates. */
    @Test
    fun spanishPricesAreEurosConCents() {
        val euro = Currency.Euro
        assertCanonical("es", NumberValue.Price(3, 50, euro), "tres euros con cincuenta")
        assertAccepts("es", NumberValue.Price(3, 50, euro), "tres cincuenta")
        assertCanonical("es", NumberValue.Price(21, 0, euro), "veintiún euros")
        assertCanonical("es", NumberValue.Price(0, 1, euro), "un céntimo")
    }
}

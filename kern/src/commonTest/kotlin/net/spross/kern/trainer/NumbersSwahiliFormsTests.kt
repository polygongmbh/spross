package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The vocabulary spec for Swahili's number forms, authored from Almasi's grammar and the TIE
 * Hisabati series.
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersSwahiliFormsTests {

    @Test
    fun swahiliNegativesLeadWithHasi() {
        assertCanonical("sw", NumberValue.Negative(365), "hasi mia tatu na sitini na tano")
        // The na-less spelling grades behind the form word exactly as it does in the drill.
        assertAccepts("sw", NumberValue.Negative(365), "hasi mia tatu sitini tano")
    }

    @Test
    fun swahiliDecimalsReadEachDigitAfterNukta() {
        assertCanonical("sw", NumberValue.Decimal(3, "40"), "tatu nukta nne sifuri")
        assertAccepts("sw", NumberValue.Decimal(3, "7"), "tatu pointi saba")
    }

    @Test
    fun swahiliPercentAndMultiplicativesPutTheNounFirst() {
        assertCanonical("sw", NumberValue.Percent(45), "asilimia arobaini na tano")
        assertAccepts("sw", NumberValue.Percent(70), "sabini kwa mia")
        assertCanonical("sw", NumberValue.Multiplicative(2), "mara mbili")
    }

    @Test
    fun swahiliFractionsAreTheThreeArabicNounsWithThePostposedNumerator() {
        assertCanonical("sw", NumberValue.Fraction(1, 2), "nusu")
        assertCanonical("sw", NumberValue.Fraction(2, 3), "theluthi mbili")
        assertCanonical("sw", NumberValue.Fraction(3, 4), "robo tatu")
        // The periphrasis takes N-class concord from the numerator: ya for one part, za for more.
        assertAccepts("sw", NumberValue.Fraction(1, 3), "sehemu moja ya tatu")
        assertAccepts("sw", NumberValue.Fraction(2, 3), "sehemu mbili za tatu")
    }

    /**
     * Past a quarter the sources give three incompatible systems, so the drill stops there
     * — and there is no citable bare ordinal at all: the concord slot needs a noun.
     */
    @Test
    fun swahiliDrawsNeitherLargerDenominatorsNorOrdinals() {
        val limits = Numbers.pack("sw").formLimits
        assertTrue(limits.fractionDenominators.all { it <= 4 })
        assertTrue(limits.ordinalRange.isEmpty(), "sw must reach no ordinal")
        assertEquals(emptyList(), readings("sw", NumberValue.Ordinal(3)))
    }

    /** shilingi leads its N-class numeral, and a Tanzanian price is a whole sum. */
    @Test
    fun swahiliPricesAreShilingiAndTheSum() {
        val shilling = Currency.Shilling
        assertCanonical("sw", NumberValue.Price(3500, 0, shilling), "shilingi elfu tatu na mia tano")
    }
}

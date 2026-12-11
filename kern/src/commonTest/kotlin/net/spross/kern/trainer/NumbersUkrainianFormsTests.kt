package net.spross.kern.trainer

import kotlin.test.Test

/**
 * The vocabulary spec for Ukrainian's number forms, authored from Український правопис 2019
 * and the УДХТУ «Числівник» booklet.
 * It is never read back off the generator: a reading that changes here is a claim about the
 * language, not about the code.
 * The helpers it asserts through are `NumberFormsFixture`'s.
 */
class NumbersUkrainianFormsTests {

    @Test
    fun ukrainianNegativesCarryTheCardinalsOwnVariants() {
        assertCanonical("uk", NumberValue.Negative(21), "мінус двадцять один")
        assertAccepts("uk", NumberValue.Negative(21), "мінус двадцять одна")
    }

    /** The place comes from the digit COUNT, and the whole part takes the feminine. */
    @Test
    fun ukrainianDecimalsNameThePlaceAndTakeTheFeminineWholePart() {
        assertCanonical("uk", NumberValue.Decimal(1, "5"), "одна ціла п'ять десятих")
        assertCanonical("uk", NumberValue.Decimal(2, "34"), "дві цілих тридцять чотири сотих")
        assertCanonical("uk", NumberValue.Decimal(0, "05"), "нуль цілих п'ять сотих")
    }

    @Test
    fun ukrainianPercentAgreesWithTheLastDigit() {
        assertCanonical("uk", NumberValue.Percent(21), "двадцять один відсоток")
        assertCanonical("uk", NumberValue.Percent(2), "два відсотки")
        assertCanonical("uk", NumberValue.Percent(11), "одинадцять відсотків")
        assertCanonical("uk", NumberValue.Percent(45), "сорок п'ять відсотків")
    }

    @Test
    fun ukrainianMultiplicativesCountRaziv() {
        assertCanonical("uk", NumberValue.Multiplicative(1), "один раз")
        assertCanonical("uk", NumberValue.Multiplicative(2), "два рази")
        assertAccepts("uk", NumberValue.Multiplicative(2), "двічі")
        assertCanonical("uk", NumberValue.Multiplicative(5), "п'ять разів")
        // "N-fold" is a factor, not a count of occasions.
        assertRejects("uk", NumberValue.Multiplicative(2), "удвічі")
    }

    @Test
    fun ukrainianFractionsPutTheDenominatorInTheGenitivePlural() {
        assertCanonical("uk", NumberValue.Fraction(1, 8), "одна восьма")
        assertCanonical("uk", NumberValue.Fraction(2, 3), "дві третіх")
        // The 2007 edition's nominative plural for numerators 2–4 is still in wide print.
        assertAccepts("uk", NumberValue.Fraction(2, 3), "дві треті")
        assertCanonical("uk", NumberValue.Fraction(5, 6), "п'ять шостих")
        // The -ин suffix already means one, so the noun grades bare and never after "одна".
        assertAccepts("uk", NumberValue.Fraction(1, 3), "третина")
        assertRejects("uk", NumberValue.Fraction(1, 3), "одна третина")
    }

    @Test
    fun ukrainianOrdinalsInflectOnlyTheLastWord() {
        assertCanonical("uk", NumberValue.Ordinal(3), "третій")
        assertAccepts("uk", NumberValue.Ordinal(3), "третя")
        assertCanonical("uk", NumberValue.Ordinal(40), "сороковий")
        assertCanonical("uk", NumberValue.Ordinal(21), "двадцять перший")
    }

    /** гривня and копійка are feminine, and both take the three-way count form. */
    @Test
    fun ukrainianPricesCountHryvniasAndKopecks() {
        val hryvnia = Currency.Hryvnia
        assertCanonical("uk", NumberValue.Price(45, 50, hryvnia), "сорок п'ять гривень п'ятдесят копійок")
        assertCanonical("uk", NumberValue.Price(1, 0, hryvnia), "одна гривня")
        assertCanonical("uk", NumberValue.Price(2, 0, hryvnia), "дві гривні")
        assertCanonical("uk", NumberValue.Price(21, 0, hryvnia), "двадцять одна гривня")
    }
}

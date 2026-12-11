package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Forms GENERATOR: which values each Sprosse draws, how the prompt is written, and
 * what the reversed task takes back. The readings themselves are pinned separately
 * (`Numbers<Language>FormsTests`, one file per language) — this file never asserts a word.
 */
class NumbersFormSprosseTests {

    private val authored = Numbers.languages.filter(Numbers::supportsForms)

    private fun limits(language: String) = Numbers.pack(language).formLimits

    private fun draws(language: String, sprosse: Int, count: Int = 200): List<NumberValue> {
        val rng = Random(0x5EED + sprosse)
        return List(count) { checkNotNull(drawForm(limits(language), sprosse, rng)) }
    }

    // The ladder

    @Test
    fun eachOfTheFirstSevenSprossenAddsOneFormAndKeepsTheOnesBelow() {
        for (sprosse in 1..7) {
            assertEquals(NumberForm.entries.take(sprosse).toSet(), sprosseForms(sprosse))
        }
        for (sprosse in 8..Numbers.maxSprosse(NumbersReading.Form)) {
            assertEquals(NumberForm.entries.toSet(), sprosseForms(sprosse), "Sprosse $sprosse widens, adds nothing")
        }
    }

    // The Mix magnitude

    /** Under Mix a form is sized by the Numbers Sprosse, so Sprosse 1's "−7" becomes a seven-digit negative. */
    @Test
    fun theMixMagnitudeWidensTheFormsThatHaveOne() {
        val rng = Random(0x111)
        val limits = FormLimits(forms = setOf(NumberForm.Negative))
        repeat(50) {
            val value = drawForm(limits, sprosse = 1, rng = rng, magnitudeDigits = 7)
            assertTrue(value is NumberValue.Negative && value.magnitude >= 1_000_000, "seven digits asked for, got $value")
        }
    }

    @Test
    fun everySprosseStaysInsideTheLanguagesOwnLimits() {
        for (language in authored) {
            val limits = limits(language)
            for (sprosse in 1..Numbers.maxSprosse(NumbersReading.Form)) {
                for (value in draws(language, sprosse)) {
                    assertTrue(value.form in limits.forms, "$language Sprosse $sprosse drew ${value.form}")
                    when (value) {
                        is NumberValue.Fraction -> assertReduced(value, limits, "$language Sprosse $sprosse")
                        is NumberValue.Ordinal ->
                            assertTrue(value.n in limits.ordinalRange, "$language Sprosse $sprosse: $value")
                        is NumberValue.Price -> assertPriced(value, limits, "$language Sprosse $sprosse")
                        // A trailing zero is a real reading ("3,40"), an all-zero fraction is degenerate.
                        is NumberValue.Decimal ->
                            assertTrue(value.fractionDigits.any { it != '0' }, "$language Sprosse $sprosse: $value")
                        else -> Unit
                    }
                }
            }
        }
    }

    /** A price is drawn in the pack's own currency, on its step, and is never nothing at all. */
    private fun assertPriced(value: NumberValue.Price, limits: FormLimits, where: String) {
        assertEquals(limits.currency, value.currency, where)
        assertEquals(0L, value.units % value.currency.step, "$where: $value")
        assertTrue(value.cents in 0..99, "$where: $value")
        if (!value.currency.minorUnit) assertEquals(0L, value.cents, "$where: $value")
        assertTrue(value.units + value.cents > 0, "$where: $value")
    }

    private fun assertReduced(value: NumberValue.Fraction, limits: FormLimits, where: String) {
        assertTrue(value.denominator.toInt() in limits.fractionDenominators, "$where: $value")
        assertTrue(value.denominator <= 12, "$where: $value")
        assertTrue(value.numerator in 1 until value.denominator, "$where: $value")
        assertEquals(1L, gcd(value.numerator, value.denominator), "$where: $value is not reduced")
    }

    /**
     * A Sprosse offering nothing this language reads still has to draw: the pack's own set
     * stands in. Sprosse 1 is negatives, so a fractions-only language draws a fraction there.
     */
    @Test
    fun aSprosseWithNothingToOfferFallsBackToTheLanguagesOwnForms() {
        val fractionsOnly = FormLimits(forms = setOf(NumberForm.Fraction))
        val value = drawForm(fractionsOnly, sprosse = 1, rng = Random(7))
        assertTrue(value is NumberValue.Fraction, "expected the pack's own form, got $value")
    }

    @Test
    fun aLanguageThatReadsNoFormDrawsNothing() {
        assertNull(drawForm(FormLimits(), sprosse = 5, rng = Random(7)))
    }

    // The prompt

    @Test
    fun theWrittenFormIsNeutralExceptForTheDecimalMark() {
        assertEquals("3,7", renderForm(NumberValue.Decimal(3, "7"), ',', grouped = false))
        assertEquals("3.7", renderForm(NumberValue.Decimal(3, "7"), '.', grouped = false))
        assertEquals("3/4", renderForm(NumberValue.Fraction(3, 4), ',', grouped = false))
    }

    /** A price wears its currency's tag, and a whole amount shows no cents. */
    @Test
    fun aPriceIsWrittenTheWayItsTagIs() {
        assertEquals("3,50\u00A0€", renderForm(NumberValue.Price(3, 50, Currency.Euro), ',', grouped = false))
        assertEquals("3\u00A0€", renderForm(NumberValue.Price(3, 0, Currency.Euro), ',', grouped = false))
        assertEquals("$3.50", renderForm(NumberValue.Price(3, 50, Currency.Dollar), '.', grouped = false))
    }

    @Test
    fun groupingReachesTheIntegerPartOnly() {
        assertEquals("-12\u202F345", renderForm(NumberValue.Negative(12345), ',', grouped = true))
        assertEquals("999,1234", renderForm(NumberValue.Decimal(999, "1234"), ',', grouped = true))
    }

    // Sampling

    // Reverse

    private fun formTask(language: String, prompt: String, display: String = prompt): NumbersTask =
        NumbersTask(NumbersReading.Form, language, prompt, listOf("reading"), "reading", promptDisplay = display)

    private fun reversedAccepted(language: String, prompt: String) =
        Numbers.reversed(formTask(language, prompt)).accepted

    /** A reversed form grades the other decimal mark, and the number without its mark or tag. */
    @Test
    fun aReversedFormGradesTheOtherMarkAndTheBareNumber() {
        assertTrue("3.7" in reversedAccepted("de", "3,7"))
        assertTrue("45" in reversedAccepted("de", "45\u202F%"))
        // The sign is the number, so it never drops.
        assertFalse("45" in reversedAccepted("de", "-45"))
    }

    @Test
    fun aReversedFormRevealsTheGroupedWriting() {
        val back = Numbers.reversed(formTask("de", "-12345", "-12\u202F345"))
        assertEquals("-12\u202F345", back.display)
        assertEquals(listOf("-12\u202F345", "-12345"), back.accepted)
    }

    private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
}

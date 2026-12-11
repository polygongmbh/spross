package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NumbersHintsTests {

    @Test
    fun placeValueHintsCoverEveryDigitLength() {
        // 1 digit has no place word; 2…10 all do, for every authored language.
        for (lang in Numbers.languages) {
            assertNull(Numbers.placeValueHint(1, lang))
            for (digits in 2..Numbers.maxSprosse(NumbersReading.Cardinal)) {
                assertNotNull(Numbers.placeValueHint(digits, lang), "$lang missing place hint for $digits digits")
            }
            assertNull(Numbers.placeValueHint(11, lang))
        }
    }

    @Test
    fun placeValueHintsAreTheExpectedWords() {
        // Spanish counts 10^9 as "mil millones" — no short-scale billion.
        assertEquals("mil millones", Numbers.placeValueHint(10, "es"))
        // Esperanto's scale words are nouns, so the place hint is the counted plural.
        assertEquals("dek milionoj", Numbers.placeValueHint(8, "eo"))
    }

    @Test
    fun unauthoredLanguagesHaveNoHintsAndNoTrainer() {
        assertNull(Numbers.placeValueHint(3, "pt"))
        assertTrue(!Numbers.supports("pt"))
    }
}

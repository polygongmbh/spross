package net.spross.kern.fsrs

import kotlin.test.Test
import kotlin.test.assertTrue
import net.spross.kern.box.GROWING_STABILITY
import net.spross.kern.box.fsrsParameters
import net.spross.kern.model.BoxConfig
import net.spross.kern.model.Rating

/**
 * Behavioral expectations under the PRODUCT configuration ([BoxConfig.product],
 * mapped by [fsrsParameters]). Self-computed, NOT reference vectors — they pin
 * contract choices, not upstream numerics.
 */
class FsrsBehavioralTest {

    private val productParameters = BoxConfig.product().fsrsParameters()

    // The bar sits in the gap between the two first answers that pass: a first Good
    // stays UNDER it while a first Easy clears it. That gap is what the one landed bar
    // is calibrated for — a first Good is as easily an emoji recognized as a word
    // recalled, so the word keeps its support into the next review, and only an Easy
    // (earned by a fast Knew, never picked) lands on sight.
    @Test
    fun theLandedBarSeparatesAGoodFirstAnswerFromAnEasyOne() {
        val fsrs = Fsrs(productParameters)
        assertTrue(fsrs.nextMemory(null, 0.0, Rating.Good).stability < GROWING_STABILITY)
        assertTrue(fsrs.nextMemory(null, 0.0, Rating.Easy).stability >= GROWING_STABILITY)
    }
}

package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The German cardinal's second spelling: what the generator writes is
 * "einhundert"/"eintausend", what a speaker says is "hundert"/"tausend", and
 * both are the same number — so the drill grades both while the reveal and the
 * reference table keep teaching the written one.
 *
 * Only the LEADING "ein" drops. "eintausendeinhundert" → "tausendeinhundert"
 * keeps its medial one, which no register drops.
 */
class NumbersGermanNumberTests {

    private fun accepted(n: Long) = Numbers.number(n, "de").accepted

    @Test
    fun onlyTheLeadingEinDrops() {
        assertEquals(listOf("einhundert", "hundert"), accepted(100))
        assertEquals(listOf("eintausendeinhundert", "tausendeinhundert"), accepted(1100))
    }
}

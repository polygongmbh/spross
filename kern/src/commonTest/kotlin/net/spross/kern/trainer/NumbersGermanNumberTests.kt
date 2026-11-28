package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
    fun hundredAndThousandGradeWithoutTheLeadingEin() {
        assertEquals(listOf("einhundert", "hundert"), accepted(100))
        assertEquals(listOf("einhunderteins", "hunderteins"), accepted(101))
        assertEquals(listOf("eintausend", "tausend"), accepted(1000))
        assertEquals(
            listOf("einhunderttausend", "hunderttausend"),
            accepted(100_000),
        )
    }

    @Test
    fun onlyTheLeadingEinDrops() {
        assertEquals(
            listOf("eintausendeinhundert", "tausendeinhundert"),
            accepted(1100),
        )
        // A number that never wrote one has nothing to drop.
        assertEquals(listOf("zweitausendeinhundert"), accepted(2100))
        assertTrue(accepted(1_000_000).all { it == "eine Million" })
    }
}

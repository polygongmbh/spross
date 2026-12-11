package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The booking every laddered drill run shares ([LadderStanding]). */
class LadderStandingTest {

    private val clean = DrillBooking(correct = true, clean = true)
    private val missed = DrillBooking(correct = false, clean = true)

    private fun standing(sprosse: Int = 1, wins: Int = 0) =
        LadderStanding(sprosse, sprosse, wins, emptySet(), DrillRunCore())

    @Test
    fun cleanWinsClimbTheSprosseAndBookItForTheStore() {
        val climbed = standing().answered(clean, winsRequired = 2, solves = null)
            .answered(clean, winsRequired = 2, solves = null)
        assertEquals(2, climbed.sprosse)
        assertEquals(2, climbed.bestSprosse)
        assertEquals(0, climbed.winsAtSprosse)
        assertEquals(setOf(1), climbed.clearedSprossen)
        assertEquals(2, climbed.core.done)
    }

    @Test
    fun aMissDropsTheSprosseKeepsTheBestAndEndsTheClearing() {
        val dropped = standing(sprosse = 3).answered(missed, winsRequired = 1, solves = null)
        assertEquals(2, dropped.sprosse)
        assertEquals(3, dropped.bestSprosse)
        val climbedBack = dropped.answered(clean, winsRequired = 1, solves = null)
        assertEquals(3, climbedBack.sprosse)
        assertTrue(climbedBack.clearedSprossen.isEmpty(), "a run that slipped clears nothing more")
    }

    @Test
    fun aSprosseClimbedPastLeavesItsWinsBehindAndIsBooked() {
        val banked = standing(sprosse = 2, wins = 1)
        assertEquals(1, banked.carriedTo(2).winsAtSprosse)
        val carried = banked.carriedTo(4)
        assertEquals(4, carried.sprosse)
        assertEquals(4, carried.bestSprosse)
        assertEquals(0, carried.winsAtSprosse)
        assertEquals(setOf(2), carried.clearedSprossen)
    }
}

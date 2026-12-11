package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The ladder and the direction axis. What matters here is that a Sprosse is earned
 * exactly at its requirement — one Sprosse short must still read as locked, because
 * the caption the learner sees is derived from this and nothing else.
 */
class DrillProgressionTests {

    private fun progress(vararg pairs: Pair<NumbersExercise, Int>) = mapOf(*pairs)

    /** Counting is open with nothing earned, so a new learner has a drill to start on. */
    @Test
    fun countingIsOpenFromTheStart() {
        assertTrue(DrillUnlocks.unlocked(NumbersExercise.Counting, emptyMap()))
    }

    /** Every locked row names one requirement and opens exactly on it, read off the table rather than restated. */
    @Test
    fun everyLockedRowOpensAtTheRequirementItsTableNames() {
        val locked: List<Any> = listOf(NumbersExercise.Clock, NumbersExercise.Phrases, NumbersExercise.Forms) +
            DrillModifier.entries
        for (row in locked) {
            val requirements = when (row) {
                is NumbersExercise -> DrillUnlocks.requirements(row)
                else -> DrillUnlocks.requirements(row as DrillModifier)
            }
            val (on, sprosse) = requirements.entries.single().toPair()
            fun unlocked(progress: Map<NumbersExercise, Int>) = when (row) {
                is NumbersExercise -> DrillUnlocks.unlocked(row, progress)
                else -> DrillUnlocks.unlocked(row as DrillModifier, progress)
            }
            assertFalse(unlocked(progress(on to sprosse - 1)), "$row at ${sprosse - 1}")
            assertTrue(unlocked(progress(on to sprosse)), "$row at $sprosse")
        }
    }

    // The ramp — one rule for every drill, whatever it asks.

    @Test
    fun twoCleanWinsClimbOneSprosseAndAMissStepsBack() {
        val first = DrillRamp.step(3, 0, correct = true, clean = true, winsRequired = 2)
        assertEquals(DrillRamp.SprosseStep(3, 1), first)
        val second = DrillRamp.step(3, 1, correct = true, clean = true, winsRequired = 2)
        assertEquals(DrillRamp.SprosseStep(4, 0), second)
        val missed = DrillRamp.step(4, 1, correct = false, clean = true, winsRequired = 2)
        assertEquals(DrillRamp.SprosseStep(3, 0), missed)
        // The floor holds however long the run goes wrong.
        assertEquals(
            DrillRamp.SprosseStep(1, 0),
            DrillRamp.step(1, 0, correct = false, clean = true, winsRequired = 2),
        )
    }

    @Test
    fun anAlmostAnswerMovesNeitherWay() {
        assertEquals(
            DrillRamp.SprosseStep(3, 1),
            DrillRamp.step(3, 1, correct = true, clean = false, winsRequired = 2),
        )
    }

    // The ladder — where the next question comes from, shared by all four drills.

    /**
     * The climb: the standing Sprosse first, the ones above it only where it is answered out,
     * and a Sprosse ABOVE the named ladder keeps its own number rather than the clamped one.
     */
    @Test
    fun theClimbFindsTheFirstSprosseWithAQuestionLeft() {
        val spent = setOf(1, 2)
        assertEquals(DrillLadder.Sprosse("q3", 3), DrillLadder.climb(1, 5) { if (it in spent) null else "q$it" })
        assertEquals(DrillLadder.Sprosse("q2", 2), DrillLadder.climb(2, 5) { "q$it" })
        // Past the top the sampler is asked for the top Sprosse and the answer keeps the tail's number.
        assertEquals(DrillLadder.Sprosse("q5", 9), DrillLadder.climb(9, 5) { "q$it" })
        // A ladder answered out draws nothing and leaves the run standing where it was.
        assertEquals(DrillLadder.Sprosse(null, 4), DrillLadder.climb(4, 5) { null })
    }

    // Direction

    @Test
    fun reversedNumbersTakeEitherSpelling() {
        val forward = Numbers.number(12345, "de")
        val back = Numbers.reversed(forward)
        assertEquals(forward.display, back.prompt)
        assertTrue("12345" in back.accepted)
        assertTrue("12\u202F345" in back.accepted)
    }

    @Test
    fun reversedClockTakesBothDigitalForms() {
        val back = Numbers.reversed(Numbers.clock(8, 5, "de"))
        assertTrue("08:05" in back.accepted)
        assertTrue("8.05" in back.accepted)
    }
}

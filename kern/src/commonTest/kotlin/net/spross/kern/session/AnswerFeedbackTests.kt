package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.design.Palette

/**
 * What an answer's verdict looks, sounds and feels like, read alike by both phones.
 * That a near miss arms no beat is the machines' own (`TurnTest`, `TypedDrillVerdictsTest`).
 */
class AnswerFeedbackTests {

    @Test
    fun aRightAnswerSoundsQuietestAndNeverTaps() {
        val quietest = ToneKind.entries.minBy { it.chime.levelDb }
        assertEquals(ToneKind.Correct, quietest)
        assertTrue(ToneKind.Correct.chime.levelDb < ToneKind.Wrong.chime.levelDb)
        assertEquals(listOf(ToneKind.Wrong), ToneKind.entries.filter { it.taps })
    }

    @Test
    fun aNearMissRunsAmberAndGreenIsTheCleanAnswersAlone() {
        for (reason in AlmostReason.entries) {
            val nearMiss = FieldVerdict.of(TurnFeedback.Almost("kisu", reason))
            assertEquals(Palette.amber, nearMiss.ink)
            assertTrue(nearMiss.check)
        }
        assertEquals(listOf(FieldVerdict.Clean), FieldVerdict.entries.filter { it.ink == Palette.success })
        assertEquals(listOf(AnswerOutcome.Right), AnswerOutcome.entries.filter { it.ink == Palette.success })
        assertEquals(Palette.amber, AnswerOutcome.Almost.ink)
    }

    /** A miss shows the answer on the card, so the field neither marks the miss accepted nor fills in the answer. */
    @Test
    fun aMissNeverPrimesTheAnswerIntoTheField() {
        val asking = TurnFixture.produce(TurnFixture.knife)
        val miss = TurnFixture.step(asking, TurnIntent.Submit("mbwa"))

        assertFalse(FieldVerdict.of(miss.state.controls.fieldFeedback).check)
        assertTrue(miss.effects.filterIsInstance<TurnEffect.PrimeField>().none { "kisu" in it.text })
    }
}

package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The write-it-out step: it holds the rating rather than grading it, it can always be left,
 * and no miss ever pays for two write-outs.
 */
class TurnCopyStepTest {

    @Test
    fun aMissedWordIsWrittenOutBeforeTheTurnEnds() {
        val opened = TurnFixture.step(unknownLanguage(), TurnIntent.GiveUp)
        assertEquals(CopyStep(AnswerGrade.MISSED, missed = false, written = false), opened.state.copyStep)
        // Nothing is booked yet — the answer decided, the writing has not happened.
        assertTrue(opened.effects.isEmpty())

        val written = TurnFixture.state(opened.state, TurnIntent.InputChanged("lugha"))

        // The rating the answer earned, applied unchanged: encoding, never a grade.
        assertEquals(
            listOf(TurnEffect.Answer(AnswerGrade.MISSED)),
            TurnFixture.step(written, TurnIntent.AdvanceElapsed).effects,
        )
    }

    @Test
    fun enterForgivesASlip() {
        val short = TurnFixture.state(openWriteOut(), TurnIntent.InputChanged("lugh"))
        assertTrue(TurnEffect.Answer(AnswerGrade.MISSED) in TurnFixture.step(short, TurnIntent.CopySubmit("lugh")).effects)
    }

    @Test
    fun theWriteOutCanAlwaysBeLeft() {
        // A step you cannot leave is a trap, and the rating is already decided.
        assertEquals(
            listOf(TurnEffect.Answer(AnswerGrade.MISSED)),
            TurnFixture.step(openWriteOut(), TurnIntent.SkipCopy).effects,
        )
    }

    /** The write-out nudges the learner's own language as the retype does, and books nothing for it. */
    @Test
    fun writingOutTheOwnLanguagesWordIsNudged() {
        val nudged = TurnFixture.step(openWriteOut(), TurnIntent.InputChanged("Sprach"))
        assertTrue(nudged.state.retypedMeaning)
        assertTrue(nudged.effects.isEmpty())
    }

    @Test
    fun givingUpOnARetryIsOneWriteOutNotTwo() {
        // Production, not yet settled, an honest Again — everything the write-out asks for,
        // except that the retry field already WAS the write-out.
        val missed = TurnFixture.state(TurnFixture.produce(TurnFixture.language), TurnIntent.Submit("neno"))
        val gone = TurnFixture.step(missed, TurnIntent.GiveUp)
        assertNull(gone.state.copyStep)
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.MISSED)), gone.effects)
    }

    /** A word met for the first time, and not known. */
    private fun unknownLanguage(): TurnState =
        TurnFixture.opened(TurnFixture.recognize(TurnFixture.language, firstExposure = true))

    private fun openWriteOut(): TurnState = TurnFixture.state(unknownLanguage(), TurnIntent.GiveUp)
}

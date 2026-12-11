package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.Rating

/**
 * The write-it-out step: it holds the rating rather than grading it, it can always be left,
 * and no miss ever pays for two write-outs.
 */
class TurnCopyStepTest {

    @Test
    fun aMissedWordIsWrittenOutBeforeTheTurnEnds() {
        val opened = TurnFixture.step(revealedLanguage(), TurnIntent.SelfGrade(SelfGrading.Verdict.Unknown))
        assertEquals(CopyStep(Rating.Again, missed = false, written = false), opened.state.copyStep)
        // Nothing is booked yet — the buttons decided, the writing has not happened.
        assertTrue(opened.effects.isEmpty())

        val written = TurnFixture.state(opened.state, TurnIntent.InputChanged("lugha"))

        // The rating the buttons chose, applied unchanged: encoding, never a grade.
        assertEquals(
            listOf(TurnEffect.Answer(Rating.Again)),
            TurnFixture.step(written, TurnIntent.AdvanceElapsed).effects,
        )
    }

    @Test
    fun enterForgivesASlip() {
        val short = TurnFixture.state(openWriteOut(), TurnIntent.InputChanged("lugh"))
        assertTrue(TurnEffect.Answer(Rating.Again) in TurnFixture.step(short, TurnIntent.CopySubmit("lugh")).effects)
    }

    @Test
    fun theWriteOutCanAlwaysBeLeft() {
        // A step you cannot leave is a trap, and the rating is already decided.
        assertEquals(
            listOf(TurnEffect.Answer(Rating.Again)),
            TurnFixture.step(openWriteOut(), TurnIntent.SkipCopy).effects,
        )
    }

    @Test
    fun givingUpOnARetryIsOneWriteOutNotTwo() {
        // Production, not yet settled, an honest Again — everything the write-out asks for,
        // except that the retry field already WAS the write-out.
        val missed = TurnFixture.state(TurnFixture.produce(TurnFixture.language), TurnIntent.Submit("neno"))
        val gone = TurnFixture.step(missed, TurnIntent.GiveUp)
        assertNull(gone.state.copyStep)
        assertEquals(listOf(TurnEffect.Answer(Rating.Again)), gone.effects)
    }

    /** A produce card revealed without typing: the self-grade path, 3 s of recall spent. */
    private fun revealedLanguage(): TurnState = TurnFixture.state(
        TurnFixture.produce(TurnFixture.language), TurnIntent.Reveal, TurnFixture.T0 + 3_000,
    )

    private fun openWriteOut(): TurnState =
        TurnFixture.state(revealedLanguage(), TurnIntent.SelfGrade(SelfGrading.Verdict.Unknown))
}

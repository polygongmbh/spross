package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.Rating
import net.spross.kern.model.TurnAnswer

/**
 * The turn: what each answer is worth, and the way on from every state it can stand in.
 * The write-out step it can divert into has its own suite (`TurnCopyStepTest`).
 */
class TurnTest {

    @Test
    fun aRecalledTurnOnlyRevealsAndSelfGrades() {
        val recalled = TurnFixture.produce(TurnFixture.knife, arrived = true, answer = TurnAnswer.Recalled)
        val revealed = TurnFixture.state(recalled, TurnIntent.Submit("kisu"), nowMillis = TurnFixture.T0 + 2_000)
        assertTrue(revealed.revealed)
        assertEquals(
            listOf(TurnEffect.Answer(Rating.Again)),
            TurnFixture.step(revealed, TurnIntent.SelfGrade(SelfGrading.Verdict.Unknown)).effects,
        )
    }

    @Test
    fun finishingTheWordIsTheAnswer() {
        val typed = TurnFixture.step(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"))
        assertEquals(TurnFeedback.Correct, typed.state.feedback)
        assertEquals(
            listOf(TurnEffect.Answer(Rating.Good)),
            TurnFixture.step(typed.state, TurnIntent.AdvanceElapsed).effects,
        )
    }

    /** Where a screen reader runs no timer, the button that replaces the beat books the same rating. */
    @Test
    fun theExplicitButtonBooksWhatTheBeatWouldHave() {
        val green = TurnFixture.state(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"))
        assertEquals(listOf(TurnEffect.Answer(Rating.Good)), TurnFixture.step(green, TurnIntent.ConfirmPending).effects)
    }

    @Test
    fun backingOutOfAFinishedWordCancelsItsBooking() {
        val green = TurnFixture.state(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"))
        val backed = TurnFixture.state(green, TurnIntent.InputChanged("kis"))
        assertTrue(TurnFixture.step(backed, TurnIntent.AdvanceElapsed).effects.isEmpty())
    }

    @Test
    fun aTypoHoldsOnItsCorrectionAndBooksHard() {
        val held = TurnFixture.state(TurnFixture.produce(TurnFixture.knife), TurnIntent.Submit("kisuu"))
        assertEquals(TurnFeedback.Almost("kisu", AlmostReason.Typo), held.feedback)
        assertEquals(listOf(TurnEffect.Answer(Rating.Hard)), TurnFixture.step(held, TurnIntent.ConfirmPending).effects)
    }

    @Test
    fun finishingTheRetypeIsRecalledWithHelp() {
        val missed = TurnFixture.state(TurnFixture.produce(TurnFixture.language), TurnIntent.Submit("neno"))
        assertEquals(TurnFeedback.Revealed, missed.feedback)
        val retyped = TurnFixture.state(missed, TurnIntent.InputChanged("lugha"))
        assertEquals(listOf(TurnEffect.Answer(Rating.Hard)), TurnFixture.step(retyped, TurnIntent.AdvanceElapsed).effects)
    }

    @Test
    fun aWordThatCameInstantlyEarnsEasy() {
        val revealed = TurnFixture.state(
            TurnFixture.recognize(TurnFixture.knife), TurnIntent.Reveal,
            TurnFixture.T0 + SelfGrading.instantBudgetMs(promptChars = 0) / 2,
        )
        assertEquals(
            listOf(TurnEffect.Answer(Rating.Easy)),
            TurnFixture.step(revealed, TurnIntent.SelfGrade(SelfGrading.Verdict.Knew)).effects,
        )
    }

    /** "gari" played: the card asks what it means, and the source side's synonym means it too. */
    @Test
    fun aCardAskedByEarIsAnsweredWithTheMeaning() {
        assertEquals(TurnFeedback.Correct, TurnFixture.state(byEar(), TurnIntent.Submit("Auto")).feedback)
        assertEquals(TurnFeedback.Correct, TurnFixture.state(byEar(), TurnIntent.Submit("Wagen")).feedback)
    }

    @Test
    fun aMissByEarGivesUpAsAgain() {
        val missed = TurnFixture.state(byEar(), TurnIntent.Submit("Messer"))
        assertEquals(listOf(TurnEffect.Answer(Rating.Again)), TurnFixture.step(missed, TurnIntent.GiveUp).effects)
    }

    @Test
    fun aRunThatCannotListenAsksByEarInWritingFromTheStart() {
        val written = TurnFixture.hear(TurnFixture.car, cannotListen = true)
        assertTrue(written.promptInText)
        assertEquals(TurnFeedback.Correct, TurnFixture.state(written, TurnIntent.Submit("Auto")).feedback)
    }

    /** sw kuacha is verlassen AND aufhören: what the word means is what the turn asked. */
    @Test
    fun aMergedWordsOtherMeaningIsFullCredit() {
        val held = TurnFixture.state(byEar(TurnFixture.leave), TurnIntent.Submit("aufhören"))
        assertEquals(TurnFeedback.Almost("verlassen", AlmostReason.Merged), held.feedback)
        assertEquals(listOf(TurnEffect.Answer(Rating.Good)), TurnFixture.step(held, TurnIntent.ConfirmPending).effects)
    }

    /** de gehen is to go AND to walk: either Swahili word answers the prompt. */
    @Test
    fun aPromptTwoConceptsShareTakesEitherAnswer() {
        val held = TurnFixture.state(TurnFixture.produce(TurnFixture.walk), TurnIntent.Submit("kwenda"))
        assertEquals(listOf(TurnEffect.Answer(Rating.Good)), TurnFixture.step(held, TurnIntent.ConfirmPending).effects)
    }

    /** ONE primary action: with nothing typed the press IS the reveal, so the button and the Enter key agree. */
    @Test
    fun aBlankSubmitIsTheAskToSeeTheAnswer() {
        val start = TurnFixture.produce(TurnFixture.language)
        val blank = TurnFixture.step(start, TurnIntent.Submit("   "), TurnFixture.T0 + 3_000)
        val asked = TurnFixture.step(start, TurnIntent.Reveal, TurnFixture.T0 + 3_000)
        assertEquals(asked.state, blank.state)
        assertEquals(asked.effects, blank.effects)
    }

    @Test
    fun aSubmitOffAnOpenTurnBooksNothing() {
        val green = TurnFixture.state(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"))
        assertTrue(TurnFixture.step(green, TurnIntent.Submit("kisu")).effects.isEmpty())
    }

    /** A recalled turn is self-graded, recognition always: its one action is the reveal, whatever reaches the field. */
    @Test
    fun aRecalledTurnAnswersSubmitWithTheReveal() {
        val start = TurnFixture.recognize(TurnFixture.knife)
        assertEquals(start, TurnFixture.state(start, TurnIntent.InputChanged("kisu")))
        assertEquals(TurnFixture.state(start, TurnIntent.Reveal), TurnFixture.state(start, TurnIntent.Submit("kisu")))
    }

    /** The sound-prompted produce turn: "gari" played, nothing on screen. */
    private fun byEar(card: Card = TurnFixture.car): TurnState = TurnFixture.hear(card)
}

package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Rating
import net.spross.kern.model.TurnAnswer

/**
 * The turn: what each answer is worth, and the way on from every state it can stand in.
 * The write-out step it can divert into has its own suite (`TurnCopyStepTest`).
 */
class TurnTest {

    /** A quick right pick books what AnswerPace's clock says, after the beat that shows the reveal. */
    @Test
    fun aRightPickBooksItsClocksRating() {
        val picked = TurnFixture.pick(TurnFixture.recognize(TurnFixture.knife), "Messer", afterMs = 300)
        assertEquals(TurnFeedback.Correct, picked.state.feedback)
        assertTrue(picked.state.question.opens, "the reveal follows the pick")
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.right(Rating.Easy))), TurnFixture.step(picked.state, TurnIntent.AdvanceElapsed).effects)
    }

    /** Slowness costs the schedule, not the verdict: the round shows a slow right pick as right. */
    @Test
    fun aSlowRightPickIsStillRight() {
        val picked = TurnFixture.pick(TurnFixture.recognize(TurnFixture.knife), "Messer", afterMs = 600_000).state
        val booked = TurnFixture.step(picked, TurnIntent.AdvanceElapsed).effects
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade(Rating.Hard, AnswerOutcome.Right))), booked)
    }

    @Test
    fun aWrongPickBooksAgainOnNext() {
        val asking = TurnFixture.recognize(TurnFixture.knife)
        val wrong = asking.choices!!.options.first { it != "Messer" }
        val picked = TurnFixture.pick(asking, wrong, afterMs = 300).state
        assertEquals(TurnFeedback.Revealed, picked.feedback)
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.MISSED)), TurnFixture.step(picked, TurnIntent.GiveUp).effects)
    }

    /** The options wait out the recall pause, so the answer is recalled before it can be spotted. */
    @Test
    fun noPickLandsBeforeTheOptionsAreUp() {
        val asking = TurnFixture.recognize(TurnFixture.knife)
        assertEquals(asking, TurnFixture.state(asking, TurnIntent.Choose("Messer")))
    }

    /** de gehen is to go AND to walk: asked for the word by choice, the other is never offered as wrong. */
    @Test
    fun anOptionThatAlsoAnswersIsNeverOffered() {
        val asking = TurnFixture.produce(TurnFixture.walk, arrived = true, answer = TurnAnswer.Chosen)
        assertTrue("kutembea" in asking.choices!!.options)
        assertTrue("kwenda" !in asking.choices!!.options)
    }

    @Test
    fun finishingTheWordIsTheAnswer() {
        val typed = TurnFixture.step(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"))
        assertEquals(TurnFeedback.Correct, typed.state.feedback)
        assertEquals(
            listOf(TurnEffect.Answer(AnswerGrade.right(Rating.Good))),
            TurnFixture.step(typed.state, TurnIntent.AdvanceElapsed).effects,
        )
    }

    @Test
    fun aWordWrittenOutFluentlyIsEasy() {
        val typed = TurnFixture.state(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"), TurnFixture.T0 + 1_000)
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.right(Rating.Easy))), TurnFixture.step(typed, TurnIntent.AdvanceElapsed).effects)
    }

    // A long recording is no slower answer: the clock starts once the prompt has been heard out.
    @Test
    fun aPromptByEarIsTimedFromItsEnd() {
        val heard = TurnFixture.state(byEar(), TurnIntent.PromptHeard, TurnFixture.T0 + 30_000)
        val typed = TurnFixture.state(heard, TurnIntent.Submit("Auto"), TurnFixture.T0 + 31_000)
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.right(Rating.Easy))), TurnFixture.step(typed, TurnIntent.ConfirmPending).effects.take(1))
    }

    /** Where a screen reader runs no timer, the button that replaces the beat books the same rating. */
    @Test
    fun theExplicitButtonBooksWhatTheBeatWouldHave() {
        val green = TurnFixture.state(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"))
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.right(Rating.Good))), TurnFixture.step(green, TurnIntent.ConfirmPending).effects)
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
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.FLAWED)), TurnFixture.step(held, TurnIntent.ConfirmPending).effects)
    }

    @Test
    fun finishingTheRetypeIsRecalledWithHelp() {
        val missed = TurnFixture.state(TurnFixture.produce(TurnFixture.language), TurnIntent.Submit("neno"))
        assertEquals(TurnFeedback.Revealed, missed.feedback)
        val retyped = TurnFixture.state(missed, TurnIntent.InputChanged("lugha"))
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.FLAWED)), TurnFixture.step(retyped, TurnIntent.AdvanceElapsed).effects)
    }

    /** RULE: the meaning retyped where the word is owed earns a nudge from its first letters on, and no grade, until the text changes. */
    @Test
    fun retypingTheOwnLanguagesWordIsNudged() {
        val missed = TurnFixture.opened(TurnFixture.produce(TurnFixture.car))
        for (meaning in listOf("Auto", "Wagen", "Wage")) {
            val nudged = TurnFixture.step(missed, TurnIntent.InputChanged(meaning))
            assertTrue(nudged.state.retypedMeaning)
            assertEquals(emptyList(), nudged.effects)
            assertFalse(TurnFixture.state(nudged.state, TurnIntent.InputChanged("ga")).retypedMeaning)
        }
    }

    /** A target word that begins with the meaning passes through it unremarked. */
    @Test
    fun aWordOnItsWayThroughTheMeaningIsNotNudged() {
        val missed = TurnFixture.opened(TurnFixture.produce(TurnFixture.card("radio", "Radio", "radioni", CardKind.Noun)))
        assertFalse(TurnFixture.state(missed, TurnIntent.InputChanged("radio")).retypedMeaning)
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
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.MISSED)), TurnFixture.step(missed, TurnIntent.GiveUp).effects)
    }

    @Test
    fun aRunThatCannotListenAsksByEarInWritingFromTheStart() {
        val written = TurnFixture.hear(TurnFixture.car, cannotListen = true)
        assertTrue(written.promptInText)
        assertEquals(TurnFeedback.Correct, TurnFixture.state(written, TurnIntent.Submit("Auto")).feedback)
    }

    /** sw kuacha is verlassen AND aufhören: heard, either meaning is right, and the answer credits both cards. */
    @Test
    fun aSharedPromptTakesEitherAnswerAndCreditsBoth() {
        val right = TurnFixture.state(byEar(TurnFixture.leave), TurnIntent.Submit("aufhören"))
        assertEquals(TurnFeedback.Correct, right.feedback)
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.right(Rating.Good), listOf("quit"))), TurnFixture.step(right, TurnIntent.AdvanceElapsed).effects)
    }

    /** de gehen is to go AND to walk: either Swahili word answers the prompt. */
    @Test
    fun aSharedSourcePromptTakesEitherAnswer() {
        val right = TurnFixture.state(TurnFixture.produce(TurnFixture.walk), TurnIntent.Submit("kwenda"))
        assertEquals(TurnFeedback.Correct, right.feedback)
    }

    /** verlassen prompts kuacha alone: the answer quit shares is no shared prompt, so the review is this card's alone. */
    @Test
    fun aSharedAnswerAloneCreditsOnlyThisCard() {
        val right = TurnFixture.state(TurnFixture.produce(TurnFixture.leave), TurnIntent.Submit("kuacha"))
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.right(Rating.Good))), TurnFixture.step(right, TurnIntent.AdvanceElapsed).effects)
    }

    /** ONE primary action: with nothing typed the press shows the answer, and not knowing books what a miss does. */
    @Test
    fun nothingTypedIsAMiss() {
        val blank = TurnFixture.state(TurnFixture.produce(TurnFixture.language), TurnIntent.Submit("   "))
        assertEquals(TurnFeedback.Revealed, blank.feedback)
        assertEquals(listOf(TurnEffect.Answer(AnswerGrade.MISSED)), TurnFixture.step(blank, TurnIntent.GiveUp).effects)
    }

    @Test
    fun aSubmitOffAnOpenTurnBooksNothing() {
        val green = TurnFixture.state(TurnFixture.produce(TurnFixture.knife), TurnIntent.InputChanged("kisu"))
        assertTrue(TurnFixture.step(green, TurnIntent.Submit("kisu")).effects.isEmpty())
    }

    /** Recognition is never typed: whatever reaches a field, a choice turn takes nothing from it. */
    @Test
    fun aChoiceTurnTakesNoTyping() {
        val start = TurnFixture.recognize(TurnFixture.knife)
        assertEquals(start, TurnFixture.state(start, TurnIntent.InputChanged("Messer")))
        assertEquals(start, TurnFixture.state(start, TurnIntent.Submit("Messer")))
    }

    /** The sound-prompted produce turn: "gari" played, nothing on screen. */
    private fun byEar(card: Card = TurnFixture.car): TurnState = TurnFixture.hear(card)
}

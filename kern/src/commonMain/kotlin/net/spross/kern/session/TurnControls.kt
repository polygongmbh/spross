package net.spross.kern.session

import net.spross.kern.session.AnswerControls.Confirm
import net.spross.kern.session.AnswerControls.GiveUp
import net.spross.kern.session.AnswerControls.Primary
import net.spross.kern.session.AnswerControls.Slot

/**
 * What stands under the review card:
 * - the write-out owns the turn while it is open;
 * - a choice turn is never typed: its tiles, held back for the recall pause, are the only way on —
 *   a guess is as good an answer as any; once answered they stay, marked, with Next after a miss;
 * - a miss keeps the field open for the retype, with a quiet skip beside it —
 *   except a missed meaning, which retypes nothing and goes on with one Next;
 * - a near miss holds on its correction until tapped, a clean answer and a finished retype
 *   only where no beat may run;
 * - while a hear card is still asking, the learner who cannot listen may have it in writing.
 */
val TurnState.controls: AnswerControls
    get() {
        val step = copyStep
        val target = card.target.lang
        return when {
            step != null -> AnswerControls(
                slot = Slot.WriteOut(target, step.missed),
                fieldFeedback = if (step.written) TurnFeedback.Correct else TurnFeedback.Neutral,
                primary = null, confirm = null, giveUp = GiveUp.Skip,
                wrongLanguage = retypedMeaning,
            )
            choices != null -> AnswerControls(
                slot = Slot.Choices(choices.options, choices.answer, held = optionsHeld),
                fieldFeedback = feedback,
                primary = null,
                confirm = Confirm.WhenNoBeat.takeIf { feedback == TurnFeedback.Correct },
                giveUp = GiveUp.Next.takeIf { feedback == TurnFeedback.Revealed },
                cantListen = shape.byEar && !promptInText && !revealed,
            )
            feedback == TurnFeedback.Revealed && !retypes -> AnswerControls(
                slot = null, fieldFeedback = feedback, primary = null, confirm = null, giveUp = GiveUp.Next,
            )
            else -> AnswerControls(
                slot = Slot.Typed(answerLang),
                fieldFeedback = if (retryApproved) TurnFeedback.Correct else feedback,
                primary = Primary.Submit.takeIf { feedback == TurnFeedback.Neutral },
                confirm = when (feedback) {
                    TurnFeedback.Neutral -> null
                    TurnFeedback.Correct -> Confirm.WhenNoBeat
                    is TurnFeedback.Almost -> Confirm.Always
                    TurnFeedback.Revealed -> Confirm.WhenNoBeat.takeIf { retryApproved }
                },
                giveUp = GiveUp.Skip.takeIf { feedback == TurnFeedback.Revealed },
                cantListen = shape.byEar && !promptInText && feedback == TurnFeedback.Neutral,
                wrongLanguage = retypedMeaning,
            )
        }
    }

package net.spross.kern.box

import net.spross.kern.model.Card
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.PresentationRole
import net.spross.kern.model.PromptForm
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.CatalogAnswerGrader
import net.spross.kern.session.ChoicePool
import net.spross.kern.session.TurnFeedback
import net.spross.kern.session.TurnMachine
import net.spross.kern.session.TurnState

/** Where a check asked on the session's card stands: the walk, and the turn its word is asked in; no turn once it is done. */
data class PlacementCheckStep(
    val check: PlacementCheckState,
    val turn: TurnState?,
    /** Expected words left before the check closes, for the session progress bar. */
    val remainingWords: Int = 0,
) {
    val finished: Boolean get() = turn == null

    /** The check's answered words as the session progress bar draws them. */
    val outcomes: List<AnswerOutcome>
        get() = check.answers.map { if (it.known) AnswerOutcome.Right else AnswerOutcome.Wrong }
}

/**
 * The check ([PlacementCheck]) asked through a review's typed produce turn ([TurnMachine]),
 * so each word stands on the session's own card, graded, inked and revealed as a review shows it,
 * with the verdict and the asked word on the card before the next word.
 * A miss reveals the answer and goes on with Next, asking no retype ([TurnState.retypeAsked]).
 * When a word's turn ends, the walk takes the learner's first answer, which the placement books ([PlacementCheckState.answers]);
 * the rating the turn ends on is read for nothing.
 */
class PlacementCheckRun(cards: List<Card>, target: LanguageInfo, source: LanguageInfo) {

    private val check = PlacementCheck(cards, target, source)
    private val byId = cards.associateBy { it.id }
    private val targetNormalizer = AnswerNormalizer(target)

    /** What reduces every word's turn. */
    val machine: TurnMachine = TurnMachine(CatalogAnswerGrader(targetNormalizer, cards), targetNormalizer, AnswerNormalizer(source))

    /** A check around [floor] ([PlacementCheck.open]), its first word's turn begun at [nowEpochMillis]. */
    fun open(floor: String?, seed: Long, nowEpochMillis: Long): PlacementCheckStep = stepOf(check.open(floor, seed), nowEpochMillis)

    /**
     * The word's [turn] ended ([net.spross.kern.session.TurnEffect.Answer]): the walk takes what the learner first answered —
     * the refused word after a miss, nothing after a reveal, else [fieldText], the field as it stands;
     * then the next word's turn begins.
     */
    fun answered(step: PlacementCheckStep, turn: TurnState, fieldText: String, nowEpochMillis: Long): PlacementCheckStep {
        if (step.finished) return step
        val text = if (turn.feedback == TurnFeedback.Revealed) turn.rejectedAnswer.orEmpty() else fieldText
        return stepOf(check.answer(step.check, text, nowEpochMillis), nowEpochMillis)
    }

    /** Where the check stands, in words ([PlacementCheck.wordsThrough]). */
    fun wordsThrough(step: PlacementCheckStep): Int = check.wordsThrough(step.check)

    private fun stepOf(state: PlacementCheckState, nowEpochMillis: Long): PlacementCheckStep {
        val card = state.probe?.let { byId[it.cardId] } ?: return PlacementCheckStep(state, null, remainingWords = 0)
        val turn = machine.begin(
            card = card,
            role = PresentationRole.Produce, // role-ok: the check asks every word as the typed produce turn
            promptForm = PromptForm(card.source.text, null),
            firstExposure = false,
            arrived = false,
            nowEpochMillis = nowEpochMillis,
            pool = TYPED_ONLY,
        ).copy(retypeAsked = false)
        return PlacementCheckStep(state, turn, remainingWords = check.remainingWords(state))
    }

    private companion object {
        /** A produce turn is typed, so it draws no options. */
        val TYPED_ONLY = ChoicePool(emptyList(), emptyMap(), emptySet(), emptyMap())
    }
}

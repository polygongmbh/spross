package net.spross.kern.session

import kotlin.random.Random
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.model.Card
import net.spross.kern.model.Language
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.PresentationRole
import net.spross.kern.model.PromptForm
import net.spross.kern.model.PromptSide
import net.spross.kern.model.Rating
import net.spross.kern.model.TurnAnswer
import net.spross.kern.model.presentationRole
import net.spross.kern.model.shape
import net.spross.kern.model.turnAnswer
import net.spross.kern.model.turnPrompt

/**
 * The produce/recognize turn as pure state plus one reducer, the one machine both apps drive.
 *
 * Same shape as [SessionRun]: immutable state, sealed intents, a reduction of state + effects,
 * and `nowEpochMillis` from the caller. Grading needs catalog context, so [grader] and
 * [normalizer] are constructed in; the reduction itself stays pure.
 *
 * TWO answer languages reach it, because a card asked by ear asks what the word MEANS:
 * [grader]/[normalizer] grade the target word with the whole join in view, and
 * [meaningNormalizer] — the SOURCE language's own, articles and all — grades the meaning.
 * The join serves both, answering a different question on each side: which concept a typed
 * TARGET word belongs to, and which meanings a prompted target form is printed with. It
 * still never NAMES the other concept on the meaning side — that would teach a word in the
 * language being learned, where the source side is the one the learner already has.
 *
 * What stays with the platform: the text field and its keyboard, focus order, animation,
 * sound PLAYBACK and haptics, and reading the accessibility flags. The RULES those serve —
 * which rating each branch earns, how long an accepted answer stands, that an explicit
 * button replaces a beat where no timer may run — are here.
 */
class TurnMachine(
    private val grader: CatalogAnswerGrader,
    private val normalizer: AnswerNormalizer,
    private val meaningNormalizer: AnswerNormalizer,
) {

    private val grading = TurnGrading(grader, normalizer, meaningNormalizer)

    private val writeOut = TurnWriteOut(normalizer, grading)

    /**
     * A card goes on screen from [box]: kern derives role, prompt form, maturity,
     * answer mode, and choice pool in one place so platforms never thread schedule flags.
     */
    fun begin(
        box: BoxState,
        card: Card,
        audible: Boolean,
        languages: Map<Language, LanguageInfo>,
        nowEpochMillis: Long,
        cannotListen: Boolean = false,
    ): TurnState {
        val count = box.scheduling[card.id]?.reviewCount ?: 0
        val arrived = BoxEngine.hasArrived(box, card.id)
        val settled = BoxEngine.hasSettled(box, card.id)
        val role = presentationRole(count, arrived, audible)
        return begin(
            card = card,
            role = role,
            promptForm = turnPrompt(card, role, count, arrived),
            firstExposure = count == 0,
            arrived = arrived,
            nowEpochMillis = nowEpochMillis,
            pool = ChoicePool.of(box, languages),
            answer = turnAnswer(card.id, count, settled),
            cannotListen = cannotListen,
            wordSettled = settled,
        )
    }

    /**
     * A card goes on screen: nothing answered, and the recall attempt starts now.
     * A turn that cannot be typed is picked off options, drawn from [pool].
     * [cannotListen] is the run's word that the learner cannot listen: a card asked by ear starts in writing.
     */
    fun begin(
        card: Card,
        role: PresentationRole,
        promptForm: PromptForm,
        firstExposure: Boolean,
        arrived: Boolean,
        nowEpochMillis: Long,
        pool: ChoicePool,
        answer: TurnAnswer = TurnAnswer.Typed,
        cannotListen: Boolean = false,
        wordSettled: Boolean = false,
    ): TurnState {
        val resolved = if (role.shape.typable) answer else TurnAnswer.Chosen
        val sharers = grading.sharers(card, role.shape, promptForm.text)
        val choices = if (resolved == TurnAnswer.Chosen) {
            pool.question(
                card,
                meaningSide = role.shape.asks == PromptSide.Target,
                alsoRight = sharers.toSet(),
                random = Random(nowEpochMillis),
                promptTag = promptForm.tag,
            )
        } else {
            null
        }
        return opened(card, role, resolved, promptForm, firstExposure, arrived, nowEpochMillis, cannotListen, choices, wordSettled)
            .copy(sharers = sharers)
    }

    private fun opened(
        card: Card,
        role: PresentationRole,
        answer: TurnAnswer,
        promptForm: PromptForm,
        firstExposure: Boolean,
        arrived: Boolean,
        nowEpochMillis: Long,
        cannotListen: Boolean,
        choices: TurnChoices?,
        wordSettled: Boolean,
    ): TurnState = TurnState(
        card = card,
        role = role,
        answer = answer,
        promptForm = promptForm.text,
        promptTag = promptForm.tag,
        firstExposure = firstExposure,
        arrived = arrived,
        wordSettled = wordSettled,
        feedback = TurnFeedback.Neutral,
        revealed = false,
        pendingRating = null,
        otherWord = null,
        alsoMeans = grading.alsoMeans(card, role.shape, promptForm.text),
        retryApproved = false,
        copyStep = null,
        promptInText = cannotListen && role.shape.byEar,
        promptShownAtMillis = nowEpochMillis,
        choices = choices,
    )

    fun reduce(state: TurnState, intent: TurnIntent, nowEpochMillis: Long): TurnReduction {
        val copying = state.copyStep
        if (copying != null) return writeOut.reduce(state, copying, intent)
        return when (intent) {
            is TurnIntent.InputChanged -> typed(state, intent.text, nowEpochMillis)
            is TurnIntent.Submit -> submit(state, intent.text, nowEpochMillis)
            TurnIntent.ShowOptions -> showOptions(state, nowEpochMillis)
            is TurnIntent.Choose -> choose(state, intent.option, nowEpochMillis)
            TurnIntent.ConfirmPending -> confirmPending(state)
            TurnIntent.AdvanceElapsed -> advanceElapsed(state)
            TurnIntent.GiveUp -> giveUp(state)
            TurnIntent.ShowPromptText -> showPromptText(state)
            TurnIntent.PromptHeard -> promptHeard(state, nowEpochMillis)
            is TurnIntent.CopySubmit, TurnIntent.SkipCopy -> unchanged(state)
        }
    }

    // MARK: - Typing

    private fun typed(state: TurnState, text: String, nowEpochMillis: Long): TurnReduction = when {
        // A choice turn has no field; the write-out is the one it can carry, and that is reduced before this.
        state.answer == TurnAnswer.Chosen -> unchanged(state)
        state.retypes -> approveRetry(state, text)
        // A miss by ear has no field: the reveal is the whole of it.
        state.feedback == TurnFeedback.Revealed -> unchanged(state)
        // An almost hold waits for its tap: the correction is the point of the pause.
        state.feedback is TurnFeedback.Almost -> unchanged(state)
        else -> approveTyped(state, text, nowEpochMillis)
    }

    /**
     * Writing the word out exactly IS the answer, with no Check tap — so a word you know
     * never asks for a confirming one.
     *
     * EXACT only, where an explicit submit still forgives a typo: the typo budget would fire
     * a letter early and grade the word before it was finished, and a real slip has to pause
     * on its correction anyway.
     */
    private fun approveTyped(state: TurnState, text: String, nowEpochMillis: Long): TurnReduction {
        if (!grading.isExact(state, text)) {
            // why: backing out of a finished word takes the green with it, so typing past
            // the answer never books it.
            if (state.feedback != TurnFeedback.Correct) return unchanged(state)
            return TurnReduction(
                state.copy(feedback = TurnFeedback.Neutral, pendingRating = null),
                listOf(TurnEffect.Cued(Cue.CancelAdvance)),
            )
        }
        val already = state.feedback == TurnFeedback.Correct
        val cue: List<TurnEffect> = if (already) emptyList() else listOf(TurnEffect.Cued(Cue.Tone(ToneKind.Correct)))
        return TurnReduction(
            state.copy(feedback = TurnFeedback.Correct, pendingRating = if (already) state.pendingRating else typedRating(state, nowEpochMillis)),
            cue + TurnEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Live)),
        )
    }

    /**
     * Finishing the retype after a miss IS the grade: reaching the exact answer with the
     * reveal in view is recalled-with-help, so it earns [AnswerGrade.FLAWED] rather than the blind
     * Again a bare give-up would. The card keeps its reveal while the field turns right —
     * the two deliberately say different things at that moment.
     */
    private fun approveRetry(state: TurnState, text: String): TurnReduction {
        if (!grading.isExact(state, text)) {
            // why: backing out takes the parked rating with it, or it would fire on a word
            // that no longer stands written.
            val open = state.copy(retryApproved = false, retypedMeaning = grading.headsForMeaning(state, text))
            return TurnReduction(open, if (state.retryApproved) listOf(TurnEffect.Cued(Cue.CancelAdvance)) else emptyList())
        }
        if (state.retryApproved) return unchanged(state)
        return TurnReduction(
            state.copy(retryApproved = true, retypedMeaning = false),
            listOf(TurnEffect.Cued(Cue.Tone(ToneKind.Correct)), TurnEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Live))),
        )
    }

    // MARK: - Submitting

    /**
     * An explicit Check/Enter, graded once. A submit with nothing typed IS the ask to see the
     * answer — the surface has ONE primary action, and its two triggers may not disagree on
     * what a press means — and nothing produced is a miss like any other ([unanswered]).
     * Inert unless the turn is still open: a doubled Enter during the beat that follows an
     * answer books nothing extra.
     */
    private fun submit(state: TurnState, text: String, nowEpochMillis: Long): TurnReduction {
        val trimmed = text.trim()
        if (state.answer == TurnAnswer.Chosen || state.feedback != TurnFeedback.Neutral) return unchanged(state)
        if (trimmed.isEmpty()) return unanswered(state)
        val graded = grading.grade(state, trimmed)
        // why: the family's other word books what it earned, but the word this card teaches
        // has still not been said — so it holds on it (§3).
        graded.hold?.let { return holding(state, state.answerText, it, graded.match.producedRating()) }
        return when (val verdict = graded.match) {
            Match.Exact -> accepted(state, nowEpochMillis)
            is Match.Typo -> holding(state, verdict.corrected, AlmostReason.Typo, verdict.producedRating(), verdict.shown)
            is Match.OtherWord -> missed(state, text, verdict)
            Match.Wrong -> missed(state, text, null)
        }
    }

    private fun accepted(state: TurnState, nowEpochMillis: Long): TurnReduction = TurnReduction(
        state.copy(feedback = TurnFeedback.Correct, pendingRating = typedRating(state, nowEpochMillis)),
        listOf(TurnEffect.Cued(Cue.Tone(ToneKind.Correct)), TurnEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Explicit))),
    )

    private fun typedRating(state: TurnState, nowEpochMillis: Long): Rating =
        AnswerPace.typed(nowEpochMillis - state.promptShownAtMillis, state.promptChars, state.answerText.length)

    /** An accepted-but-not-clean answer pauses on what it owes back; no beat may take it away. */
    private fun holding(
        state: TurnState,
        correctForm: String,
        reason: AlmostReason,
        rating: Rating?,
        shownForm: String = correctForm,
    ): TurnReduction = TurnReduction(
        state.copy(feedback = TurnFeedback.Almost(correctForm, reason, shownForm), pendingRating = rating),
        listOf(
            TurnEffect.Cued(Cue.Tone(ToneKind.Almost)),
            TurnEffect.Cued(Cue.ReleaseFocus),
        ),
    )

    /**
     * A miss reveals the answer and keeps the field open — the retype is the answer.
     * The refused word is kept whole ([TurnState.rejectedAnswer]): priming the field drops
     * it from the only place it stood, and it is what a report about this card is made of.
     */
    private fun missed(state: TurnState, text: String, other: Match.OtherWord?): TurnReduction = TurnReduction(
        state.copy(feedback = TurnFeedback.Revealed, otherWord = other, rejectedAnswer = text.trim()),
        listOf(TurnEffect.Cued(Cue.Tone(ToneKind.Wrong)), TurnEffect.PrimeField(grading.primed(state, text))),
    )

    /**
     * The answer asked for without one typed: the card carries it, a word owed in the target
     * keeps its field open for the retype, and a meaning goes on with one Next — the miss's
     * own ways on, so not knowing a word earns what a wrong one does.
     */
    private fun unanswered(state: TurnState): TurnReduction = TurnReduction(
        state.copy(feedback = TurnFeedback.Revealed),
        listOf(TurnEffect.Cued(Cue.Tone(ToneKind.Reveal))),
    )

    /**
     * The word goes on screen because the learner cannot listen: same question, same answer,
     * same rating — only the channel it arrives through moves, so nothing here touches the
     * grade. Idempotent, and inert on a card that was never asked by ear.
     */
    private fun showPromptText(state: TurnState): TurnReduction {
        if (!state.shape.byEar || state.promptInText) return unchanged(state)
        return TurnReduction(state.copy(promptInText = true), emptyList())
    }

    /** A typed answer's clock starts once a prompt asked by ear has been heard out, so a long recording costs no Easy. */
    private fun promptHeard(state: TurnState, nowEpochMillis: Long): TurnReduction {
        if (!state.shape.byEar || state.promptInText || state.feedback != TurnFeedback.Neutral) return unchanged(state)
        return TurnReduction(state.copy(promptShownAtMillis = nowEpochMillis), emptyList())
    }

    // MARK: - Choosing

    /** The options come up once, and [AnswerPace]'s clock starts with them. */
    private fun showOptions(state: TurnState, nowEpochMillis: Long): TurnReduction {
        if (state.choices == null || state.optionsShownAtMillis != null || state.revealed) return unchanged(state)
        return TurnReduction(state.copy(optionsShownAtMillis = nowEpochMillis), emptyList())
    }

    /**
     * A pick is graded on the spot by correctness and latency, and the card opens on the answer either way:
     * a right pick holds its rating for the beat, a wrong one waits on Next, so the reveal is seen before the card goes.
     */
    private fun choose(state: TurnState, option: String, nowEpochMillis: Long): TurnReduction {
        val choices = state.choices ?: return unchanged(state)
        val shownAt = state.optionsShownAtMillis ?: return unchanged(state)
        if (state.revealed || option !in choices.options) return unchanged(state)
        val correct = option == choices.answer
        val rating = AnswerPace.chosen(correct, nowEpochMillis - shownAt, choices.optionChars)
        val answered = state.copy(
            chosen = option,
            revealed = true,
            feedback = if (correct) TurnFeedback.Correct else TurnFeedback.Revealed,
            pendingRating = rating,
        )
        val cues = if (correct) {
            listOf(TurnEffect.Cued(Cue.Tone(ToneKind.Correct)), TurnEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Explicit)))
        } else {
            listOf(TurnEffect.Cued(Cue.Tone(ToneKind.Wrong)))
        }
        return TurnReduction(answered, cues)
    }

    // MARK: - Leaving the turn

    /**
     * The explicit tap that stands in for a beat books exactly what the beat would have —
     * an almost hold's parked rating, and otherwise whatever [advanceElapsed] was waiting to fire.
     * One rule, so the button a screen reader gets cannot grade differently from the timer.
     */
    private fun confirmPending(state: TurnState): TurnReduction {
        if (state.feedback is TurnFeedback.Almost) {
            return rate(state, AnswerGrade(state.pendingRating ?: Rating.Hard, AnswerOutcome.Almost))
        }
        return advanceElapsed(state)
    }

    /** Only the state that armed the beat may book on it; a stray one books nothing. A right pick books its own rating. */
    private fun advanceElapsed(state: TurnState): TurnReduction = when {
        state.feedback == TurnFeedback.Correct -> rate(state, AnswerGrade.right(state.pendingRating ?: Rating.Good))
        state.feedback == TurnFeedback.Revealed && state.retryApproved -> rate(state, AnswerGrade.FLAWED)
        else -> unchanged(state)
    }

    /**
     * Giving up on an open retry is an honest Again, booked DIRECT: that field already was the
     * one write-out the word gets, so nothing may hand it a second one.
     * A missed pick has had no field, so its Again may still ask for the write-out.
     */
    private fun giveUp(state: TurnState): TurnReduction {
        if (state.feedback != TurnFeedback.Revealed) return unchanged(state)
        if (state.choices != null) return rate(state, AnswerGrade.MISSED)
        return TurnReduction(state, listOf(TurnEffect.Answer(AnswerGrade.MISSED, state.sharers)))
    }

    /**
     * A grade leaves the turn — unless the word owes a write-out first
     * ([TurnWriteOut.wanted]), where it is HELD unchanged until the copy is done.
     */
    private fun rate(state: TurnState, grade: AnswerGrade): TurnReduction {
        if (state.copyStep == null && writeOut.wanted(state, grade)) {
            return TurnReduction(
                state.copy(
                    copyStep = CopyStep(pendingGrade = grade, missed = false, written = false),
                    retypedMeaning = false,
                    revealed = true,
                ),
                emptyList(),
            )
        }
        return TurnReduction(state, listOf(TurnEffect.Answer(grade, state.sharers)))
    }

    private fun unchanged(state: TurnState) = TurnReduction(state, emptyList())
}

package net.spross.kern.session

import net.spross.kern.model.Card
import net.spross.kern.model.FormTag
import net.spross.kern.model.Counterpart
import net.spross.kern.model.PresentationRole
import net.spross.kern.model.PromptSide
import net.spross.kern.model.TurnAnswer
import net.spross.kern.model.TurnShape
import net.spross.kern.model.Rating
import net.spross.kern.model.counterpart
import net.spross.kern.model.shape

/**
 * Where one answer stands inside a turn.
 *
 * Named by what it says about the ANSWER, never by the color a field wears for it:
 * the same four states drive a text field, a card face and a screen reader announcement.
 */
sealed interface TurnFeedback {
    /** Nothing decided yet — the turn is still open. */
    data object Neutral : TurnFeedback

    /** The word came back clean, and it stands in the learner's own text. */
    data object Correct : TurnFeedback

    /**
     * Accepted, but not cleanly.
     * [correctForm] is the form the card owes back, and the turn holds here until it has been seen —
     * which is why no beat is armed for it. [shownForm] is how the correction reads on screen
     * ([Match.Typo.shown]); the voice says [correctForm].
     */
    data class Almost(
        val correctForm: String,
        val reason: AlmostReason,
        val shownForm: String = correctForm,
    ) : TurnFeedback

    /**
     * The word was NOT produced: the card carries the answer and the retry stays open.
     * The one state where the card and the field deliberately say different things
     * (see [TurnState.retryApproved]).
     */
    data object Revealed : TurnFeedback
}

/** Why an accepted answer is only [TurnFeedback.Almost]. */
enum class AlmostReason {
    /** A slip inside the typo budget; the proper spelling is what is owed back. */
    Typo,

    /**
     * Another concept's word whose source differs from the prompt only by its capital
     * (sw `kukohoa` for de `Husten`, `TurnGrading.grade`); rated as a slip, and what is owed back is THIS card's answer.
     */
    Family,
}

/**
 * "Finishing the word IS the answer": the beat after a live-typed answer goes exact.
 * Short enough that moving on still reads as finishing the word rather than a separate beat after it.
 */
const val ADVANCE_LIVE_MS: Long = 450

/**
 * The beat after an explicit Check/Enter — long enough that the correctness cue
 * and the tap's own confirmation both land before the turn moves.
 */
const val ADVANCE_EXPLICIT_MS: Long = 1200

/**
 * How long an accepted answer stands before the turn moves on, by how it was confirmed.
 * One pair of numbers for every surface, so a new screen cannot mint a second timing.
 */
enum class AdvanceBeat(val delayMs: Long) {
    Live(ADVANCE_LIVE_MS),
    Explicit(ADVANCE_EXPLICIT_MS),
}

/**
 * The write-it-out step: a word you MISSED gets typed once with the answer in view
 * before the turn ends — the bit of encoding a reveal plus a single tap never gives.
 *
 * It is encoding, never a grade. [pendingGrade] was already decided and is applied
 * unchanged (README §6).
 */
data class CopyStep(
    /** Held, never changed. */
    val pendingGrade: AnswerGrade,
    /** The submitted copy was a different word — point back at the card. */
    val missed: Boolean,
    /** The word stands written exactly; [AdvanceBeat.Live] is armed. */
    val written: Boolean,
)

/**
 * One turn, whole and immutable: the card under review, how it was asked,
 * and everything the answer has done to it so far.
 *
 * The learner's TEXT is not in here — the platform owns the field, the keyboard and the
 * focus, and hands text in through [TurnIntent]. What is in here is every rule that
 * decides what the text means and which rating it earns, plus the one answer the machine
 * itself takes out of the field ([rejectedAnswer]) and would otherwise destroy.
 */
data class TurnState(
    /** The card under review: what is graded, and what a write-out copies. */
    val card: Card,
    /** How the turn was asked; every rule reads it as its [shape]. */
    val role: PresentationRole,
    /** [TurnAnswer.Chosen] puts no field on the turn: its answer is picked off [choices]. */
    val answer: TurnAnswer,
    /** The form the prompt stands on, in the language [TurnShape.asks] names. */
    val promptForm: String,
    /** Which inflected form [promptForm] is; null for the citation form or a synonym. */
    val promptTag: FormTag? = null,
    /** `reviewCount == 0`: the word is being taught, so a miss is still written out. */
    val firstExposure: Boolean,
    /** A word past the growing bar is never slowed down by a write-out. */
    val arrived: Boolean,
    /** Whether the word has cleared the settled stability bar (picks target-language notes). */
    val wordSettled: Boolean = false,
    val feedback: TurnFeedback,
    /** The card carries the answer: a choice turn was answered, or the write-out stands. */
    val revealed: Boolean,
    /** What an [TurnFeedback.Almost] hold already earned, applied when it is confirmed. */
    val pendingRating: Rating?,
    /** Set when the typed answer is a word the catalog owns elsewhere; the reveal names it. */
    val otherWord: Match.OtherWord?,
    /**
     * The answer that was turned down, as it was written. Kept because the miss that turned
     * it down primes the field past it ([TurnEffect.PrimeField]), and a report filed after
     * that would otherwise carry nothing where the rejected answer IS the report
     * (`box.ReportedIssue.learnerInput`). Null until an answer is rejected.
     */
    val rejectedAnswer: String? = null,
    /**
     * The other concepts whose card shows this same prompt in this direction, by id
     * (`TurnGrading.sharers`): each one's answer is right, and the review credits each ([TurnEffect.Answer]).
     */
    val sharers: List<String> = emptyList(),
    /**
     * What the prompted form means BESIDES this card, seed order — the other side of the
     * merge the grading rule credits. Empty unless the turn asks what a word means, and
     * empty for a form only one concept prints, which is nearly all of them.
     */
    val alsoMeans: List<String> = emptyList(),
    /** The retype after a miss has reached the word: the field is right while the card still reveals. */
    val retryApproved: Boolean,
    /** A retype or write-out heads for the card's meaning, in the learner's own language (`TurnGrading.headsForMeaning`): a nudge, never a grade. */
    val retypedMeaning: Boolean = false,
    /** Non-null ⇒ the write-out owns the turn. */
    val copyStep: CopyStep?,
    /**
     * The sound prompt has been PUT IN WRITING: the word the learner could not listen to
     * stands as text instead, and nothing else about the turn moves — same answer, same
     * language, same rating. It lasts the session run ([SessionRunState.cannotListen]):
     * every later card asked by ear goes up in writing, still said aloud — silencing is the mute switch's.
     */
    val promptInText: Boolean,
    /** Where a typed answer's clock starts: the card's arrival, or the end of a prompt heard by ear ([TurnIntent.PromptHeard]). */
    val promptShownAtMillis: Long,
    /** The tiles of a [TurnAnswer.Chosen] turn; null on a typed one. */
    val choices: TurnChoices? = null,
    /**
     * When the options came up, which starts [AnswerPace]'s clock;
     * null while the prompt still stands alone for its recall pause ([recallPauseMs]).
     */
    val optionsShownAtMillis: Long? = null,
    /** The option picked; null before a pick and after "don't know". */
    val chosen: String? = null,
    /**
     * A miss asks for the word typed again ([retypes]); false where the turn only reveals it and goes on —
     * the placement check, whose walk counts the first answer alone.
     */
    val retypeAsked: Boolean = true,
) {
    /** What [role] means, and the only thing any turn rule reads of it. */
    val shape: TurnShape
        get() = role.shape

    /** The answer is the target word; otherwise it is the meaning. */
    val answersInTarget: Boolean
        get() = shape.asks == PromptSide.Source

    /**
     * The card carries the answer, because nothing was produced.
     * A clean answer and a typo's correction already stand in the learner's own text,
     * where revealing again would put the same word on screen twice.
     */
    val answerRevealed: Boolean
        get() = feedback == TurnFeedback.Revealed || revealed

    /** The turn asks for the word in writing — what mounts the answer field. */
    val typesAnswer: Boolean
        get() = answer == TurnAnswer.Typed

    /**
     * How long the prompt stands alone before the options come up, so the answer is recalled
     * before it can be spotted. The platform runs the timer and hands [TurnIntent.ShowOptions] in;
     * where a screen reader runs it shows them at once, since hidden tiles cannot be found.
     */
    val recallPauseMs: Long
        get() = AnswerPace.recallPauseMs(promptChars)

    /** The options are still held back for the recall pause. */
    val optionsHeld: Boolean
        get() = choices != null && optionsShownAtMillis == null && !revealed

    /**
     * What the tiles read as picked ([net.spross.kern.design.ChoiceTile.of]): the pick once there is one,
     * null while the question is owed.
     */
    val tilesChosen: String?
        get() = if (revealed) chosen ?: "" else null

    /** The pace mark a right answer wears, on its tile or in its field ([AnswerPace.pace]). */
    val pace: Pace?
        get() = if (feedback == TurnFeedback.Correct) pendingRating?.let(AnswerPace::pace) else null

    /**
     * The word the card owes back is on screen and the turn is waiting on the learner:
     * either the card carries it, or an [TurnFeedback.Almost] hold's correction does.
     *
     * What a surface offering something ABOUT the word rather than about the answer —
     * reporting it, suspending it — is gated on. Before it the learner has not seen
     * the translation they would be judging; where a beat is already armed the card is on
     * its way out from under whatever they opened.
     */
    val answerOut: Boolean
        get() = answerRevealed || feedback is TurnFeedback.Almost

    /** What had to be READ before recall could start: the prompted form, heard or written. */
    val promptChars: Int
        get() = promptForm.length

    /** The target word this turn puts on the card, on whichever side: the prompted form, or the one the prompt asks for. */
    val targetForm: String
        get() = if (shape.asks == PromptSide.Target) promptForm else counterpart(card.target, promptTag).text

    /**
     * The meaning this turn puts on the card: the prompted form where the meaning asks,
     * else the source's own form for the prompt's tag, or its citation and the marker for the rest.
     */
    val sourceForm: Counterpart
        get() = if (shape.asks == PromptSide.Source) Counterpart(promptForm, null) else counterpart(card.source, promptTag)

    /**
     * The language the ANSWER is written in. The one place a field's placeholder,
     * a screen reader tag and a keyboard hint read it from.
     */
    val answerLang: String
        get() = if (answersInTarget) card.target.lang else card.source.lang

    /** The form the turn owes back, in the form the prompt asks for. What a miss reveals as the answer. */
    val answerText: String
        get() = if (answersInTarget) targetForm else sourceForm.text

    /**
     * A miss keeps the field open for the retype — except where the miss was a MEANING:
     * nothing is ever written out in the language the learner already has, so
     * the reveal stands alone and the one way on is [TurnIntent.GiveUp], an honest Again.
     */
    val retypes: Boolean
        get() = feedback == TurnFeedback.Revealed && answersInTarget && typesAnswer && retypeAsked

    /**
     * The answer a report filed from this turn carries, given the [fieldText] standing now:
     * the word the catalog turned down where there was one, else what the learner has
     * written. A retype reached with the answer in view says nothing about the catalog,
     * and the word it refused says everything.
     */
    fun answerForReport(fieldText: String): String = rejectedAnswer ?: fieldText
}

/** What the learner does to a turn. */
sealed class TurnIntent {
    /**
     * A live keystroke, in whichever field the turn currently owns:
     * the answer, the retype after a miss, or the write-out.
     */
    data class InputChanged(val text: String) : TurnIntent()

    /** Check/Enter with text standing. */
    data class Submit(val text: String) : TurnIntent()

    /** The recall pause ran out, or the learner tapped for the options early: they come up and the clock starts. */
    data object ShowOptions : TurnIntent()

    /** One of the options, picked. */
    data class Choose(val option: String) : TurnIntent()

    /**
     * The explicit tap that stands in for a beat: an [TurnFeedback.Almost] hold's "Weiter",
     * and the same button where a screen reader runs and no timer ever armed.
     */
    data object ConfirmPending : TurnIntent()

    /** The platform's armed beat elapsed. */
    data object AdvanceElapsed : TurnIntent()

    /** Give up on an open retry, or go on past a miss nothing retypes. */
    data object GiveUp : TurnIntent()

    /** Enter in the write-out field. */
    data class CopySubmit(val text: String) : TurnIntent()

    /** Leave the write-out; the rating is already decided, so skipping costs nothing. */
    data object SkipCopy : TurnIntent()

    /** "Can't listen right now?" — put the sound prompt's word on screen as text. */
    data object ShowPromptText : TurnIntent()

    /** The prompt's autoplay ended, or never sounded: a prompt asked by ear is only heard from here. */
    data object PromptHeard : TurnIntent()
}

/** What a reduction asks the platform to do about the world outside the turn. */
sealed class TurnEffect {
    /** Terminal: hand the grade, and the cards it also credits ([TurnState.sharers]), to the run ([SessionIntent.Answer]). The turn is over. */
    data class Answer(val grade: AnswerGrade, val sharers: List<String> = emptyList()) : TurnEffect()

    /** The verdict's cue around the turn — the beat, the sound, the keyboard. */
    data class Cued(val cue: Cue) : TurnEffect()

    /** Put [text] in the field the turn owns — the CONTENT is the rule, the field is not. */
    data class PrimeField(val text: String) : TurnEffect()
}

/** The closed result of one intent: the next state plus what it asks for. */
data class TurnReduction(val state: TurnState, val effects: List<TurnEffect>)

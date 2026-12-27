package net.spross.kern.session

import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.PromptSide
import net.spross.kern.model.TurnShape
import net.spross.kern.model.answerForms

/**
 * What a typed answer is worth to a [TurnMachine] turn, in the language the turn asks it in:
 * the target word against the whole join ([grader], [normalizer]), or — asked by ear — the
 * meaning, in the source language's own terms ([meaningNormalizer]).
 */
internal class TurnGrading(
    private val grader: CatalogAnswerGrader,
    private val normalizer: AnswerNormalizer,
    private val meaningNormalizer: AnswerNormalizer,
) {

    /**
     * The meanings [promptForm] carries besides this card's own — what the reveal has to say
     * where the target language merges two of the source's words into one of its own.
     *
     * Only where the turn ASKS what a word means: a prompt in the source stands on the source word,
     * and probing the target index with it would hit real cards in a same-script pair.
     * What already stands on the reveal comes out — the rule `DisplayText.alternates` keeps
     * inside one concept, applied across them, so nothing is offered back as though it were news.
     */
    fun alsoMeans(
        card: Card,
        shape: TurnShape,
        promptForm: String,
    ): List<String> {
        if (shape.asks == PromptSide.Source) return emptyList()
        val standing = (listOf(card.source.text) + card.source.teaches).toSet()
        return grader.conceptsSharing(promptForm, card)
            .map { it.source.text }
            .filterNot { it in standing }
            .distinct()
    }

    /**
     * The other concepts whose card shows this turn's prompt in this direction, by id:
     * each answers it rightly, and the review credits each ([TurnState.sharers]).
     * Asked what a target form means, every concept that prints it ([alsoMeans]'s);
     * asked for the word, every concept whose source shows the same prompt (de `gehen` is to go AND to walk).
     */
    fun sharers(card: Card, shape: TurnShape, promptForm: String): List<String> {
        val sharers = if (shape.asks == PromptSide.Source) {
            grader.promptSharers(card, meaningNormalizer.answerLanguage, promptForm)
        } else {
            grader.conceptsSharing(promptForm, card)
        }
        return sharers.map { it.id }.distinct()
    }

    /**
     * Keep the leading WHOLE words that were already right and drop the wrong tail, so the
     * retype picks up where the slip started instead of from scratch. Nothing kept clears it.
     * A kept word is written as the ANSWER spells it — a forgiven slip is not left for the
     * learner to hunt down — and the last answer word is never primed, so the field cannot
     * hand over a finished retype. A meaning primes nothing: it has no retype ([TurnState.retypes]).
     */
    fun primed(state: TurnState, text: String): String {
        if (!state.answersInTarget) return ""
        val expected = AnswerNormalizer.words(state.answerText)
        val count = normalizer.matchingPrefixWordCount(text, state.answerText)
        val kept = expected
            .take(minOf(count, expected.size - 1))
            .joinToString(" ")
        return if (kept.isEmpty()) "" else "$kept "
    }

    /** Live green is an exact answer for any concept the prompt stands for, never a held one. */
    fun isExact(state: TurnState, text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        val graded = grade(state, trimmed)
        return graded.match == Match.Exact && graded.hold == null
    }

    /**
     * [text] is the card's meaning, whole or its first [MEANING_START] letters on, written where the target word is owed.
     * Letters a right answer begins with are left alone, since they may still be on their way there (en `hotel`, eo `hotelo`).
     */
    fun headsForMeaning(state: TurnState, text: String): Boolean {
        val card = state.card
        val verb = card.kind == CardKind.Verb
        val typed = meaningNormalizer.comparisonForms(text, verb)
        val meanings = (listOf(state.sourceForm.text, card.source.text) + card.source.teaches)
            .flatMap { meaningNormalizer.comparisonForms(it, verb) }
        if (typed.none { start -> start in meanings || start.length >= MEANING_START && meanings.any { it.startsWith(start) } }) return false
        val started = normalizer.normalize(text)
        return answerForms(card, state.promptTag).right.none { normalizer.normalize(it).startsWith(started) }
    }

    /**
     * The verdict [text] earns, in the language THIS turn asks its answer in.
     *
     * A prompt in the target owes the MEANING ([meaningSide]) — writing back the word that
     * stood or played proves the eye or ear worked and nothing else — so it is graded by the source
     * language's normalizer, whose articles and typo budget are the ones the learner is
     * writing under. A prompt in the source owes the target word, with the whole join in view.
     *
     * Either way the prompt may stand for more than one concept: the target writes alike what
     * the source splits (sw `kuacha` is verlassen AND aufhören), or the source writes alike what
     * the target splits (de `gehen` is kwenda AND kutembea), and every concept the prompt stands
     * for answers it fully. The prompted card leads — its own verdict wins where it has one.
     *
     * The word whose source differs from the prompt only by its capital is almost: typed for de `Husten`,
     * sw `kukohoa` (`husten`) is held as [AlmostReason.Family] on this card's own answer.
     */
    fun grade(state: TurnState, text: String): Graded {
        if (state.answersInTarget) {
            val match = merged(
                own = grader.grade(text, state.card, state.promptTag),
                shared = grader.promptSharers(state.card, meaningNormalizer.answerLanguage, state.promptForm)
                    .map { grader.grade(text, it, state.promptTag) },
            )
            if (match !is Match.OtherWord || grader.otherOwners(text, state.card).none { family(it, state.card) }) return Graded(match)
            return Graded(Match.Typo(corrected = state.answerText), hold = AlmostReason.Family)
        }
        return Graded(
            merged(
                own = meaningNormalizer.evaluate(text, meaningSide(state.card)),
                shared = grader.conceptsSharing(state.promptForm, state.card).map { meaningNormalizer.evaluate(text, meaningSide(it)) },
            ),
        )
    }

    private fun merged(own: Match, shared: List<Match>): Match = when {
        own == Match.Exact -> own
        Match.Exact in shared -> Match.Exact
        // A slip is forgiven against the word it was aiming at, and the prompted card owns
        // its own slips first — the same order the normalizer keeps a card's text ahead of
        // its `accepts` in.
        own is Match.Typo -> own
        else -> shared.firstOrNull { it is Match.Typo } ?: own
    }

    /** The other concept's source is the prompt's word but for its capital (de `Husten`/`husten`), which is easy to miss. */
    private fun family(other: Card, card: Card): Boolean =
        other.source.text != card.source.text && other.source.text.equals(card.source.text, ignoreCase = true)

    private companion object {
        /** Fewer letters begin too many words to tell the language by. */
        const val MEANING_START = 3
    }

    /** A verdict, plus the hold the family's other word earns. */
    data class Graded(val match: Match, val hold: AlmostReason? = null)
}

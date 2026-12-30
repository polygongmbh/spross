package net.spross.kern.session

import kotlin.random.Random
import net.spross.kern.box.BoxState
import net.spross.kern.box.Inventory
import net.spross.kern.box.Statistics
import net.spross.kern.model.Card
import net.spross.kern.model.Language
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.Realization
import net.spross.kern.model.rotatedForm

/**
 * The cards a multiple-choice question draws its wrong options from, each side resolved once —
 * every card in one of its [MultipleChoice.offeredForms], rotating with its own review count.
 * The watch snapshot and the phone's choice turns read the same pool.
 *
 * Wrong options are words the learner has met, so a wrong pick links two known words,
 * which the reveal corrects, rather than planting a new one.
 * [wider] stands behind them only where too few have been met to fill the tiles — a box's first words.
 */
class ChoicePool internal constructor(
    pool: List<Card>,
    private val reviewCounts: Map<String, Int>,
    private val fresh: Set<String>,
    private val citationPrefixes: Map<Language, List<String>>,
    private val wider: () -> List<Card> = { emptyList() },
) {
    private val target by lazy { options(pool) { it.target } }
    private val meaning by lazy { options(pool) { it.source } }
    private val widerTarget by lazy { options(wider()) { it.target } }
    private val widerMeaning by lazy { options(wider()) { it.source } }

    /** The pool on the asked side, minus the card itself and every card in [alsoRight]. */
    internal fun candidates(meaningSide: Boolean, cardId: String, alsoRight: Set<String>): List<MultipleChoice.Option> =
        (if (meaningSide) meaning else target).without(cardId, alsoRight)

    /** [card]'s own answer, on the asked side. */
    internal fun own(meaningSide: Boolean, card: Card): MultipleChoice.Option =
        option(card, if (meaningSide) card.source else card.target)

    /**
     * The tiles for one question: the answer and [MultipleChoice.PER_QUESTION] wrong options,
     * drawn from the ranked shortlist and shuffled by [random].
     * [alsoRight] are the cards whose option would answer the question too — never offered as wrong.
     */
    fun question(card: Card, meaningSide: Boolean, alsoRight: Set<String>, random: Random): TurnChoices {
        val answer = own(meaningSide, card)
        var shortlist = MultipleChoice.distractors(answer, candidates(meaningSide, card.id, alsoRight))
        if (shortlist.size < MultipleChoice.PER_QUESTION) {
            val more = (if (meaningSide) widerMeaning else widerTarget).without(card.id, alsoRight)
            shortlist = (shortlist + MultipleChoice.distractors(answer, more)).distinct()
        }
        val wrong = shortlist.shuffled(random).take(MultipleChoice.PER_QUESTION)
        return TurnChoices(options = (wrong + answer.text).shuffled(random), answer = answer.text)
    }

    private fun List<Pair<String, MultipleChoice.Option>>.without(cardId: String, alsoRight: Set<String>) =
        mapNotNull { (id, offered) -> offered.takeIf { id != cardId && id !in alsoRight } }

    private fun options(cards: List<Card>, side: (Card) -> Realization) = cards.map { it.id to option(it, side(it)) }

    private fun option(card: Card, side: Realization): MultipleChoice.Option {
        val forms = MultipleChoice.offeredForms(side.text, side.teaches + side.forms.map { it.text })
        val form = rotatedForm(card.id, forms, reviewCounts[card.id] ?: 0)
        return MultipleChoice.Option(
            text = MultipleChoice.optionForm(form, card.kind, citationPrefixes[side.lang].orEmpty()),
            kind = card.kind,
            area = card.area,
            fresh = card.id in fresh,
        )
    }

    companion object {
        /** A pool of [cards], every one met once — for a caller that holds cards but no box. */
        fun of(cards: List<Card>): ChoicePool = ChoicePool(cards, emptyMap(), emptySet(), emptyMap())

        /**
         * The phone's pool: every active card in the box the learner has answered,
         * and behind it the whole join, for a box too new to fill four tiles.
         * [languages] are `languages.json`'s, for the citation prefixes [MultipleChoice.optionForm] takes off.
         */
        fun of(state: BoxState, languages: Map<Language, LanguageInfo>): ChoicePool {
            val met = Inventory.active(state).filter { it.memory != null && it.cardId in state.cards }
            val metIds = met.map { it.cardId }.toSet()
            return ChoicePool(
                pool = met.map { state.cards.getValue(it.cardId) },
                reviewCounts = met.associate { it.cardId to it.reviewCount },
                fresh = met.filterNot { Statistics.hasArrived(it) }.map { it.cardId }.toSet(),
                citationPrefixes = languages.mapValues { it.value.optionalVerbPrefixes },
                wider = { state.cards.values.filter { it.id !in metIds } },
            )
        }
    }
}

/** The tiles of one choice turn, in the order they stand; [answer] is the one the verdict marks right. */
data class TurnChoices(val options: List<String>, val answer: String) {
    /** What has to be read before a pick: every option's characters ([AnswerPace]'s windows scale with it). */
    val optionChars: Int get() = options.sumOf { it.length }
}

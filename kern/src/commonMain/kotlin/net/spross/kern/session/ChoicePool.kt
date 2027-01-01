package net.spross.kern.session

import kotlin.random.Random
import net.spross.kern.box.BoxState
import net.spross.kern.box.Inventory
import net.spross.kern.box.Statistics
import net.spross.kern.model.Card
import net.spross.kern.model.FormTag
import net.spross.kern.model.Language
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.Realization
import net.spross.kern.model.counterpart
import net.spross.kern.model.inflectedDimensions
import net.spross.kern.model.rotatedForm

/**
 * The cards a multiple-choice question draws its wrong options from, each side and form tag resolved once —
 * matching the prompt's inflection ([counterpart]), with citation synonyms rotating via [MultipleChoice.offeredForms].
 * The watch snapshot and the phone's choice turns read the same pool.
 *
 * Wrong options are words the learner has met, so a wrong pick links two known words,
 * which the reveal corrects, rather than planting a new one.
 * [wider] stands behind them only where too few have been met to fill the tiles — a box's first words.
 */
class ChoicePool internal constructor(
    private val pool: List<Card>,
    private val reviewCounts: Map<String, Int>,
    private val fresh: Set<String>,
    private val citationPrefixes: Map<Language, List<String>>,
    private val wider: () -> List<Card> = { emptyList() },
) {
    private val mainCache = mutableMapOf<Pair<Boolean, FormTag?>, List<Pair<String, MultipleChoice.Option>>>()
    private val widerCards by lazy(wider)
    private val widerCache = mutableMapOf<Pair<Boolean, FormTag?>, List<Pair<String, MultipleChoice.Option>>>()

    private fun main(meaningSide: Boolean, tag: FormTag?) =
        mainCache.getOrPut(meaningSide to tag) { options(pool, tag) { if (meaningSide) it.source else it.target } }

    private fun widerOptions(meaningSide: Boolean, tag: FormTag?) =
        widerCache.getOrPut(meaningSide to tag) { options(widerCards, tag) { if (meaningSide) it.source else it.target } }

    /** The pool on the asked side and form, minus the card itself and every card in [alsoRight]. */
    internal fun candidates(
        meaningSide: Boolean,
        cardId: String,
        alsoRight: Set<String>,
        tag: FormTag? = null,
    ): List<MultipleChoice.Option> = main(meaningSide, tag).without(cardId, alsoRight)

    /** [card]'s own answer, on the asked side and form. */
    internal fun own(meaningSide: Boolean, card: Card, tag: FormTag? = null): MultipleChoice.Option =
        option(card, if (meaningSide) card.source else card.target, tag)

    /**
     * The tiles for one question: the answer and [MultipleChoice.PER_QUESTION] wrong options,
     * drawn from the ranked shortlist and shuffled by [random].
     * [alsoRight] are the cards whose option would answer the question too — never offered as wrong.
     */
    fun question(
        card: Card,
        meaningSide: Boolean,
        alsoRight: Set<String>,
        random: Random,
        promptTag: FormTag? = null,
    ): TurnChoices {
        val answer = own(meaningSide, card, promptTag)
        var shortlist = MultipleChoice.distractors(answer, candidates(meaningSide, card.id, alsoRight, promptTag))
        if (shortlist.size < MultipleChoice.PER_QUESTION) {
            val more = widerOptions(meaningSide, promptTag).without(card.id, alsoRight)
            shortlist = (shortlist + MultipleChoice.distractors(answer, more)).distinct()
        }
        val wrong = shortlist.shuffled(random).take(MultipleChoice.PER_QUESTION)
        return TurnChoices(options = (wrong + answer.text).shuffled(random), answer = answer.text)
    }

    private fun List<Pair<String, MultipleChoice.Option>>.without(cardId: String, alsoRight: Set<String>) =
        mapNotNull { (id, offered) -> offered.takeIf { id != cardId && id !in alsoRight } }

    private fun options(cards: List<Card>, tag: FormTag?, side: (Card) -> Realization) =
        cards.map { it.id to option(it, side(it), tag) }

    private fun option(card: Card, side: Realization, tag: FormTag?): MultipleChoice.Option {
        val resolved = counterpart(side, tag)
        val inflected = tag != null && (
            resolved.text != side.text ||
                (resolved.marker == null && tag.values.keys.any { it in side.inflectedDimensions })
            )
        val forms = when {
            // An inflected counterpart (pl `Hälse`, f `Lehrerin`) stands on its own, never mixed with citation synonyms.
            inflected -> listOf(resolved.text)
            // A bound stem (`-ako`) cannot stand on a tile; its agreeing forms stand in for it.
            resolved.text.startsWith(MultipleChoice.BOUND_STEM) ->
                MultipleChoice.offeredForms(resolved.text, side.teaches + side.forms.map { it.text })
            else -> MultipleChoice.offeredForms(resolved.text, side.teaches)
        }
        val form = rotatedForm(card.id, forms, reviewCounts[card.id] ?: 0)
        return MultipleChoice.Option(
            text = MultipleChoice.optionForm(form, card.kind, citationPrefixes[side.lang].orEmpty()),
            kind = card.kind,
            area = card.area,
            fresh = card.id in fresh,
            formMatched = resolved.marker == null,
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

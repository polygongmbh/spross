package net.spross.kern.box

import kotlin.random.Random
import net.spross.kern.model.Card
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.articledForm
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.CatalogAnswerGrader
import net.spross.kern.session.Match

/** One word the check asks: its meaning on screen, the target typed back. */
data class PlacementProbe(
    val cardId: String,
    val area: String,
    /** The meaning, in the known language. */
    val prompt: String,
    val emoji: String?,
)

/** What one answer came to, and the word it asked for, shown before the next one. */
data class PlacementVerdict(val cardId: String, val known: Boolean, val answer: String)

/**
 * Where a check stands: the shelf it is on, the word it asks, and the frontier it has reached.
 * [throughArea] is the last shelf passed — the floor it started from until it passes one —
 * and what [BoxEngine.place] is handed at the end.
 */
data class PlacementCheckState(
    val shelf: Int,
    /** The shelf's words in the order this check asks them. */
    val sample: List<String>,
    val asked: Int,
    val known: Int,
    val probe: PlacementProbe?,
    /** The answer before [probe], or null before the first. */
    val verdict: PlacementVerdict?,
    val throughArea: String?,
    val shelvesWalked: Int,
    /** The walk stopped at [PlacementCheck.MAX_SHELVES] still passing: the learner knows at least this much. */
    val capped: Boolean,
    internal val seed: Long,
) {
    val finished: Boolean get() = probe == null
}

/**
 * A short check of how far the learner's words reach, shelf by shelf from a level's floor:
 * the meaning on screen, the target typed back, graded as a produce turn grades it ([CatalogAnswerGrader]) —
 * typos, `accepts` and merged prompts alike — and "don't know" an honest miss.
 * No self-grade: learners overrate what they know, and the floor is already their own judgement;
 * the check is where an answer stands in for it, so it only ever raises the floor.
 *
 * Two words a shelf, drawn at random: two known pass it, two missed stop the walk, one of each asks a third.
 * A shelf of fewer words is decided by the words it has. The walk stops after [MAX_SHELVES],
 * and never asks the last shelf, which a placement never seeds.
 * Nothing it does is booked: no schedule, no log, no day.
 */
class PlacementCheck(cards: List<Card>, target: LanguageInfo, private val source: LanguageInfo) {

    private val ladder = PlacementLadder(cards)
    private val byId = cards.associateBy { it.id }
    private val grader = CatalogAnswerGrader(AnswerNormalizer(target), cards)

    /** A check from the shelf after [floor] ([PlacementLadder.floor]), its draws from [seed]. */
    fun open(floor: String?, seed: Long): PlacementCheckState {
        val start = ladder.shelfIndex(floor)
        return entering(start + 1, floor, walked = 0, verdict = null, seed = seed)
    }

    /** The learner's typed [text] for the word on screen; blank is "don't know". */
    fun answer(state: PlacementCheckState, text: String): PlacementCheckState {
        val probe = state.probe ?: return state
        val card = byId.getValue(probe.cardId)
        val known = text.isNotBlank() && knows(text.trim(), card)
        val verdict = PlacementVerdict(card.id, known, articledForm(card.target.grammar["article"], card.target.text))
        val asked = state.asked + 1
        val knownCount = state.known + if (known) 1 else 0
        val size = state.sample.size
        val needed = minOf(PASS, size)
        val shelf = ladder.shelves[state.shelf]
        return when {
            knownCount >= needed -> {
                val walked = state.shelvesWalked + 1
                if (walked >= MAX_SHELVES) {
                    state.copy(probe = null, verdict = verdict, throughArea = shelf.area, shelvesWalked = walked, capped = true)
                } else {
                    entering(state.shelf + 1, shelf.area, walked, verdict, state.seed)
                }
            }
            knownCount + (size - asked) < needed ->
                state.copy(probe = null, verdict = verdict, shelvesWalked = state.shelvesWalked + 1)
            else -> state.copy(
                asked = asked,
                known = knownCount,
                probe = probe(state.sample[asked]),
                verdict = verdict,
            )
        }
    }

    /** Where the check started or stands, in words — [PlacementLadder.wordsThrough]. */
    fun wordsThrough(state: PlacementCheckState): Int = ladder.wordsThrough(state.throughArea)

    private fun entering(index: Int, through: String?, walked: Int, verdict: PlacementVerdict?, seed: Long): PlacementCheckState {
        // why: the last shelf is never placed, so passing it would claim what a placement cannot give.
        val shelf = ladder.shelves.getOrNull(index)?.takeIf { index < ladder.shelves.size - 1 }
        val sample = shelf?.words?.shuffled(Random(seed + index))?.take(MAX_ASKED).orEmpty()
        return PlacementCheckState(
            shelf = index,
            sample = sample,
            asked = 0,
            known = 0,
            probe = sample.firstOrNull()?.let { probe(it) },
            verdict = verdict,
            throughArea = through,
            shelvesWalked = walked,
            capped = false,
            seed = seed,
        )
    }

    private fun probe(cardId: String): PlacementProbe {
        val card = byId.getValue(cardId)
        return PlacementProbe(card.id, card.area, card.source.text, card.emoji)
    }

    /** A clean answer or a forgiven slip, to this word or to one the prompt also means (de `gehen`). */
    private fun knows(text: String, card: Card): Boolean =
        (listOf(card) + grader.promptSharers(card, source)).any { grader.grade(text, it).accepted }

    private val Match.accepted: Boolean get() = this == Match.Exact || this is Match.Typo

    companion object {
        /** Known words that pass a shelf. */
        const val PASS: Int = 2

        /** Words a shelf asks at most: a third decides a split. */
        const val MAX_ASKED: Int = 3

        /** Shelves a check walks at most, so a confident learner is not typing fifty words. */
        const val MAX_SHELVES: Int = 8
    }
}

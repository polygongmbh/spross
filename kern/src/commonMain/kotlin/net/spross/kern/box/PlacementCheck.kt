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
 * [throughArea] is the last shelf known — the baseline it started from until a shelf decides otherwise —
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
    /** Words answered so far, across shelves. */
    val wordsAsked: Int,
    /** The way the walk is heading: 1 up, -1 down, 0 before the first shelf decides. */
    val step: Int,
    /** The walk stopped at [PlacementCheck.MAX_WORDS] still climbing: the learner knows at least this much. */
    val capped: Boolean,
    internal val seed: Long,
) {
    val finished: Boolean get() = probe == null
}

/**
 * A short check that refines the learner's own level, shelf by shelf around its boundary:
 * the meaning on screen, the target typed back, graded as a produce turn grades it ([CatalogAnswerGrader]) —
 * typos, `accepts` and merged prompts alike — and "don't know" an honest miss.
 * No self-grade: learners misjudge what they know, so the chosen level is the baseline and the answers move it.
 *
 * It starts on the baseline's last placed shelf. Two words a shelf, drawn at random:
 * two known pass it and step up a shelf, two missed fail it and step down, one of each asks a third.
 * A shelf of fewer words is decided by the words it has.
 * The walk stops where it turns back, after about [MAX_WORDS] words, at the first shelf, or before the last shelf,
 * which a placement never seeds; the result is the last shelf passed, none where even the first failed.
 * Nothing it does is booked: no schedule, no log, no day.
 */
class PlacementCheck(cards: List<Card>, target: LanguageInfo, private val source: LanguageInfo) {

    private val ladder = PlacementLadder(cards)
    private val byId = cards.associateBy { it.id }
    private val grader = CatalogAnswerGrader(AnswerNormalizer(target), cards)

    /** A check around [floor], the baseline's last placed shelf ([PlacementLadder.floor]), its draws from [seed]. */
    fun open(floor: String?, seed: Long): PlacementCheckState =
        entering(maxOf(ladder.shelfIndex(floor), 0), floor, step = 0, wordsAsked = 0, verdict = null, seed = seed)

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
        val wordsAsked = state.wordsAsked + 1
        val passed = knownCount >= needed
        if (!passed && knownCount + (size - asked) >= needed) {
            return state.copy(asked = asked, known = knownCount, probe = probe(state.sample[asked]), verdict = verdict, wordsAsked = wordsAsked)
        }
        val step = if (passed) 1 else -1
        val through = if (passed) ladder.shelves[state.shelf].area else ladder.shelves.getOrNull(state.shelf - 1)?.area
        val next = state.shelf + step
        val turned = state.step != 0 && step != state.step
        val outOfWords = wordsAsked >= MAX_WORDS
        // why: the last shelf is never placed, so passing it would claim what a placement cannot give.
        val edge = next < 0 || next >= ladder.shelves.size - 1
        if (turned || outOfWords || edge) {
            val capped = passed && outOfWords && !turned && !edge
            return state.copy(probe = null, verdict = verdict, throughArea = through, wordsAsked = wordsAsked, step = step, capped = capped)
        }
        return entering(next, through, step, wordsAsked, verdict, state.seed)
    }

    /** Where the check started or stands, in words — [PlacementLadder.wordsThrough]. */
    fun wordsThrough(state: PlacementCheckState): Int = ladder.wordsThrough(state.throughArea)

    private fun entering(
        index: Int,
        through: String?,
        step: Int,
        wordsAsked: Int,
        verdict: PlacementVerdict?,
        seed: Long,
    ): PlacementCheckState {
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
            wordsAsked = wordsAsked,
            step = step,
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

        /** Words a check asks before it stops at the next shelf decided, so nobody types fifty words. */
        const val MAX_WORDS: Int = 8
    }
}

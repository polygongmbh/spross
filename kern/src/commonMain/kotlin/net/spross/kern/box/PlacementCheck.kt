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

/** A word the check asked, whether the learner's first answer knew it, and when: what [BoxEngine.start] books as the review it was. */
data class PlacementAnswer(val cardId: String, val known: Boolean, val atEpochMillis: Long)

/**
 * Where a check stands: the shelf it is on, the word it asks, and the frontier it has reached.
 * [throughArea] is the last shelf passed — the baseline it started from until a shelf decides otherwise —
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
    /** Every first answer so far, across shelves, in the order given. */
    val answers: List<PlacementAnswer>,
    /** The last shelf's decision: 1 passed, -1 failed, 0 before the first. */
    val step: Int,
    /** The check stopped at [PlacementCheck.MAX_WORDS] before its range closed: the learner knows at least this much. */
    val capped: Boolean,
    internal val seed: Long,
    /** The highest shelf passed, -1 before any. */
    internal val highestPassed: Int,
    /** The lowest shelf failed, or the last shelf, which no placement covers. */
    internal val lowestFailed: Int,
    /** How far the next shelf lies above a pass while no shelf has failed. */
    internal val stride: Int,
) {
    val finished: Boolean get() = probe == null
}

/**
 * A short check that refines the learner's own level by searching the ladder from it:
 * the meaning on screen, the target typed back, graded as a produce turn grades it ([CatalogAnswerGrader]) —
 * typos, `accepts` and merged prompts alike — and "don't know" an honest miss.
 * No self-grade: learners misjudge what they know, so the chosen level is the baseline and the answers move it.
 *
 * The range runs from nothing known to the shelf before the last, which a placement never covers.
 * The first shelf asked is the baseline's last placed shelf, the learner's own estimate.
 * While shelves pass and none has failed, the next lies [FIRST_STRIDE] above and the stride doubles,
 * careful near the estimate yet able to reach the top;
 * once a shelf fails, or a stride would reach the shelf before the last,
 * each next shelf is the middle of what is still open, halving the range —
 * an exponential search, as an adaptive test narrows a bound.
 * Two words a shelf, drawn at random: two known pass it, two missed fail it, one of each asks a third.
 * A shelf of fewer words is decided by the words it has.
 * The check stops once the range closes, or before a shelf whose words would pass [MAX_WORDS];
 * the result is the highest shelf passed, none where none was.
 * It keeps every first answer ([PlacementCheckState.answers]) for the placement to book as the review it was ([BoxEngine.start]).
 */
class PlacementCheck(cards: List<Card>, target: LanguageInfo, private val source: LanguageInfo) {

    private val ladder = PlacementLadder(cards, groups = emptyList())
    private val byId = cards.associateBy { it.id }
    private val grader = CatalogAnswerGrader(AnswerNormalizer(target), cards)

    /** A check around [floor], the baseline's last placed shelf ([PlacementLadder.floor]), its draws from [seed]. */
    fun open(floor: String?, seed: Long): PlacementCheckState =
        entering(
            maxOf(ladder.shelfIndex(floor), 0), floor, step = 0, wordsAsked = 0, answers = emptyList(), verdict = null, seed = seed,
            highestPassed = -1, lowestFailed = ladder.shelves.size - 1, stride = FIRST_STRIDE,
        )

    /** The learner's typed [text] for the word on screen at [nowEpochMillis]; blank is "don't know". */
    fun answer(state: PlacementCheckState, text: String, nowEpochMillis: Long): PlacementCheckState {
        val probe = state.probe ?: return state
        val card = byId.getValue(probe.cardId)
        val known = text.isNotBlank() && knows(text.trim(), card)
        val verdict = PlacementVerdict(card.id, known, articledForm(card.target.grammar["article"], card.target.text))
        val asked = state.asked + 1
        val knownCount = state.known + if (known) 1 else 0
        val size = state.sample.size
        val needed = minOf(PASS, size)
        val wordsAsked = state.wordsAsked + 1
        val answers = state.answers + PlacementAnswer(card.id, known, nowEpochMillis)
        val passed = knownCount >= needed
        if (!passed && knownCount + (size - asked) >= needed) {
            return state.copy(
                asked = asked, known = knownCount, probe = probe(state.sample[asked]), verdict = verdict, wordsAsked = wordsAsked, answers = answers,
            )
        }
        val step = if (passed) 1 else -1
        val highestPassed = if (passed) state.shelf else state.highestPassed
        val lowestFailed = if (passed) state.lowestFailed else state.shelf
        val through = ladder.shelves.getOrNull(highestPassed)?.area
        val closed = lowestFailed - highestPassed <= 1
        if (closed || wordsAsked + MAX_ASKED > MAX_WORDS) {
            return state.copy(
                probe = null, verdict = verdict, throughArea = through, wordsAsked = wordsAsked, answers = answers, step = step, capped = !closed,
            )
        }
        val climbing = passed && lowestFailed == ladder.shelves.size - 1 && state.shelf + state.stride < lowestFailed - 1
        val next = if (climbing) state.shelf + state.stride else highestPassed + (lowestFailed - highestPassed) / 2
        val stride = if (climbing) state.stride * 2 else state.stride
        return entering(next, through, step, wordsAsked, answers, verdict, state.seed, highestPassed, lowestFailed, stride)
    }

    /** Where the check started or stands, in words — [PlacementLadder.wordsThrough]. */
    fun wordsThrough(state: PlacementCheckState): Int = ladder.wordsThrough(state.throughArea)

    /**
     * Expected words left before [state] closes, for the session progress bar:
     * an estimate, since the search adapts to each answer.
     */
    fun remainingWords(state: PlacementCheckState): Int {
        if (state.finished) return 0
        val onShelf = if (state.asked < PASS) {
            minOf(PASS - state.asked, state.sample.size - state.asked)
        } else {
            (state.sample.size - state.asked).coerceAtLeast(1)
        }
        val ifFail = bisectionShelves(state.shelf - state.highestPassed)
        val top = ladder.shelves.size - 1
        val canClimb = state.lowestFailed == top && state.shelf + state.stride < top - 1
        val ifPass = if (canClimb) 1 + bisectionShelves(state.stride) else bisectionShelves(state.lowestFailed - state.shelf)
        val expected = onShelf + maxOf(ifFail, ifPass) * PASS
        return expected.coerceIn(1, (MAX_WORDS - state.wordsAsked).coerceAtLeast(1))
    }

    private fun bisectionShelves(span: Int): Int {
        var width = span
        var steps = 0
        while (width > 1) {
            width = (width + 1) / 2
            steps += 1
        }
        return steps
    }

    private fun entering(
        index: Int,
        through: String?,
        step: Int,
        wordsAsked: Int,
        answers: List<PlacementAnswer>,
        verdict: PlacementVerdict?,
        seed: Long,
        highestPassed: Int,
        lowestFailed: Int,
        stride: Int,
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
            answers = answers,
            step = step,
            capped = false,
            seed = seed,
            highestPassed = highestPassed,
            lowestFailed = lowestFailed,
            stride = stride,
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

        /** Shelves a check first climbs above a pass. */
        const val FIRST_STRIDE: Int = 2

        /**
         * Words a check asks at most: nine shelves of three,
         * the most a search of the catalog's 54 shelves takes from any level's baseline (`PlacementCheckRealCatalogTest`).
         */
        const val MAX_WORDS: Int = 27
    }
}

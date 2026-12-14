package net.spross.kern.session

import kotlin.random.Random
import net.spross.kern.box.BoxState
import net.spross.kern.design.ChoiceVerdict
import net.spross.kern.design.Mark
import net.spross.kern.model.Language
import net.spross.kern.model.Rating

/** Which column of a board a face stands in: the target words, or their meanings. */
enum class PairsSide { Word, Meaning }

/** One face on a board: half of [cardId]'s pair, in [lang]. */
data class PairsFace(val cardId: String, val side: PairsSide, val text: String, val lang: Language)

/**
 * A matching-pairs board standing in for several cards' turns of a round ([SessionStep.Board]):
 * each card's target word in one column and its meaning in the other, each column in its own order,
 * matched by tapping a face and then its partner across.
 *
 * Every card is graded once, when the board is cleared ([ratings]):
 * held as the cue of a wrong pick (the first of two taps that did not match) → Again;
 * picked wrongly as another card's partner, or matched clean only after a [stalled] wait → Hard;
 * matched clean at the board's pace → Good. Never Easy: a board has no clock of its own per card, its scanning time is shared.
 *
 * A stall is the signal of a word the learner did not know: the pairs known on sight go first,
 * and the ones left for last are found by ruling the others out, so the wait before such a match runs long.
 */
data class PairsBoard(
    /** The cards on the board, in the round's order. */
    val cardIds: List<String>,
    val words: List<PairsFace>,
    val meanings: List<PairsFace>,
    /** The face tapped first, waiting for its partner; null between pairs. */
    val selected: PairsFace? = null,
    val matched: Set<String> = emptySet(),
    /** Cards held as the cue of a wrong pick. */
    val cued: Set<String> = emptySet(),
    /** Cards whose face was picked as another card's partner. */
    val mispicked: Set<String> = emptySet(),
    /** The two faces of the last wrong pick, until the next tap — what the board marks wrong and a screen reader hears. */
    val missed: List<PairsFace> = emptyList(),
    /** When the board was dealt, or its last pair was found: where the next wait starts. */
    val paceFrom: Long = 0,
    /** How long each matched card's pair took to find, from the board's deal or the pair before. */
    val waits: Map<String, Long> = emptyMap(),
) {
    /** Every pair is matched: the board waits on its beat (or, under a screen reader, its Next) to book. */
    val cleared: Boolean get() = matched.size == cardIds.size

    /**
     * Cards whose pair took far longer to find than the board's pace: [STALL_FACTOR] times the median wait, at least [STALL_FLOOR_MS].
     * The first pair found is exempt, its wait is the board being read, and with too few pairs left there is no pace to judge by.
     */
    val stalled: Set<String>
        get() {
            val later = waits.entries.drop(1)
            if (later.size < MIN_WAITS) return emptySet()
            val median = later.map { it.value }.sorted()[later.size / 2]
            val line = maxOf(STALL_FLOOR_MS, (STALL_FACTOR * median).toLong())
            return later.filter { it.value > line }.map { it.key }.toSet()
        }

    /** Each card's rating, in [cardIds] order; what the round books once the board is [cleared]. */
    val ratings: List<Rating>
        get() {
            val stalled = stalled
            return cardIds.map {
                when (it) {
                    in cued -> Rating.Again
                    in mispicked, in stalled -> Rating.Hard
                    else -> Rating.Good
                }
            }
        }

    /** What a face shows: matched (its pair found), selected (waiting on its partner), or wrong (half of the last miss). */
    fun state(face: PairsFace): PairsFaceState = when {
        face.cardId in matched -> PairsFaceState.Matched
        face == selected -> PairsFaceState.Selected
        face in missed -> PairsFaceState.Missed
        else -> PairsFaceState.Open
    }

    private companion object {
        const val STALL_FACTOR = 2.5
        const val STALL_FLOOR_MS = 5_000L
        const val MIN_WAITS = 3
    }
}

/** How one face stands, with the verdict skin the choice tiles wear ([net.spross.kern.design.ChoiceTile]). */
enum class PairsFaceState {
    Open, Selected, Missed, Matched;

    /** What a screen reader hears after the face's text; null for a face with nothing to report. */
    val verdict: ChoiceVerdict?
        get() = when (this) {
            Matched -> ChoiceVerdict.Correct
            Missed -> ChoiceVerdict.Wrong
            Open, Selected -> null
        }

    /** The mark the face wears in its corner; null for a face with nothing to report. */
    val mark: Mark?
        get() = when (this) {
            Matched -> Mark.Right
            Missed -> Mark.Wrong
            Open, Selected -> null
        }
}

/** What the learner does to a board. */
sealed class PairsIntent {
    data class Tap(val face: PairsFace) : PairsIntent()

    /** The beat armed on the last match elapsed, or its Next was tapped where no beat runs. */
    data object Done : PairsIntent()
}

/** What a reduction asks the platform to do. */
sealed class PairsEffect {
    data class Cued(val cue: Cue) : PairsEffect()

    /** Terminal: book [ratings], one per card in [PairsBoard.cardIds] order ([SessionIntent.AnswerBoard]). */
    data class Answer(val ratings: List<Rating>) : PairsEffect()
}

data class PairsReduction(val board: PairsBoard, val effects: List<PairsEffect>)

/** Dealing and playing a [PairsBoard]; when a board appears and with which cards is [PairsPlacement]'s. */
object PairsBoards {

    /** The board for [cardIds], dealt at [nowEpochMillis]: target words and meanings, each column shuffled by its own draw of [seed]. */
    fun deal(box: BoxState, cardIds: List<String>, seed: Long, nowEpochMillis: Long): PairsBoard {
        val cards = cardIds.mapNotNull { box.cards[it] }
        val random = Random(seed)
        return PairsBoard(
            cardIds = cards.map { it.id },
            words = cards.map { PairsFace(it.id, PairsSide.Word, it.target.text, it.target.lang) }.shuffled(random),
            meanings = cards.map { PairsFace(it.id, PairsSide.Meaning, it.source.text, it.source.lang) }.shuffled(random),
            paceFrom = nowEpochMillis,
        )
    }

    fun reduce(board: PairsBoard, intent: PairsIntent, nowEpochMillis: Long): PairsReduction = when (intent) {
        is PairsIntent.Tap -> tap(board, intent.face, nowEpochMillis)
        PairsIntent.Done -> if (board.cleared) PairsReduction(board, listOf(PairsEffect.Answer(board.ratings))) else unchanged(board)
    }

    private fun tap(board: PairsBoard, face: PairsFace, nowEpochMillis: Long): PairsReduction {
        if (face.cardId in board.matched || board.cleared) return unchanged(board)
        val held = board.selected
        // A first tap, or a change of mind in the same column, only (re)selects; tapping it again lets go.
        if (held == null || held.side == face.side) {
            return PairsReduction(board.copy(selected = face.takeIf { it != held }, missed = emptyList()), emptyList())
        }
        if (held.cardId == face.cardId) {
            val matched = board.copy(
                selected = null,
                matched = board.matched + face.cardId,
                missed = emptyList(),
                paceFrom = nowEpochMillis,
                waits = board.waits + (face.cardId to nowEpochMillis - board.paceFrom),
            )
            val cues = listOf(PairsEffect.Cued(Cue.Tone(ToneKind.Correct)))
            // why: the cleared board stands for a beat so the last match is seen before the round moves on.
            val beat = if (matched.cleared) listOf(PairsEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Explicit))) else emptyList()
            return PairsReduction(matched, cues + beat)
        }
        return PairsReduction(
            board.copy(
                selected = null,
                cued = board.cued + held.cardId,
                mispicked = board.mispicked + face.cardId,
                missed = listOf(held, face),
            ),
            listOf(PairsEffect.Cued(Cue.Tone(ToneKind.Wrong))),
        )
    }

    private fun unchanged(board: PairsBoard) = PairsReduction(board, emptyList())
}

package net.spross.kern.session

import net.spross.kern.box.BoxState
import net.spross.kern.box.Statistics
import net.spross.kern.model.Rating
import net.spross.kern.model.caseFolded

/**
 * When a matching-pairs board stands in the round, and which cards it holds (owner ruling 2026-12).
 *
 * A board takes the place of the next turn and pulls up to [MAX_PAIRS] − 1 more words forward from the next [WINDOW] of the plan,
 * so nothing joins or leaves the round — only the order inside the board is no longer the plan's.
 * It draws a MIX: struggling words (an Again among their last answers), words still being learned, and settled ones, taken in turn,
 * because telling a struggling word apart from its company is what solidifies it.
 * Only words answered twice stand on a board — a first sight has nothing to recognize,
 * and the second answer is the production every word opens on — and only words whose two faces fit a cell.
 */
object PairsPlacement {
    const val MIN_PAIRS: Int = 4
    const val MAX_PAIRS: Int = 6

    /** How far ahead in the plan a board may reach for its words. */
    const val WINDOW: Int = 12

    /** Answers before the first board of a run, and between one board and the next. */
    const val FIRST_AFTER: Int = 6
    const val SPACING: Int = 12

    /** Letters a face may hold and still read in a cell of a two-column board. */
    const val MAX_FACE_CHARS: Int = 24

    /** How many of a word's latest answers an Again counts as recent in. */
    private const val RECENT: Int = 3

    /** The cards of the board that stands next, or null where the next step is a card. */
    fun board(state: SessionRunState): List<String>? {
        if (state.answered < state.boardDueAt) return null
        val window = state.queue.take(WINDOW)
        val head = window.firstOrNull() ?: return null
        val eligible = distinctFaces(window.filter { eligible(state.box, it) }, state.box)
        if (head !in eligible || eligible.size < MIN_PAIRS) return null
        return mix(state.box, eligible).take(MAX_PAIRS)
    }

    private fun eligible(box: BoxState, cardId: String): Boolean {
        val card = box.cards[cardId] ?: return false
        val sched = box.scheduling[cardId] ?: return false
        return sched.reviewCount >= 2 &&
            card.target.text.length <= MAX_FACE_CHARS && card.source.text.length <= MAX_FACE_CHARS
    }

    /** Two cards that print the same word or the same meaning would make one match two ways; the later one stays a turn. */
    private fun distinctFaces(ids: List<String>, box: BoxState): List<String> {
        val words = mutableSetOf<String>()
        val meanings = mutableSetOf<String>()
        return ids.filter {
            val card = box.cards.getValue(it)
            words.add(caseFolded(card.target.text)) && meanings.add(caseFolded(card.source.text))
        }
    }

    /** Struggling, learning and settled words taken in turn, each group in plan order, the head card first. */
    private fun mix(box: BoxState, ids: List<String>): List<String> {
        val head = ids.first()
        val groups = ids.drop(1).groupBy { group(box, it) }
        val lanes = Group.entries.map { groups[it].orEmpty().toMutableList() }
        val mixed = mutableListOf(head)
        while (lanes.any { it.isNotEmpty() }) {
            for (lane in lanes) if (lane.isNotEmpty()) mixed += lane.removeAt(0)
        }
        return mixed
    }

    private enum class Group { Struggling, Learning, Settled }

    private fun group(box: BoxState, cardId: String): Group {
        val sched = box.scheduling.getValue(cardId)
        return when {
            sched.log.takeLast(RECENT).any { it.rating == Rating.Again } -> Group.Struggling
            Statistics.hasSettled(sched) -> Group.Settled
            else -> Group.Learning
        }
    }
}

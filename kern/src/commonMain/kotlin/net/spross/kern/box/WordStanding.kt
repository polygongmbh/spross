package net.spross.kern.box

import net.spross.kern.model.CardScheduling
import net.spross.kern.model.Rating

/**
 * Where a met word stands when it is drawn into company (the pairs board, the memory game):
 * struggling (an Again among its last [RECENT] answers), still being learned, or settled.
 * A mix of the three is what lets a struggling word be told apart from words the learner holds.
 */
internal enum class WordStanding {
    Struggling, Learning, Settled;

    companion object {
        /** How many of a word's latest answers an Again counts as recent in. */
        private const val RECENT: Int = 3

        fun of(sched: CardScheduling): WordStanding = when {
            sched.log.takeLast(RECENT).any { it.rating == Rating.Again } -> Struggling
            Statistics.hasSettled(sched) -> Settled
            else -> Learning
        }

        /** [ids] taken one from each standing in turn, each standing in the order given. */
        fun interleaved(box: BoxState, ids: List<String>): List<String> {
            val groups = ids.groupBy { of(box.scheduling.getValue(it)) }
            val lanes = entries.map { groups[it].orEmpty().toMutableList() }
            val mixed = mutableListOf<String>()
            while (lanes.any { it.isNotEmpty() }) {
                for (lane in lanes) if (lane.isNotEmpty()) mixed += lane.removeAt(0)
            }
            return mixed
        }
    }
}

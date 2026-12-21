package net.spross.kern.box

import net.spross.kern.model.CardScheduling

/**
 * Where a met word stands when it is drawn into company (the pairs board, the memory game), read off its FSRS memory:
 * struggling ([Statistics.isStruggling]), settled, or still being learned.
 * A mix of the three is what lets a struggling word be told apart from words the learner holds.
 */
internal enum class WordStanding {
    Struggling, Learning, Settled;

    companion object {
        fun of(sched: CardScheduling): WordStanding = when {
            Statistics.isStruggling(sched) -> Struggling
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

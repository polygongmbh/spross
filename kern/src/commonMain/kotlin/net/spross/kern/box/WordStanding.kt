package net.spross.kern.box

import net.spross.kern.model.CardScheduling

/**
 * Where a met word stands when it is drawn into company (the pairs board, the memory game), read off its FSRS memory:
 * struggling where its difficulty says the word itself is hard for the learner ([STRUGGLING_DIFFICULTY]), else settled or still being learned.
 * A mix of the three is what lets a struggling word be told apart from words the learner holds.
 */
internal enum class WordStanding {
    Struggling, Learning, Settled;

    companion object {
        /** FSRS difficulty (1–10) from which a word counts as struggling: well above where a first Good leaves it, reached through Agains. */
        const val STRUGGLING_DIFFICULTY: Double = 7.0

        fun of(sched: CardScheduling): WordStanding = when {
            (sched.memory?.difficulty ?: 0.0) >= STRUGGLING_DIFFICULTY -> Struggling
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

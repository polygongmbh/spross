package net.spross.kern.memory

import net.spross.kern.box.BoxState
import net.spross.kern.catalog.Catalog
import net.spross.kern.trainer.Drill
import net.spross.kern.trainer.DrillBookings
import net.spross.kern.trainer.DrillLadders

/**
 * The one step offered where a memory board or a drill run ends, so each leads to the other at the learner's level.
 * It is an offer beside the usual buttons: nothing waits for it.
 */
sealed class NextStep {
    /** On to [drill], where reaching [sprosse] adds [opens] pairs to the board's topic; 0 where the board already deals them. */
    data class Practice(val drill: Drill, val sprosse: Int, val opens: Int) : NextStep()

    /** On to a board of [topic], which the run just closed made [opens] pairs larger. */
    data class Play(val topic: MemoryTopic, val opens: Int) : NextStep()

    companion object {
        /**
         * After a board of [setup]: its topic's drill, where the hub offers it and its ladder has more to open;
         * null for the box's own words, which the day's round follows up, and for a board in other languages than the owner's.
         */
        fun afterBoard(pool: MemoryPool, setup: MemorySetup, offered: List<Drill>): Practice? {
            val topic = (setup.deck as? MemoryDeck.Topic)?.topic ?: return null
            val owners = setup.learned == pool.target && (!setup.translated || setup.translation == pool.source)
            if (!owners || topic.drill !in offered) return null
            return pool.topics.practice(topic, pool.ownCards)
        }

        /** After a run of [drill], asked before its [bookings] are filed in [store]: the first of its topics the run made larger. */
        fun afterRun(catalog: Catalog?, box: BoxState, store: DrillLadders.Store, drill: Drill, bookings: DrillBookings): Play? {
            if (bookings.lastRun == null) return null
            val topics = MemoryTopics(catalog, box, store)
            val filed = Filed(store, bookings)
            return MemoryTopic.entries.filter { it.drill == drill }.firstNotNullOfOrNull { topic ->
                val before = topics.open(topic, box.cards, topics.ownLevel(topic, store))
                val after = topics.open(topic, box.cards, topics.ownLevel(topic, filed))
                Play(topic, after - before).takeIf { it.opens > 0 }
            }
        }
    }

    /** [store] as it stands once [bookings] are filed. */
    private class Filed(private val store: DrillLadders.Store, private val bookings: DrillBookings) : DrillLadders.Store {
        override fun reached(key: String): Int = maxOf(store.reached(key), bookings.sprossen[key] ?: 0)
        override fun cleared(key: String): Set<Int> = store.cleared(key) + bookings.cleared[key].orEmpty()
    }
}

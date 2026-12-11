package net.spross.kern.store

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.box.Box
import net.spross.kern.model.JoinStamp

/** The store as a whole: writing one language back, and merging another copy in. */
class StoredBoxesTests {

    private val uk = StoreFixture.state()
    private val sw = Box.state(listOf(Box.word(1)))
        .let { Box.inject(it, Box.sched("w01", dueMillis = Box.day1, lastReviewMillis = Box.day1, logCount = 2)) }
        .let { it.copy(joinStamp = JoinStamp("de", "sw", "fixture")) }

    @Test
    fun writingALanguageBackLeavesTheOthersAlone() {
        val both = StoredBoxes.EMPTY.with(uk).with(sw)
        assertEquals(setOf("uk", "sw"), both.boxes.keys)
        assertEquals(uk.scheduling, both.boxes.getValue("uk").scheduling)
    }

    @Test
    fun mergingKeepsWhatEitherSideHolds() {
        val held = StoredBoxes.EMPTY.with(uk)
        val imported = StoredBoxes.EMPTY.with(sw)

        val merged = held.merging(imported)
        assertEquals(uk.scheduling, merged.boxes.getValue("uk").scheduling) // untouched
        assertEquals(sw.scheduling, merged.boxes.getValue("sw").scheduling) // arrived
    }
}

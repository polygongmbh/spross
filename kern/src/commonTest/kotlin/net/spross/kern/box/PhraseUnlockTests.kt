package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.Rating

/** A phrase unlocks once every word in it has grown. */
class PhraseUnlockTests {
    private val now = Box.day1

    @Test
    fun aPhraseUnlocksOnceAllItsComponentsHaveGrown() {
        var state = Box.state(
            listOf(
                Box.word(1), Box.word(2), Box.word(3),
                Box.phrase("p1", components = listOf("w01", "w02")),
            ),
        )

        val locked = Box.candidates(state)
        assertTrue(locked.unlockedPhrases.isEmpty())
        assertTrue("p1" !in locked.newCards)

        state = Box.answered(state, "w01", Rating.Easy, now)
        // One grown component is not enough — ALL must be.
        assertTrue(Box.candidates(state).unlockedPhrases.isEmpty())

        state = Box.answered(state, "w02", Rating.Easy, now)
        assertEquals(listOf("p1"), Box.candidates(state).unlockedPhrases)
    }
}

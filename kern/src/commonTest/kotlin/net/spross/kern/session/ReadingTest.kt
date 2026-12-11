package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals

/** What a turn says aloud, and in which language's voice. */
class ReadingTest {

    private val knife = TurnFixture.knife

    @Test
    fun recognitionSaysTheWordThenItsMeaning() {
        val asking = TurnFixture.recognize(knife)
        assertEquals(Saying("kisu", "sw"), asking.reading(null, hasTargetVoice = true).prompt)
        val revealed = TurnFixture.state(asking, TurnIntent.Reveal)
        assertEquals(Saying("Messer", "de"), revealed.reading(null, hasTargetVoice = true).answer)
    }

    /** A card asked by ear has nothing to ask with but the word said aloud. */
    @Test
    fun aCardAskedByEarSaysItsWord() {
        assertEquals(Saying("kisu", "sw"), TurnFixture.hear(knife).reading(null, hasTargetVoice = true).prompt)
    }
}

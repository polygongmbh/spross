package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the card shows: the side it asks with, and the answer once there is nothing left to withhold. */
class QuestionTests {

    private val knife = TurnFixture.knife

    @Test
    fun recognitionAsksWithTheTargetAndOpensOntoTheMeaning() {
        assertEquals("kisu", TurnFixture.recognize(knife).question.prompt.text)
        val revealed = TurnFixture.state(TurnFixture.recognize(knife), TurnIntent.Reveal).question
        assertTrue(revealed.opens)
        assertEquals("Messer", revealed.answer.text)
    }

    @Test
    fun productionAsksWithTheSourceAndOpensOnlyOnAMiss() {
        val asking = TurnFixture.produce(knife)
        assertEquals("Messer", asking.question.prompt.text)
        assertFalse(TurnFixture.state(asking, TurnIntent.Submit("kisu")).question.opens)
        assertTrue(TurnFixture.state(asking, TurnIntent.Submit("mbwa")).question.opens)
    }

    /** A learner who cannot listen can still read the word a card asks by ear. */
    @Test
    fun aCardAskedByEarShowsItsWordInWritingOnRequest() {
        val asking = TurnFixture.hear(knife)
        assertEquals(Question.Form.Sound, asking.question.prompt.form)
        assertEquals("kisu", TurnFixture.state(asking, TurnIntent.ShowPromptText).question.prompt.text)
    }
}

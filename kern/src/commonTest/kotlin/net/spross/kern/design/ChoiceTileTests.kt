package net.spross.kern.design

import kotlin.test.Test
import kotlin.test.assertEquals

class ChoiceTileTests {

    @Test
    fun aWrongPickIsAnnouncedAsWrongAndTheAnswerAsCorrect() {
        val verdicts = listOf("ч", "ш", "щ").map { ChoiceTile.of(it, answer = "ч", chosen = "ш").look.verdict }
        assertEquals(listOf(ChoiceVerdict.Correct, ChoiceVerdict.Wrong, null), verdicts)
    }
}

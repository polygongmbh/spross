package net.spross.kern.session

import net.spross.kern.model.Rating
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnswerPaceTests {

    private val options = 24 // four single-word options

    @Test
    fun `a wrong pick is Again however fast it came`() {
        assertEquals(Rating.Again, AnswerPace.chosen(correct = false, elapsedMs = 100, optionChars = options))
    }

    @Test
    fun `a right pick is Easy when fast, Good at a normal pace and Hard when far too slow`() {
        val easy = AnswerPace.easyMs(options)
        assertEquals(Rating.Easy, AnswerPace.chosen(correct = true, elapsedMs = easy / 2, optionChars = options))
        assertEquals(Rating.Good, AnswerPace.chosen(correct = true, elapsedMs = easy * 2, optionChars = options))
        assertEquals(Rating.Hard, AnswerPace.chosen(correct = true, elapsedMs = easy * 20, optionChars = options))
    }

    // Reading long options costs time before any can be picked, so the same clock grades them kinder.
    @Test
    fun `longer options give a longer window`() {
        val elapsed = AnswerPace.easyMs(options) * 3 / 2
        assertEquals(Rating.Good, AnswerPace.chosen(correct = true, elapsedMs = elapsed, optionChars = options))
        assertEquals(Rating.Easy, AnswerPace.chosen(correct = true, elapsedMs = elapsed, optionChars = options * 6))
    }

    @Test
    fun `a longer prompt holds its options back longer`() {
        assertTrue(AnswerPace.recallPauseMs(promptChars = 30) > AnswerPace.recallPauseMs(promptChars = 5))
    }

    // Finding the field and starting to type costs the same for any word, so a short one is Easy at a fluent pace too.
    @Test
    fun `a short typed word can be Easy`() {
        assertEquals(Rating.Easy, AnswerPace.typed(elapsedMs = 2_500, promptChars = 6, answerChars = 2))
        assertEquals(Rating.Good, AnswerPace.typed(elapsedMs = 10_000, promptChars = 6, answerChars = 2))
    }
}

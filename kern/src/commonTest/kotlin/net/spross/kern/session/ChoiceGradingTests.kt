package net.spross.kern.session

import net.spross.kern.model.Rating
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChoiceGradingTests {

    private val options = 24 // four single-word options

    @Test
    fun `a wrong pick is Again however fast it came`() {
        assertEquals(Rating.Again, ChoiceGrading.rating(correct = false, elapsedMs = 100, optionChars = options))
    }

    @Test
    fun `a right pick is Easy when fast, Good at a normal pace and Hard when far too slow`() {
        val window = ChoiceGrading.budgetMs(options)
        assertEquals(Rating.Easy, ChoiceGrading.rating(correct = true, elapsedMs = window / 4, optionChars = options))
        assertEquals(Rating.Good, ChoiceGrading.rating(correct = true, elapsedMs = window, optionChars = options))
        assertEquals(Rating.Hard, ChoiceGrading.rating(correct = true, elapsedMs = window * 10, optionChars = options))
    }

    // Reading long options costs time before any can be picked, so the same clock grades them kinder.
    @Test
    fun `longer options give a longer window`() {
        val elapsed = ChoiceGrading.budgetMs(options) * 3 / 4
        assertEquals(Rating.Good, ChoiceGrading.rating(correct = true, elapsedMs = elapsed, optionChars = options))
        assertEquals(Rating.Easy, ChoiceGrading.rating(correct = true, elapsedMs = elapsed, optionChars = options * 6))
    }

    @Test
    fun `a longer prompt holds its options back longer`() {
        assertTrue(ChoiceGrading.recallPauseMs(promptChars = 30) > ChoiceGrading.recallPauseMs(promptChars = 5))
    }
}

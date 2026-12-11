package net.spross.kern.session

import net.spross.kern.model.Rating
import net.spross.kern.session.SelfGrading.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals

class SelfGradingTests {

    private val word = 6 // a typical single-word prompt

    @Test
    fun `the learner's verdict is never overruled by the clock`() {
        // The whole point of keeping a button for each: a fast answer the learner
        // knows was shaky stays Hard, and a slow one they knew stays a pass.
        assertEquals(Rating.Hard, SelfGrading.rating(Verdict.Tough, 200L, word))
        assertEquals(Rating.Again, SelfGrading.rating(Verdict.Unknown, 200L, word))
    }

    @Test
    fun `only a word that came instantly earns Easy`() {
        val budget = SelfGrading.instantBudgetMs(word)
        assertEquals(Rating.Easy, SelfGrading.rating(Verdict.Knew, budget / 2, word))
        assertEquals(Rating.Good, SelfGrading.rating(Verdict.Knew, budget * 2, word))
    }

    @Test
    fun `an unmeasured recall never earns Easy`() {
        assertEquals(Rating.Good, SelfGrading.rating(Verdict.Knew, 0, word))
    }
}

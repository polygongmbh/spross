package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.CardPhase

/** One tree per area: which word stands in which stage, and what a round may claim. */
class AreaGrowthTests {
    private val now = Box.day1
    private val future = Box.plusDays(now, 5.0)

    private fun trees(state: BoxState) = growthByArea(state, BoxEngine.growth(state, now, Box.TZ))

    private fun tree(
        fresh: Int = 0, growing: Int = 0, settled: Int = 0, matured: Int = 0, queued: Int = 0,
    ) = AreaGrowth("a", StageCounts(fresh, growing, 0, settled, matured), queued, false, emptyList())

    @Test
    fun anAreaCountsTheWordsItHasMetApartFromThoseQueued() {
        var state = Box.state((1..4).map { Box.word(it) } + Box.word(8, area = "other"))
        state = BoxEngine.queue(state, listOf("w01"), now)
        state = Box.inject(state, Box.sched("w02", phase = CardPhase.Learning, stability = 0.5, dueMillis = future, lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w03", stability = SETTLED_STABILITY, dueMillis = future, lastReviewMillis = now))

        val area = trees(state).getValue("area1")
        assertEquals(1, area.queued)
        assertEquals(2, area.met)
        assertTrue(trees(state).getValue("other").isBare, "an area never opened")
    }

    private val worked = tree(fresh = 2, growing = 4, settled = 1)

    private fun claim(before: AreaGrowth, after: AreaGrowth, strained: Boolean = false) =
        growthHeadline(TreeTransition(before, after), restSuggested = strained, introduced = 1, settled = 0, reviewed = 3, streakDays = 2)?.claim

    /** The headline never claims growth the round did not bring, nor on a day the learner should rest. */
    @Test
    fun aRoundClaimsOnlyTheGrowthItBrought() {
        assertEquals(GrowthClaim.Settled, claim(worked, tree(fresh = 2, growing = 3, settled = 2)))
        assertEquals(GrowthClaim.Held, claim(worked, worked))
        assertEquals(GrowthClaim.Unclaimed, claim(worked, tree(fresh = 2, growing = 4, settled = 3), strained = true))
    }
}

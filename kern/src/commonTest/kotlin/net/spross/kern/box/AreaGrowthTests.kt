package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.CardPhase

/** One tree per area: which word stands in which stage, and what a round moved. */
class AreaGrowthTests {
    private val now = Box.day1
    private val future = Box.plusDays(now, 5.0)

    private fun trees(state: BoxState) = growthByArea(state, BoxEngine.growth(state, now, Box.TZ))

    private fun tree(
        fresh: Int = 0, growing: Int = 0, settled: Int = 0, matured: Int = 0, queued: Int = 0,
    ) = AreaGrowth("a", StageCounts(fresh, growing, 0, settled, matured), queued, false, emptyList())

    @Test
    fun anAreaCountsTheWordsItHasMetApartFromThoseQueued() {
        var state = Box.state((1..7).map { Box.word(it) } + Box.word(8, area = "other"))
        state = BoxEngine.queue(state, listOf("w01"))
        state = Box.inject(state, Box.sched("w02", phase = CardPhase.Learning, stability = 0.5, dueMillis = future, lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w03", stability = 9.0, dueMillis = future, lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w04", stability = SETTLED_STABILITY, dueMillis = future, lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w05", stability = MATURED_STABILITY, dueMillis = future, lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w06", phase = CardPhase.Relearning, stability = 4.0, dueMillis = future, lastReviewMillis = now))

        val area = trees(state).getValue("area1")
        assertEquals(1, area.queued)
        assertEquals(4, area.met)
        assertEquals(area.strengths.sortedDescending(), area.strengths, "most-grown first")
        assertTrue(area.answeredToday)
        assertTrue(trees(state).getValue("other").isBare, "an area never opened")
    }

    @Test
    fun aRoundThatAddsWordsChangesOnlyTheNewRanks() {
        val move = TreeTransition(tree(fresh = 2, growing = 3), tree(fresh = 4, growing = 3))
        assertEquals(5, move.standingCount)
        assertEquals(listOf(5, 6), move.changedRanks)
    }

    @Test
    fun aWordMaturingChangesInPlaceAndTheRanksAroundItStandStill() {
        val move = TreeTransition(tree(growing = 3, settled = 1), tree(growing = 2, settled = 2))
        assertTrue(1 in move.changedRanks)
        assertTrue(0 !in move.changedRanks && 2 !in move.changedRanks)
    }

    @Test
    fun aLapseTakesNothingOffInFrontOfTheLearner() {
        val move = TreeTransition(tree(growing = 4), tree(growing = 3))
        assertEquals(emptyList(), move.changedRanks)
    }

    @Test
    fun theRoundsAreaIsTheOneItAnsweredMostTiesToTheFirstInOrder() {
        val before = Box.state(listOf(Box.word(1, area = "x"), Box.word(2, area = "y"), Box.word(3, area = "y")))
        var after = before
        for (id in listOf("w01", "w02", "w03")) {
            after = Box.inject(after, Box.sched(id, phase = CardPhase.Learning, stability = 0.5, dueMillis = future, lastReviewMillis = now))
        }
        fun grown(ids: List<String>, order: List<String>) = grownArea(before, after, ids, order, now, Box.TZ)

        val most = grown(listOf("w01", "w02", "w03"), listOf("x", "y"))
        assertEquals("y", most?.after?.area)
        assertEquals(2, most?.after?.met)
        val tie = grown(listOf("w02", "w01"), listOf("y", "x"))
        assertEquals("y", tie?.after?.area)
        assertTrue(tie!!.before.isBare, "an area the round opened stands on bare ground before")
        assertNull(grown(emptyList(), listOf("x", "y")))
    }

    private val worked = tree(fresh = 2, growing = 4, settled = 1)

    private fun headline(before: AreaGrowth, after: AreaGrowth, strained: Boolean = false, streakDays: Int = 2) =
        growthHeadline(TreeTransition(before, after), restSuggested = strained, introduced = 1, settled = 0, reviewed = 3, streakDays = streakDays)

    @Test
    fun aRoundInAnUntouchedAreaClaimsItOpenedIt() {
        assertEquals(GrowthClaim.Opened, headline(tree(), worked)?.claim)
    }

    @Test
    fun aWordSettlingIsClaimedAsSettled() {
        assertEquals(GrowthClaim.Settled, headline(worked, tree(fresh = 2, growing = 3, settled = 2))?.claim)
    }

    @Test
    fun newWordsMetAreClaimedAsMet() {
        assertEquals(GrowthClaim.Met, headline(worked, tree(fresh = 4, growing = 4, settled = 1))?.claim)
    }

    @Test
    fun wordsTakingHoldAreClaimedAsGrowth() {
        assertEquals(GrowthClaim.Grew, headline(worked, tree(fresh = 1, growing = 6, settled = 1))?.claim)
    }

    @Test
    fun aRoundThatOnlyReviewedNeverClaimsGrowth() {
        assertEquals(GrowthClaim.Held, headline(worked, worked)?.claim)
    }

    @Test
    fun aStrainedDayClaimsNothingEvenWhenWordsSettled() {
        assertEquals(GrowthClaim.Unclaimed, headline(worked, tree(fresh = 2, growing = 4, settled = 3), strained = true)?.claim)
    }

    @Test
    fun anAreaWithNothingInItHasNoHeadline() {
        assertNull(headline(tree(), tree()))
    }

    @Test
    fun aSteadyHabitReadsMoreThanOneLine() {
        val move = tree(fresh = 1) to tree(fresh = 3)
        val lines = (1..12).map { day -> headline(move.first, move.second, streakDays = day)!!.line(3) }
        assertTrue(lines.toSet().size > 1)
    }

    @Test
    fun aRoundThatOnlyHeldNeverReadsTheLineSayingTheWordsGrew() {
        assertTrue((0..20).none { GrowthHeadline(GrowthClaim.Held, it).line(3) == 0 })
        assertTrue((0..20).any { GrowthHeadline(GrowthClaim.Grew, it).line(3) == 0 })
    }
}

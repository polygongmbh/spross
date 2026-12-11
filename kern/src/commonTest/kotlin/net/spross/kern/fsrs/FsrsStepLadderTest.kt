package net.spross.kern.fsrs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.CardPhase
import net.spross.kern.model.Rating

/**
 * This port's OWN (re)learning-step machine — one ladder shared by Learning and
 * Relearning (see [FsrsScheduler]'s KDoc). Again is the only rating that stays on the
 * ladder; every other rating graduates from wherever it sits.
 * The memory-state numbers upstream pins are [FsrsGoldenVectorTest]'s.
 */
class FsrsStepLadderTest {

    private fun scheduler(steps: List<Long>) = FsrsScheduler(FsrsParameters(stepsSeconds = steps))

    private fun learning(scheduler: FsrsScheduler, step: Int, rating: Rating): SchedulerOutcome {
        val memory = scheduler.algorithm.nextMemory(null, 0.0, Rating.Good)
        return scheduler.review(SchedulerState(CardPhase.Learning, step, memory), 0.0, rating)
    }

    // A new word's first Again lands on the first step; further Agains climb and hold
    // at the last; any other rating graduates.
    @Test
    fun againClimbsTheLadderAndEveryOtherRatingGraduates() {
        val s = scheduler(listOf(600L, 1200L))

        val firstFail = s.review(SchedulerState(), 0.0, Rating.Again)
        assertEquals(0, firstFail.stepIndex)
        assertEquals(600L, firstFail.intervalSeconds)

        assertEquals(1200L, learning(s, 0, Rating.Again).intervalSeconds)
        assertEquals(1, learning(s, 1, Rating.Again).stepIndex)

        val passed = learning(s, 1, Rating.Hard)
        assertEquals(CardPhase.Review, passed.phase)
        assertTrue(passed.intervalDays >= 1)
    }

    // A card left past the end of a ladder that has since shrunk lands on its last
    // entry instead of indexing out of bounds.
    @Test
    fun pastEndStepCoercesToTheLastEntryOnAgain() {
        val again = learning(scheduler(listOf(60L)), 5, Rating.Again)
        assertEquals(0, again.stepIndex)
        assertEquals(60L, again.intervalSeconds)
    }

    // A word forgotten after a long run of recalls re-enters the ladder, then regrows
    // from a short interval rather than picking up where the run left off.
    @Test
    fun aLapseAfterALongRunReentersTheLadderAndRegrowsFromAShortInterval() {
        val scheduler = FsrsScheduler()
        var state = SchedulerState()
        var elapsedDays = 0.0
        fun answer(rating: Rating): SchedulerOutcome =
            scheduler.review(state, elapsedDays, rating).also {
                state = SchedulerState(it.phase, it.stepIndex, it.memory)
                elapsedDays = it.intervalSeconds / 86_400.0
            }

        val longRun = (1..5).map { answer(Rating.Good) }.last()
        val lapse = answer(Rating.Again)
        assertEquals(CardPhase.Relearning, lapse.phase)

        val regraduated = answer(Rating.Good)
        val regrown = answer(Rating.Good)
        assertEquals(CardPhase.Review, regraduated.phase)
        assertTrue(regraduated.intervalDays < longRun.intervalDays / 10)
        assertTrue(regrown.intervalDays > regraduated.intervalDays)
    }
}

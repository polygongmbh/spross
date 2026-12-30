package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.model.CardPhase

/** The growth ladder: which stage a card stands on. */
class GrowthStageTests {
    private val now = Box.day1
    private val future = Box.plusDays(now, 5.0)

    private fun stages(state: BoxState): Map<String, GrowthStage> =
        BoxEngine.growth(state, now, Box.TZ).associate { it.cardId to it.stage }

    @Test
    fun everyStageIsReachable() {
        var state = Box.state((1..7).map { Box.word(it) })
        state = BoxEngine.queue(state, listOf("w02"), Box.day1)
        state = Box.inject(
            state,
            Box.sched("w03", phase = CardPhase.Learning, stability = 0.5, dueMillis = future, lastReviewMillis = now),
        )
        state = Box.inject(state, Box.sched("w04", stability = GROWING_STABILITY + 1, dueMillis = future, lastReviewMillis = now))
        state = Box.inject(state, Box.sched("w05", stability = 99.0, dueMillis = future, lastReviewMillis = now))
        state = Box.inject(
            state,
            Box.sched("w06", phase = CardPhase.Relearning, stability = 0.5, dueMillis = future, lastReviewMillis = now),
        )
        state = Box.inject(state, Box.sched("w07", stability = 99.0, dueMillis = future, lastReviewMillis = now, suspended = true))

        assertEquals(
            mapOf(
                "w01" to GrowthStage.Unscheduled,
                "w02" to GrowthStage.Queued,
                "w03" to GrowthStage.Fresh,
                "w04" to GrowthStage.Growing,
                "w05" to GrowthStage.Settled,
                "w06" to GrowthStage.Lapsed,
                "w07" to GrowthStage.Suspended,
            ),
            stages(state),
        )
    }
}

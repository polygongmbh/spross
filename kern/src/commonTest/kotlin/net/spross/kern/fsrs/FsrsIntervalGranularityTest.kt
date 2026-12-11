package net.spross.kern.fsrs

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.model.CardPhase
import net.spross.kern.model.MemoryState
import net.spross.kern.model.Rating

/** The graduated interval the product schedules continuously, in seconds. */
class FsrsIntervalGranularityTest {

    // A word with a huge stability still comes back within the cap.
    @Test
    fun maximumIntervalCapsTheQuantizedSeconds() {
        val capped = FsrsParameters(intervalGranularitySeconds = 1L, maximumIntervalDays = 365)
        val outcome = FsrsScheduler(capped).review(
            SchedulerState(CardPhase.Review, null, MemoryState(stability = 4000.0, difficulty = 5.0)),
            400.0,
            Rating.Good,
        )
        assertEquals(365 * 86_400L, outcome.intervalSeconds)
    }
}

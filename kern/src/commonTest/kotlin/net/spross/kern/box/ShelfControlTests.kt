package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals

class ShelfControlTests {

    private val settled = AreaStatistics(name = "kitchen", total = 4, stages = StageCounts(settled = 4))

    @Test
    fun aShelfOffersToQueueWhatIsLeftAndToUnqueueABatch() {
        assertEquals(ShelfControl.Queue, ShelfControl.of(ShelfCounts(queueable = 2, queued = 9), settled))
        assertEquals(ShelfControl.Unqueue, ShelfControl.of(ShelfCounts(queueable = 0, queued = 5), settled))
    }
}

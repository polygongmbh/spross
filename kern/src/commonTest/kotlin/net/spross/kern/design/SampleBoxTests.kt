package net.spross.kern.design

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.GrowthStage

class SampleBoxTests {

    // A grown box reads as one: its oldest words settled, its newest still fresh, the rest unopened.
    @Test
    fun aGrownBoxSpansTheLadder() {
        val state = Box.state(List(40) { Box.word(it + 1) })
        val grown = SampleBox.grown(state, age = 0.5, nowEpochMillis = Box.day1)
        val stages = BoxEngine.growth(grown, Box.day1, Box.TZ).map { it.stage }.toSet()
        assertTrue(GrowthStage.Settled in stages)
        assertTrue(GrowthStage.Fresh in stages)
        assertTrue(GrowthStage.Unscheduled in stages)
        assertEquals(0, BoxEngine.dueCount(grown, Box.day1))
    }
}

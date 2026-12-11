package net.spross.kern.design

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import net.spross.kern.box.AreaGrowth
import net.spross.kern.box.StageCounts

class AreaTreeTests {

    // A learner's tree is grown from a seed, so it looks the same on every launch.
    @Test
    fun aLearnerKeepsTheirGardenAndEachLanguageGrowsItsOwn() {
        fun limbs(name: String?, target: String) =
            AreaTree.grow(AreaTree.seed(AreaTree.garden(name, target), "kitchen"), 30, 0).limbs
        assertEquals(limbs("Ada", "de"), limbs(" ada ", "de"))
        assertNotEquals(limbs("Ada", "de"), limbs("Ada", "es"))
    }

    // Every area's tree is placed, so every area can be tapped.
    @Test
    fun everyAreaStandsOnce() {
        val trees = List(17) { AreaGrowth("area$it", StageCounts(growing = it * 2), 1, false, List(it * 2) { 0.5 }) }
        val spots = TreesLayout.place(trees, width = 380.0).spots
        assertEquals(trees.indices.toList(), spots.map { it.index }.sorted())
    }
}

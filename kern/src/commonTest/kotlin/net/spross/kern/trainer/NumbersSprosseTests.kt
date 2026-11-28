package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NumbersSprosseTests {

    @Test
    fun numberSprosseIsDigitCount() {
        val rng = Random(1)
        for (sprosse in 1..10) {
            repeat(50) {
                val task = Numbers.sample(NumbersReading.Cardinal, "de", sprosse, rng)
                assertEquals(sprosse, task.prompt.length, "Sprosse $sprosse: ${task.prompt}")
            }
        }
    }

    @Test
    fun numberSamplingBiasesZeros() {
        val rng = Random(11)
        var zeros = 0
        var total = 0
        repeat(400) {
            val prompt = Numbers.sample(NumbersReading.Cardinal, "de", 5, rng).prompt
            for (d in prompt.drop(1)) {
                total += 1
                if (d == '0') zeros += 1
            }
        }
        // ~40% expected; assert clearly above the 10% a uniform draw would give.
        assertTrue(zeros.toDouble() / total > 0.25)
    }

    /** Speakers drop the na connectors in a longer number, so the drill grades that reading too. */
    @Test
    fun aTypedNaLessReadingGradesRight() {
        assertTrue("mia tatu arobaini tano" in Numbers.drillNumber(345, "sw").accepted)
    }

    private fun minutesDrawn(sprosse: Int, seed: Int, draws: Int = 200): Set<Int> {
        val rng = Random(seed)
        return (1..draws)
            .map { Numbers.sample(NumbersReading.Clock, "de", sprosse, rng).prompt.takeLast(2).toInt() }
            .toSet()
    }

    @Test
    fun theFirstClockSprosseAsksOnlyFullHours() {
        assertEquals(setOf(0), minutesDrawn(1, seed = 3))
    }

    @Test
    fun clockSprossenAreNested() {
        val seen = (1..Numbers.maxSprosse(NumbersReading.Clock)).map { minutesDrawn(it, seed = 20 + it) }
        for ((lower, higher) in seen.zipWithNext()) {
            assertTrue(higher.containsAll(lower), "a minute was withdrawn: $lower ⊄ $higher")
        }
    }

    @Test
    fun topClockSprosseReadsTheFaceOut() {
        val top = minutesDrawn(Numbers.maxSprosse(NumbersReading.Clock), seed = 9, draws = 400)
        assertTrue(top.all { it in 0..59 })
        assertTrue(top.any { it % 5 != 0 }, "expected off-grid minutes at the ceiling")
        assertTrue(top.any { it > 30 && it % 5 != 0 }, "expected off-grid minutes past the half")
    }

    private fun yearsDrawn(sprosse: Int, seed: Int): List<Int> {
        val rng = Random(seed)
        return List(200) { Numbers.sample(NumbersReading.Year, "de", sprosse, rng).prompt.toInt() }
    }

    @Test
    fun aHigherSprosseReachesYearsTheFirstNeverDraws() {
        val first = yearsDrawn(1, seed = 3)
        val top = yearsDrawn(Numbers.maxSprosse(NumbersReading.Year), seed = 4)
        assertTrue(top.any { it < first.min() || it > first.max() }, "top Sprosse stayed inside ${first.min()}..${first.max()}")
    }

    @Test
    fun sprosseClampsToValidBounds() {
        val rng = Random(4)
        val low = Numbers.sample(NumbersReading.Cardinal, "de", -3, rng)
        assertEquals(1, low.prompt.length)
        val high = Numbers.sample(NumbersReading.Cardinal, "de", 99, rng)
        assertEquals(10, high.prompt.length)
    }
}

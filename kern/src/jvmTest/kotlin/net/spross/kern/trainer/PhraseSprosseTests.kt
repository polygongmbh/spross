package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Sprosse-aware phrase-slot sampling: sentence drills ramp with exactly the same
 * Sprosse semantics as the plain drills — a frame never constrains the value.
 */
class PhraseSprosseTests {

    private val clockTime = Regex("""(\d{1,2}):(\d{2})""")

    /** Slot minute from the source-sentence digital time ("… um 14:35 Uhr …"). */
    private fun minuteOf(sentence: String): Int =
        clockTime.find(sentence)!!.groupValues[2].toInt()

    private fun templates(kind: NumbersReading): List<PhraseTemplate> =
        RealFrames.all.filter { it.slotKind == kind }

    // Gentle start: Sprosse 1 per kind

    @Test
    fun sprosseOneClockOnlyYieldsFullHours() {
        val rng = Random(1)
        for (template in templates(NumbersReading.Clock)) {
            repeat(40) {
                val task = PhraseSlots.sample(template, sprosse = 1, rng)
                assertEquals(0, minuteOf(task.prompt), "${template.id}: ${task.prompt}")
            }
        }
    }

    @Test
    fun sprosseOneNumberYieldsSingleDigitValues() {
        val rng = Random(2)
        for (template in templates(NumbersReading.Cardinal)) {
            repeat(40) {
                val task = PhraseSlots.sample(template, sprosse = 1, rng)
                val digits = task.prompt.filter { it.isDigit() }
                assertEquals(1, digits.length, "${template.id}: ${task.prompt}")
            }
        }
    }

    @Test
    fun sprosseOneYearStaysInRecentDecades() {
        val rng = Random(3)
        for (template in templates(NumbersReading.Year)) {
            repeat(40) {
                val task = PhraseSlots.sample(template, sprosse = 1, rng)
                val year = task.prompt.filter { it.isDigit() }.toInt()
                assertTrue(year in 1990..2029, "${template.id}: $year")
            }
        }
    }

    // No frame constrains the minute set (the Swahili ≤ 30 rule is deleted)

    /** A minute the learner has earned is never withdrawn, and only the top rung leaves the five-minute grid. */
    @Test
    fun eachClockRungKeepsTheMinutesBelowItAndStaysOnTheFiveMinuteGrid() {
        val template = templates(NumbersReading.Clock).first()
        val rng = Random(4)
        val top = Numbers.maxSprosse(NumbersReading.Clock)
        var below = emptySet<Int>()
        for (sprosse in 1..top) {
            val seen = (1..1000).mapTo(mutableSetOf()) { minuteOf(PhraseSlots.sample(template, sprosse, rng).prompt) }
            assertTrue(seen.containsAll(below), "Sprosse $sprosse lost ${below - seen}")
            if (sprosse < top) assertTrue(seen.all { it % 5 == 0 }, "Sprosse $sprosse leaves the grid: $seen")
            below = seen
        }
    }

    @Test
    fun maxSprosseReachesMinutesPastHalfPast() {
        val rng = Random(5)
        val top = Numbers.maxSprosse(NumbersReading.Clock)
        for (template in templates(NumbersReading.Clock)) {
            var sawPastHalf = false
            repeat(120) {
                val minute = minuteOf(PhraseSlots.sample(template, sprosse = top, rng).prompt)
                assertTrue(minute in 0..59, "${template.id}: $minute")
                if (minute > 30) sawPastHalf = true
            }
            assertTrue(sawPastHalf, "${template.id}: expected countdown-form minutes at Sprosse $top")
        }
    }

    @Test
    fun anOutOfRangeSprosseSamplesLikeTheNearestRung() {
        val clock = templates(NumbersReading.Clock).first()
        assertEquals(PhraseSlots.sample(clock, sprosse = 1, Random(6)), PhraseSlots.sample(clock, sprosse = -3, Random(6)))
        val number = templates(NumbersReading.Cardinal).first()
        val top = Numbers.maxSprosse(NumbersReading.Cardinal)
        assertEquals(PhraseSlots.sample(number, sprosse = top, Random(7)), PhraseSlots.sample(number, sprosse = 99, Random(7)))
    }
}

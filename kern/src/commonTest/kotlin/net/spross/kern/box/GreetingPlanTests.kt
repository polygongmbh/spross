package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

class GreetingPlanTests {

    @Test
    fun withNoSpokenLinesTheChromeAlwaysSpeaks() {
        val oneOClock = LocalDateTime(2026, 7, 1, 13, 0).toInstant(TimeZone.UTC).toEpochMilliseconds()
        val line = GreetingPlan(oneOClock, "UTC", "sw", learnerNamed = false).pick(spoken = 0, chrome = 2)
        assertTrue(!line.spoken && line.index in 0..1)
    }
}

package net.spross.kern.listen

import net.spross.kern.catalog.Playback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bedtime: its ramp, its chip, and the level each word ends on. */
class ListeningTimerTests {

    private val hour = 60 * 60_000L

    /** No bedtime plays at full; a bedtime ramps from full to the floor, and a clock past it stays there. */
    @Test
    fun aBedtimeRampsFromFullToTheFloor() {
        assertEquals(0.0, listeningGainDb(hour, totalMs = 0))
        assertEquals(0.0, listeningGainDb(hour, hour))
        assertEquals(LISTENING_FADE_FLOOR_DB, listeningGainDb(0, hour))
        assertEquals(LISTENING_FADE_FLOOR_DB, listeningGainDb(-hour, hour))
    }

    /** A tap adds to what is LEFT, and a step down past the end is OFF. */
    @Test
    fun aTapAddsItsMinutesToWhatIsLeft() {
        val step = LISTENING_TIMER_STEP_MIN * 60_000L
        assertEquals(step + 60_000L, listeningTimerStepMs(60_000L, 1))
        assertEquals(0L, listeningTimerStepMs(60_000L, -1))
    }

    /** The chip reads whole minutes rounded UP, and a bedtime already reached does not spin its wake. */
    @Test
    fun theChipCountsWholeMinutesAndNeverSpins() {
        assertEquals(2, listeningTimerMinutes(90_000L))
        assertEquals(20_000L, listeningTimerWakeMs(15 * 60_000L + 20_000L))
        assertTrue(listeningTimerWakeMs(-1_000L) > 0)
    }

    /**
     * The floor is on the SUM: an sw word already 12 dB down and a de word playing as recorded
     * end the bedtime at the same level, rather than 12 dB apart with one of them inaudible.
     */
    @Test
    fun theRampStopsEveryWordAtTheSameFloor() {
        assertEquals(LISTENING_FADE_FLOOR_DB, fadedGainDb(playingAt(-11.8), 0.0, LISTENING_FADE_FLOOR_DB), 1e-9)
        assertEquals(LISTENING_FADE_FLOOR_DB, fadedGainDb(playingAt(-0.6), 0.0, LISTENING_FADE_FLOOR_DB), 1e-9)
    }

    /** The ramp hands back the peak ceiling's cap, but never more than the headroom it opened. */
    @Test
    fun theRampHandsBackTheCapItOpenedRoomFor() {
        assertEquals(-3.0, fadedGainDb(playingAt(0.0), 3.0, -6.0), 1e-9)
        assertEquals(0.0, fadedGainDb(playingAt(0.0), 9.0, -6.0), 1e-9)
    }

    /** The index that plays at [level] once [Playback.OUTPUT_DB] is under it. */
    private fun playingAt(level: Double) = level - Playback.OUTPUT_DB
}

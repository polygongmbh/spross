package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What a player may believe of the ANALYSIS INDEX. The device arithmetic each platform
 * wraps around it — linear volume, millibels, sample frames — is that platform's; these
 * are the bounds all of them share.
 */
class PlaybackTest {

    @Test
    fun aMeasurementInsideTheLimitIsObeyedToTheTenth() {
        assertEquals(7.6, Playback.gainDb(7.6))
    }

    /**
     * The converter clamps at ±20 dB and the player clamps again: a manifest that somehow
     * carried a wilder number is a broken measurement, never a recording to obey.
     */
    @Test
    fun aWilderMeasurementThanTheConverterAllowsIsClamped() {
        assertEquals(20.0, Playback.gainDb(45.0))
    }

    @Test
    fun deadAirIsSkippedWhereTheRecordingOutlastsIt() {
        assertEquals(1285L, Playback.headMs(1285, 2000))
    }

    /**
     * A lead that would swallow the whole file is a broken measurement, and the recording
     * is still worth playing whole — as is one whose duration the platform will not say.
     */
    @Test
    fun aLeadThatWouldSwallowTheFileIsNotObeyed() {
        assertEquals(0L, Playback.headMs(2001, 2000))
        assertEquals(0L, Playback.headMs(1285, -1)) // an unreported duration
    }

    @Test
    fun playbackStopsWhereTheSpeechEnded() {
        assertEquals(1700L, Playback.stopMs(1700, 1069, 2500))
    }

    /** No end, or a broken one, plays the file out. */
    @Test
    fun anEndOutsideTheSpokenFileIsNotObeyed() {
        assertEquals(2500L, Playback.stopMs(900, 1069, 2500)) // before the head
        assertEquals(2500L, Playback.stopMs(3000, 1069, 2500)) // past the file
    }

    /** A gate after the gain stage follows the noise to wherever the gain moved it. */
    @Test
    fun aGateAfterTheGainMovesWithTheGain() {
        assertEquals(-52.0, Playback.gateThresholdDb(-60.0, 8.0)) // boosted: the hiss rose
        assertNull(Playback.gateThresholdDb(null, 8.0)) // unmeasured: no gate at any gain
    }
}

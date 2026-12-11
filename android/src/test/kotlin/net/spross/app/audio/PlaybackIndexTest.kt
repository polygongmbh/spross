package net.spross.app.audio

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.catalog.Playback

/**
 * The UNIT CHANGE from the catalog's analysis index onto this platform's players: a linear
 * volume for MediaPlayer, millibels for the LoudnessEnhancer. What the index itself may be
 * believed to mean — the ±20 dB bound, where a recording starts — is kern's `Playback`
 * and is tested there.
 *
 * The scheme under test is `ANALYSIS['scheme']` = boost: a positive gain is the
 * enhancer's and a negative one the volume's, never both, because `setVolume` cannot
 * lift a recording and the uk letters need up to +20 dB of lifting.
 */
class PlaybackIndexTest {

    private fun assertVolume(
        expected: Double,
        gainDb: Double,
        fadeDb: Double = 0.0,
        capDb: Double = 0.0,
    ) = playbackVolume(gainDb, capDb, fadeDb).let { played ->
        assertTrue(
            abs(played - expected) < 1e-4,
            "$gainDb dB capped by $capDb under $fadeDb played at $played, expected $expected",
        )
    }

    @Test
    fun theSchemeSplitsTheIndexInTwoAndNeverAppliesBothHalves() {
        assertVolume(1.0, playingAt(7.6)) // uk «а»: lifted, so the volume stays out of it
        assertEquals(760, playbackBoostMillibels(playingAt(7.6)))

        assertVolume(0.2754, playingAt(-11.2)) // sw `hurt`, the loudest pack: turned down, no boost
        assertEquals(0, playbackBoostMillibels(playingAt(-11.2)))
    }

    /** Kern's bound survives the unit change: neither half may carry a wilder number. */
    @Test
    fun aWilderMeasurementThanTheConverterAllowsIsClamped() {
        assertEquals(playbackBoostMillibels(20.0), playbackBoostMillibels(45.0))
        assertEquals(playbackVolume(-20.0), playbackVolume(-45.0))
    }

    /**
     * The ramp hands a capped word back the headroom it just opened, and never more than it
     * opened — the ceiling the converter measured still holds at every point of the run.
     */
    @Test
    fun theRampGivesBackWhatTheCeilingHeldAndNoMore() {
        // 6 dB of ramp on a word held 3 dB back: the deficit is gone and 3 dB of ramp is left.
        assertVolume(0.7063, playingAt(0.0), -6.0206, capDb = 3.0)
        // 6 dB of ramp on a word held 9 dB back: only the 6 dB it opened comes back.
        assertVolume(1.0, playingAt(0.0), -6.0206, capDb = 9.0)
    }

    /** The index that plays at [level] once [Playback.OUTPUT_DB] is under it. */
    private fun playingAt(level: Double) = level - Playback.OUTPUT_DB
}

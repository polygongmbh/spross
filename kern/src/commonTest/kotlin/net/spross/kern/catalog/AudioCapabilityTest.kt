package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What can carry a language's sound — the pack half read off the catalog, the voice half
 * handed in. [AudioFixture] ships a `de` manifest and none for `en`.
 */
class AudioCapabilityTest {

    private val catalog: Catalog = Catalog.load(MapCatalogSource(Fixture.files + AudioFixture.files))

    /** The audio setting, playback and a tile each read a different half of one answer. */
    @Test
    fun everyCombinationOfPackAndVoiceHasAName() {
        assertEquals(AudioCapability.Both, audioCapability(catalog, "de", hasVoice = true))
        assertEquals(AudioCapability.RecordingsOnly, audioCapability(catalog, "de", hasVoice = false))
        assertEquals(AudioCapability.VoiceOnly, audioCapability(catalog, "en", hasVoice = true))
        assertEquals(AudioCapability.None, audioCapability(catalog, "en", hasVoice = false))
    }

    /**
     * The audio setting offers only sources that can answer, a stored source the language
     * cannot answer reads as the other one, and muted reads as Off whatever is stored.
     */
    @Test
    fun theAudioSettingNeverShowsASourceThatCannotAnswer() {
        assertEquals(listOf(AudioPreference.Off, AudioPreference.Recordings),
                     AudioCapability.RecordingsOnly.preferenceOptions)
        assertEquals(AudioPreference.Recordings,
                     AudioCapability.RecordingsOnly.preference(muted = false, prefersSpeech = true))
        assertEquals(AudioPreference.Off, AudioCapability.Both.preference(muted = true, prefersSpeech = true))
    }

    /** A voice says every word, while a pack alone is heard only where some word is recorded. */
    @Test
    fun aPackAloneIsAudibleOnlyIfSomeWordIsRecorded() {
        assertTrue(AudioCapability.RecordingsOnly.anyAudible { true })
        assertFalse(AudioCapability.RecordingsOnly.anyAudible { false })
        assertTrue(AudioCapability.VoiceOnly.anyAudible { false })
    }
}

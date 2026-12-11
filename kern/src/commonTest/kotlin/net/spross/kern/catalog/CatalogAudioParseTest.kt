package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The audio half of [CatalogFixtureTest] — how a manifest parses, over the synthetic
 * [AudioFixture]. Lookup, utterance and credits are [CatalogAudioLookupTest];
 * real-catalog rules live in `CatalogAudioLintTest`.
 */
class CatalogAudioParseTest {
    private val catalog = AudioFixture.catalog()

    private val BY = "https://creativecommons.org/licenses/by/3.0/us/"

    /** A `texts{}` entry voices an alphabet `exampleText` through the words' own form index. */
    @Test
    fun anExampleTextIsFoundByTheFormItSpeaks() {
        assertEquals("audio/uk/texts/u0434u0436u0435u0440u0435u043bu043e.mp3", catalog.pronunciation("uk", "джерело").recordingPath)
    }

    /** An entry takes its author's license and that license's deed unless it names its own. */
    @Test
    fun anEntryInheritsItsAuthorsLicenseUnlessItDeparts() {
        val uk = catalog.audio.getValue("uk").words
        assertEquals("CC BY 3.0 us", uk.getValue("mouse").license)
        assertEquals(BY, uk.getValue("mouse").licenseUrl)
        assertNull(uk.getValue("door").licenseUrl) // public domain has no deed
        val de = catalog.audio.getValue("de").words
        assertEquals("CC BY-SA 4.0", de.getValue("cook").license) // Anna's usual, unwritten
        assertEquals("CC BY 3.0 us", de.getValue("waiter").license) // hers, overridden
    }

    /** Each manifest breaks one parse rule; the load fails naming the problem. */
    @Test
    fun aMalformedManifestFailsTheParseNamingTheProblem() {
        fun mouse(extra: String) =
            """
            { "language": "uk",
              "authors": { "Halyna": "CC BY 3.0 us" },
              "licenses": { "CC BY 3.0 us": "$BY" },
              "words": { "mouse": { "file": "mouse.mp3", "matches": "миша", "source": "s.ogg", "sha256": "u2", $extra } } }
            """.trimIndent()
        val cases = listOf(
            // an author nobody licensed: the credits would name no license
            mouse(""""author": "Ghost"""") to "Ghost",
            // a license with no deed row: the credits screen links what it names
            mouse(""""author": "Halyna", "license": "CC BY 9.9"""") to "CC BY 9.9",
            mouse(""""author": "Halyna", "gain": 99""") to "gain",
            mouse(""""author": "Halyna", "voice": "alto"""") to "voice",
            """{ "language": "de" }""" to "expected \"uk\"",
        )
        for ((manifest, fragment) in cases) {
            val message = assertFailsWith<CatalogFormatException>(fragment) {
                AudioFixture.catalogWith("audio/uk/manifest.json", manifest)
            }.message.orEmpty()
            assertTrue("audio/uk/manifest.json" in message && fragment in message, message)
        }
    }
}

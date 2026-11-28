package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * The lookup half of [CatalogAudioParseTest] — which recording a visible form reaches,
 * what it is spoken as and how it is credited, over the synthetic [AudioFixture].
 */
class CatalogAudioLookupTest {
    private val catalog = AudioFixture.catalog()

    private fun recording(lang: String, form: String): String? =
        catalog.pronunciation(lang, form).recordingPath

    // -- the analysis index ------------------------------------------------------------

    @Test
    fun aWordCarriesItsIndexToThePronunciation() {
        val spoken = catalog.pronunciation("sw", "-mlango")
        assertEquals(-5.4, spoken.gain)
        assertEquals(41L, spoken.leadMs)
        assertEquals(-58.5, spoken.gate)
        // Nothing to play means nothing to correct, not a stale index from elsewhere.
        val synthesized = catalog.pronunciation("de", "Kellnerin")
        assertNull(synthesized.recordingPath)
        assertEquals(0.0, synthesized.gain)
        assertNull(synthesized.gate)
    }

    /** A verb with no recording of its citation form is heard by its bare stem; an exact one still wins. */
    @Test
    fun aVerbFallsBackToItsBareStem() {
        val pack = AudioFixture.catalogWith("audio/sw/manifest.json", """
            { "language": "sw",
              "authors": { "Juma": "CC BY-SA 4.0" },
              "licenses": { "CC BY-SA 4.0": "https://creativecommons.org/licenses/by-sa/4.0/" },
              "words": {
                "call": { "file": "call.mp3", "matches": "piga simu",
                          "author": "Juma", "source": "Sw-piga simu.ogg", "sha256": "c1" },
                "cook": { "file": "cook.mp3", "matches": "kupika",
                          "author": "Juma", "source": "Sw-kupika.ogg", "sha256": "c2" },
                "eat":  { "file": "eat.mp3", "matches": "pika",
                          "author": "Juma", "source": "Sw-pika.ogg", "sha256": "c3" } } }
        """.trimIndent())
        assertEquals("audio/sw/call.mp3", pack.pronunciation("sw", "kupiga simu").recordingPath)
        assertEquals("audio/sw/cook.mp3", pack.pronunciation("sw", "kupika").recordingPath)
        assertNull(pack.pronunciation("sw", "kusoma").recordingPath)
    }

    /** A form with no recording of its own is heard without its detachable particle; an exact one still wins. */
    @Test
    fun aParticledFormFallsBackToTheBareForm() {
        val pack = AudioFixture.catalogWith("audio/de/manifest.json", """
            { "language": "de",
              "authors": { "Anna": "CC BY-SA 4.0" },
              "licenses": { "CC BY-SA 4.0": "https://creativecommons.org/licenses/by-sa/4.0/" },
              "words": {
                "irren":        { "file": "irren.mp3", "matches": "irren",
                                  "author": "Anna", "source": "De-irren.ogg", "sha256": "p1" },
                "sich waschen": { "file": "sich_waschen.mp3", "matches": "sich waschen",
                                  "author": "Anna", "source": "De-sich waschen.ogg", "sha256": "p2" },
                "waschen":      { "file": "waschen.mp3", "matches": "waschen",
                                  "author": "Anna", "source": "De-waschen.ogg", "sha256": "p3" } } }
        """.trimIndent())
        assertEquals("audio/de/irren.mp3", pack.pronunciation("de", "sich irren").recordingPath)
        assertEquals("audio/de/sich_waschen.mp3", pack.pronunciation("de", "sich waschen").recordingPath)
    }

    /** A reflexive infinitive with no recording of its own is heard as its bare infinitive. */
    @Test
    fun aReflexiveInfinitiveFallsBackToItsBareInfinitive() {
        val spanish = """"es": { "name": "Español", "englishName": "Spanish", "flag": "🇪🇸",
                                 "reflexiveEndings": { "rse": "r" } },"""
        val files = Fixture.files + AudioFixture.files + mapOf(
            "languages.json" to Fixture.files.getValue("languages.json").replaceFirst("{", "{ $spanish"),
            "audio/es/manifest.json" to """
                { "language": "es",
                  "authors": { "Lucía": "CC BY-SA 4.0" },
                  "licenses": { "CC BY-SA 4.0": "https://creativecommons.org/licenses/by-sa/4.0/" },
                  "words": { "put": { "file": "put.mp3", "matches": "poner",
                                      "author": "Lucía", "source": "Es-poner.ogg", "sha256": "e1" } } }
            """.trimIndent(),
        )
        val pack = Catalog.load(MapCatalogSource(files))
        assertEquals("audio/es/put.mp3", pack.pronunciation("es", "ponerse").recordingPath)
    }

    /**
     * A key with several takes plays the one its draw picks, wraps past the last, and
     * credits every take under its own voice.
     */
    @Test
    fun aDrawPicksAmongAKeysTakes() {
        val pack = AudioFixture.catalogWith("audio/uk/manifest.json", """
            { "language": "uk",
              "authors": { "Ivan": "Public domain", "Olena": "Public domain" },
              "licenses": { "Public domain": null },
              "words": {
                "двері": { "file": "words/door.mp3", "matches": "двері",
                           "author": "Ivan", "source": "Uk-двері.ogg", "sha256": "u1",
                           "alternates": [ { "file": "words/door.2.mp3", "author": "Olena",
                                             "source": "LL-Olena-двері.wav", "sha256": "u2", "gain": 3.0 } ] } },
              "letters": {
                "ж": { "file": "letters/u0436.mp3", "author": "Ivan", "source": "Жж.ogg", "sha256": "u3",
                       "alternates": [ { "file": "letters/u0436.2.mp3", "author": "Olena",
                                         "source": "LL-Olena-же.wav", "sha256": "u4" } ] } } }
        """.trimIndent())
        assertEquals("audio/uk/words/door.mp3", pack.pronunciation("uk", "двері").recordingPath)
        val second = pack.pronunciation("uk", "двері", null, take = 1)
        assertEquals("audio/uk/words/door.2.mp3", second.recordingPath)
        assertEquals(3.0, second.gain)
        assertEquals("audio/uk/words/door.mp3", pack.pronunciation("uk", "двері", null, take = 2).recordingPath)
        assertEquals("audio/uk/letters/u0436.2.mp3", pack.letterRecording("uk", "ж", take = 1)?.path)
        val olena = pack.audioCredits().single { it.author == "Olena" }
        assertEquals(listOf("двері", "ж"), olena.files.map { it.label })
    }

    // -- speechKey / utterance ---------------------------------------------------------

    @Test
    fun speechKeyFoldsAwayEverythingThatIsSpellingRatherThanSpeech() {
        assertEquals("unterlagen", speechKey("Unterlagen"))
        assertEquals("hujambo", speechKey("Hujambo!"))
        assertEquals("hola", speechKey("¡Hola!")) // Spanish opens what it closes
        assertEquals(speechKey("zuri"), speechKey("-zuri"))
        assertEquals("tür", speechKey("Tu\u0308r")) // decomposed input, composed key
        // an INNER apostrophe is part of the word — one class, three spellings, one key:
        // Commons titles French elision with U+2019, the catalog writes U+0027.
        assertEquals("ім\u02bcя", speechKey("ім'я"))
        assertEquals(speechKey("s'habiller"), speechKey("s\u2019habiller"))
    }

    @Test
    fun utteranceDropsTheCitationDashAndKeepsProsody() {
        assertEquals("zuri", utterance("-zuri"))
        assertEquals("Hujambo!", utterance("Hujambo!"))
        assertEquals("Kellner", utterance("Kellner"))
    }

    // -- lookup ------------------------------------------------------------------------

    @Test
    fun aRecordingOfTheVisibleFormPlays() {
        assertEquals("audio/de/cook.mp3", recording("de", "kochen")) // exact
        assertEquals("audio/de/waiter.mp3", recording("de", "Kellner")) // recorded "kellner"
        assertEquals("audio/de/door.mp3", recording("de", "Tu\u0308r")) // decomposed on screen
        assertEquals("audio/de/hello.mp3", recording("de", "Hallo!")) // recorded "hallo"
        assertEquals("audio/sw/door.mp3", recording("sw", "-mlango")) // sw stem citation
    }

    @Test
    fun aFormNoRecordingSpeaksFallsThrough() {
        // The rotated synonym of uk mouse was never recorded — TTS speaks it instead.
        assertNull(recording("uk", "мишеня"))
        assertNull(recording("de", "Kellnerin"))
    }

    @Test
    fun anAmbiguousSpeechKeyPlaysNothing() {
        // de greet/royal: two recordings, one speech key, different bytes — no right guess.
        assertNull(recording("de", "Morgen"))
        // Their exact forms still resolve: an exact hit is never a guess.
        assertEquals("audio/de/greet.mp3", recording("de", "Morgen!"))
        assertEquals("audio/de/royal.mp3", recording("de", "morgen"))
    }

    @Test
    fun oneRecordingUnderTwoSlugsStillResolves() {
        // sw mouse/waiter share bytes, so the shared key is not ambiguous at all.
        assertEquals("audio/sw/mouse.mp3", recording("sw", "Panya!"))
    }

    @Test
    fun lettersAreFoundByGlyphAndNowhereElse() {
        val letter = assertNotNull(catalog.letterRecording("uk", "ж"))
        assertEquals("audio/uk/letters/u0436.mp3", letter.path)
        assertEquals(1069L, letter.leadMs) // the index rides beside the path
        assertEquals(1700L, letter.endMs)
        assertNull(catalog.letterRecordingPath("uk", "ь")) // no recording exists
        assertNull(catalog.letterRecordingPath("de", "ж")) // de ships no letters section
        assertNull(recording("uk", "ж")) // letters never enter the word index
    }

    @Test
    fun aLanguageWithoutAManifestIsSimplySilent() {
        assertNull(recording("en", "waiter"))
        assertNull(catalog.letterRecordingPath("en", "ж"))
    }

    @Test
    fun pronunciationCarriesTheFormItWasAskedAbout() {
        val spoken = catalog.pronunciation("sw", "-mlango")
        assertEquals("-mlango", spoken.form)
        assertEquals("mlango", spoken.utterance)
        assertEquals("sw", spoken.lang)
        assertEquals("audio/sw/door.mp3", spoken.recordingPath)
    }

    // -- credits -----------------------------------------------------------------------

    /** de Anna's usual license is BY-SA, and one of her files departs to BY. */
    @Test
    fun oneAuthorsTwoLicensesStandAsTwoRows() {
        val anna = catalog.audioCredits().filter { it.language == "de" && it.author == "Anna" }
        assertEquals(setOf("CC BY-SA 4.0", "CC BY 3.0 us"), anna.map { it.license }.toSet())
        assertEquals(2, anna.size)
    }

    /** RULE: a credit row plays the very file it credits — every row, letters included. */
    @Test
    fun everyCreditRowCarriesItsOwnRecording() {
        val kochen = catalog.audioCredits().flatMap { it.files }.first { it.label == "kochen" }
        assertEquals(catalog.pronunciation("de", "kochen").recordingPath, kochen.pronunciation.recordingPath)
        val letter = catalog.audioCredits().first { it.author == "Tabrus" }.files.first()
        assertEquals(catalog.letterRecordingPath("uk", letter.label), letter.pronunciation.recordingPath)
    }

    @Test
    fun lettersAreCreditedByTheirGlyph() {
        val letters = catalog.audioCredits().first { it.author == "Tabrus" }
        assertEquals(setOf("ж", "і"), letters.files.map { it.label }.toSet())
        assertEquals("Жж – ukrainian.ogg", letters.files.first { it.label == "ж" }.source)
    }

    /** A credit links its file's Commons page, the name percent-encoded whatever script it is in. */
    @Test
    fun aCreditLinksItsFilesCommonsPage() {
        val letter = catalog.audioCredits().flatMap { it.files }.first { it.label == "ж" }
        assertEquals(
            "https://commons.wikimedia.org/wiki/File:%D0%96%D0%B6%20%E2%80%93%20ukrainian.ogg",
            letter.pageUrl,
        )
    }

    // -- fingerprint exemption ---------------------------------------------------------

    @Test
    fun audioNeverEntersTheCatalogFingerprint() {
        // Recordings cannot change the join, so a refreshed pack must not stale a
        // running session — audio is read through the RAW source.
        assertEquals(Fixture.catalog().fingerprint, catalog.fingerprint)
    }
}

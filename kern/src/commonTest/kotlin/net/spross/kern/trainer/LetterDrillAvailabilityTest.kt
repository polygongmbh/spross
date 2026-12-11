package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState
import net.spross.kern.catalog.AlphabetFixture
import net.spross.kern.catalog.AudioFixture
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.Fixture
import net.spross.kern.catalog.MapCatalogSource
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Realization

/**
 * The predicate ladder behind the letter drill: which rows this device can ASK, and which of
 * the learner's own words it can dictate.
 *
 * The `uk` alphabet is authored here rather than reused, because every Sprosse of the ladder is a
 * row shape: a letter with a bundled recording, a letter without one, a letter with no NAME to
 * speak, a row barred from the drill, a gap row whose catalog example can be heard, a gap row
 * that only has the `exampleText` escape hatch, a gap row with nothing at all, and a prose
 * rule. The catalog and audio manifests around it are the shipped fixtures, so the recording
 * lookups are the real ones.
 */
class LetterDrillAvailabilityTest {

    /** Row shapes, in file order — the order `promptableRefs` must come back in. */
    private val ukAlphabet = """
        { "entries": [
          { "glyph": "і", "upper": "І", "name": "і", "ipa": "i",
            "hints": { "en": "a letter with a bundled recording" } },
          { "glyph": "и", "upper": "И", "name": "и", "ipa": "ɪ",
            "hints": { "en": "a letter with no recording" } },
          { "glyph": "ю", "upper": "Ю", "ipa": "ju",
            "hints": { "en": "no name authored — nothing to speak" } },
          { "glyph": "ь", "name": "знак", "drill": false,
            "hints": { "en": "barred from the drill" } },
          { "glyph": "иш", "kind": "digraph", "ipa": "ɪʃ", "example": "mouse",
            "hints": { "en": "a catalog word gaps it, and that word has a recording" } },
          { "glyph": "дз", "kind": "digraph", "ipa": "dz", "exampleText": "дзеркало",
            "hints": { "en": "the escape hatch, which nothing can say" } },
          { "glyph": "щ", "kind": "digraph", "ipa": "ʃtʃ",
            "hints": { "en": "no example at all" } },
          { "glyph": "б д ж", "kind": "rule", "exampleText": "хліб",
            "context": { "en": "word-finally" },
            "hints": { "en": "sheet prose, never a question" } }
        ] }
    """.trimIndent()

    /** Nothing here can be said without a voice — the drill does not exist on such a device. */
    private val silentAlphabet = """
        { "entries": [
          { "glyph": "и", "upper": "И", "name": "и", "ipa": "ɪ", "hints": { "en": "no recording" } },
          { "glyph": "щ", "kind": "digraph", "ipa": "ʃtʃ", "hints": { "en": "no example" } }
        ] }
    """.trimIndent()

    private fun catalog(uk: String = ukAlphabet): Catalog = Catalog.load(
        MapCatalogSource(
            Fixture.files + AlphabetFixture.files + AudioFixture.files + ("alphabet/uk.json" to uk),
        ),
    )

    private fun card(id: String, text: String, seed: Int): Card = Card(
        id = id,
        kind = CardKind.Noun,
        area = "alpha",
        emoji = null,
        seedIndex = seed,
        components = emptyList(),
        source = Realization(lang = "de", text = "de-$id"),
        target = Realization(lang = "uk", text = text),
    )

    /** Five growing single words, enough to dictate from, plus a phrase card. */
    private val words = listOf(
        card("mouse", "миша", 1), // a bundled recording
        card("door", "двері", 2), // a bundled recording
        card("waiter", "офіціант", 3), // audible only where a voice stands
        card("royal-f", "княгиня", 4), // audible only where a voice stands
        card("hello", "привіт", 5), // audible only where a voice stands
        card("morning", "доброго ранку", 6), // two words: never a transcription task
    )

    /** Every card growing. */
    private fun box(cards: List<Card> = words): BoxState {
        var state = Box.state(cards)
        for (word in cards) {
            state = Box.inject(
                state,
                Box.sched(word.id, stability = 12.0, dueMillis = Box.plusDays(Box.day1, 3.0), lastReviewMillis = Box.day1),
            )
        }
        return state
    }

    private fun report(hasVoice: Boolean, uk: String = ukAlphabet, cards: List<Card> = words) =
        LetterDrillAvailability.report(catalog(uk), box(cards), "uk", hasVoice)

    // MARK: - No file, no drill

    @Test
    fun aLanguageWithNoAlphabetFileHasNoDrill() {
        val silent = LetterDrillAvailability.report(catalog(), Box.state(emptyList()), "en", hasVoice = true)
        assertFalse(silent.drillAvailable)
        assertFalse(LetterDrillAvailability.drillExists(catalog(), "en", hasVoice = true))
    }

    // MARK: - Which rows can be asked

    /**
     * A bundled letter recording asks the row even on a device with no voice; without one the
     * synthesizer is the only way to say it.
     * A row with no name, one barred from the drill, a prose rule and a gap row with no example are never asked.
     */
    @Test
    fun aRecordingAsksALetterWhereNoVoiceCan() {
        assertEquals(listOf("і", "иш"), report(hasVoice = false).promptableRefs)
        assertEquals(listOf("і", "и", "иш", "дз"), report(hasVoice = true).promptableRefs)
    }

    /** An alphabet nothing can say without a voice has no drill on a device without one. */
    @Test
    fun aSilentAlphabetNeedsAVoice() {
        assertFalse(LetterDrillAvailability.drillExists(catalog(silentAlphabet), "uk", hasVoice = false))
        assertTrue(LetterDrillAvailability.drillExists(catalog(silentAlphabet), "uk", hasVoice = true))
    }

    // MARK: - The dictation pool

    /** A transcription task is ONE word, and a word nothing on this device can play is not one. */
    @Test
    fun theDictationPoolIsSingleAudibleWordsTheLearnerAlreadyHolds() {
        val silent = report(hasVoice = false)
        assertEquals(listOf("mouse", "door"), silent.dictationCandidates.map { it.card.id })
        // Too few words leave dictation a padlock.
        assertFalse(silent.formatOpen(LetterFormat.Dictation))

        val voiced = report(hasVoice = true)
        assertFalse("morning" in voiced.dictationCandidates.map { it.card.id }, "a phrase card is two words")
        assertTrue(voiced.formatOpen(LetterFormat.Dictation))
    }
}

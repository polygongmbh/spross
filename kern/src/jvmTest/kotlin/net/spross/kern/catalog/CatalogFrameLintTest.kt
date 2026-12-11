package net.spross.kern.catalog

import net.spross.kern.trainer.Numbers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Permanent lint over the REAL `catalog/phrases/`, beside [CatalogLintTest] the way
 * [CatalogAudioLintTest] and [AlphabetLintTest] sit beside it. What `FrameParser` refuses on
 * load (the one `{slot}`, `{count}` iff `count`, blank frames) needs no lint here.
 */
class CatalogFrameLintTest {
    private val catalog get() = RealCatalog.catalog
    private val slugPattern = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")

    private fun forEachFrame(action: (lang: String, slug: String, frame: RawFrame) -> Unit) {
        for ((lang, frames) in catalog.frameRealizations) {
            for ((slug, frame) in frames) action(lang, slug, frame)
        }
    }

    @Test
    fun framesParseAndEveryOneIsRealizedSomewhere() {
        assertTrue(catalog.frames.isNotEmpty(), "no frames in phrases/frames.json")
        val realized = catalog.frameRealizations.values.flatMap { it.keys }.toSet()
        for (frame in catalog.frames) {
            assertTrue(frame.slug in realized, "${frame.slug}: declared but realized in no language")
        }
    }

    /** The parser holds uniqueness and the concept namespace; the charset is the slugs' own. */
    @Test
    fun frameSlugsAreWellFormed() {
        for (frame in catalog.frames) assertTrue(slugPattern.matches(frame.slug), "bad frame slug: ${frame.slug}")
    }

    /** A frame lands on screen as it stands, and an accepts entry repeating it accepts nothing new. */
    @Test
    fun frameTextIsTrimmedAndNoAcceptsEntryRepeatsIt() {
        forEachFrame { lang, slug, frame ->
            val where = "phrases/$lang.json $slug"
            for (text in listOf(frame.text) + frame.accepts) {
                assertTrue(text.trim() == text, "$where: untrimmed \"$text\"")
            }
            assertTrue(frame.text !in frame.accepts, "$where: accepts entry equals text")
        }
    }

    /**
     * The reference page's prose is authored per language and picked by the reader, so an
     * unknown key is prose nobody will ever see. English is required of every language the
     * numbers drill can generate: it is the fallback every other reader lands on, and without it
     * that language's overview shows a heading with nothing under it.
     */
    @Test
    fun notesAreKeyedByDeclaredReadersAndEveryDrillableLanguageAuthorsEnglish() {
        for ((lang, byReader) in catalog.drillNotes) {
            for (reader in byReader.keys) {
                assertTrue(reader in catalog.languages, "phrases/$lang.json numberNotes.$reader: unknown reader")
            }
        }
        for (lang in catalog.languages.keys.filter { Numbers.supports(it) }) {
            assertTrue(
                catalog.numberNotes(lang, Catalog.FALLBACK_SOURCE).isNotEmpty(),
                "phrases/$lang.json: no English number notes, so every reader's overview is empty",
            )
        }
    }

    /**
     * An accepted frame is graded against the same sentence the canonical one produces, so the two
     * must agree on naming the language: an accepted frame that spells one language out while the
     * text resolves the profile's would silently accept "learning German" from a Swahili
     * learner — the exact bug the marker exists to remove.
     */
    @Test
    fun textAndAcceptsAgreeOnCarryingALanguageMarker() {
        forEachFrame { lang, slug, frame ->
            val where = "phrases/$lang.json $slug"
            val marked = LanguageNames.hasLanguageMarker(frame.text)
            for (form in frame.accepts) {
                assertEquals(
                    marked,
                    LanguageNames.hasLanguageMarker(form),
                    "$where: \"$form\" disagrees with \"${frame.text}\" on the language marker",
                )
            }
        }
    }

    @Test
    fun frameNotesKeyedByDeclaredLanguages() {
        forEachFrame { lang, slug, frame ->
            assertTrue(
                frame.notes.keys.all { it in catalog.languages },
                "phrases/$lang.json $slug: unknown note key ${frame.notes.keys}",
            )
        }
    }
}

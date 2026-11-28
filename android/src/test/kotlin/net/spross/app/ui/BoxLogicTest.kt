package net.spross.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import net.spross.kern.box.OwnWords
import net.spross.kern.catalog.LanguageChoices

/**
 * What the box browser ADDS around kern's rules: how the picture field counts what it holds,
 * how a field labels a language, and when a picker tap is worth re-joining the box for.
 * The naming, the matching, the ranking and the id minting are kern's and tested there.
 */
class BoxLogicTest {

    /** A flag is several chars and one picture, so the cap counts it once and never cuts it. */
    @Test
    fun aPicturePastTheCapIsDroppedWholeNeverCutMidGlyph() {
        val flag = "🇩🇪"
        assertEquals(flag.repeat(OwnWords.MAX_EMOJI), cappedPicture(flag.repeat(OwnWords.MAX_EMOJI + 1)))
    }

    /** A visible content bug rather than a blank label over a field. */
    @Test
    fun anUncataloguedLanguageFallsBackToItsCode() {
        assertEquals("xx", flaggedLanguage(null, "xx"))
    }

    @Test
    fun aTapOnThePairAlreadyInForceRebuildsNothing() {
        val current = LanguageChoices.Selection("de", "es")

        assertNull(appliedPair(LanguageChoices.Selection("de", "es"), current))
        assertNull(appliedPair(LanguageChoices.Selection("de", null), current))
        assertEquals("es" to "de", appliedPair(LanguageChoices.Selection("es", "de"), current))
        assertEquals("en" to "es", appliedPair(LanguageChoices.Selection("en", "es"), current))
    }
}

package net.spross.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import net.spross.kern.catalog.LanguageChoices

/** When a language picker tap is worth re-joining the box for. */
class BoxLogicTest {

    @Test
    fun aTapOnANewPairAppliesItAndOneOnThePairInForceRebuildsNothing() {
        val current = LanguageChoices.Selection("de", "es")

        assertNull(appliedPair(LanguageChoices.Selection("de", "es"), current))
        assertEquals("en" to "es", appliedPair(LanguageChoices.Selection("en", "es"), current))
    }
}

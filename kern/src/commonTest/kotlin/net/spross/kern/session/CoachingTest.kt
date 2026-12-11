package net.spross.kern.session

import net.spross.kern.model.PresentationRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoachingTest {
    @Test
    fun aRevealedCardPointsAtTheRulesOnlyWhereItsPluralLinksThem() {
        assertEquals(CoachLine.Rules, Coaching.promptLine(true, PresentationRole.Produce, revealed = true, linksRules = true))
        assertNull(Coaching.promptLine(true, PresentationRole.Produce, revealed = true, linksRules = false))
        assertNull(Coaching.promptLine(false, PresentationRole.Produce, revealed = true, linksRules = true))
    }

    @Test
    fun aHiddenRecognitionPromptStillAsksForAMoment() {
        assertEquals(CoachLine.Recognize, Coaching.promptLine(true, PresentationRole.Recognize, revealed = false, linksRules = true))
    }
}

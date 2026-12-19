package net.spross.kern.session

import net.spross.kern.model.PresentationRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoachingTest {
    @Test
    fun aRevealedCardPointsAtTheRulesOnlyWhereItsPluralLinksThem() {
        assertEquals(CoachLine.Rules, Coaching.promptLine(true, PresentationRole.Produce, revealed = true, linksRules = true, rulesOwed = true))
        assertNull(Coaching.promptLine(true, PresentationRole.Produce, revealed = true, linksRules = false, rulesOwed = true))
        assertNull(Coaching.promptLine(false, PresentationRole.Produce, revealed = true, linksRules = true, rulesOwed = true))
    }

    @Test
    fun theRulesAsideStandsOnceARound() {
        assertNull(Coaching.promptLine(true, PresentationRole.Produce, revealed = true, linksRules = true, rulesOwed = false))
    }

    @Test
    fun aHiddenRecognitionPromptStillAsksForAMoment() {
        assertEquals(CoachLine.Recognize, Coaching.promptLine(true, PresentationRole.Recognize, revealed = false, linksRules = true, rulesOwed = true))
    }

    @Test
    fun aHiddenProducePromptCoachesTypingOrNotKnowing() {
        assertEquals(CoachLine.Produce, Coaching.promptLine(true, PresentationRole.Produce, revealed = false, linksRules = false, rulesOwed = true))
        assertNull(Coaching.promptLine(false, PresentationRole.Produce, revealed = false, linksRules = false, rulesOwed = true))
    }
}

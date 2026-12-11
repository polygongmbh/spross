package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Accepted-form assembly for phrase-slot drills: every rendering of the slot
 * value — digits AND written-out generator variants — yields an accepted
 * sentence in every authored frame (user report: written-out numbers and
 * times typed mid-sentence were rejected).
 */
class PhraseAcceptedFormsTests {

    private fun frame(target: String, slug: String) = RealFrames.frame(target, slug)

    @Test
    fun forwardClockAcceptsPaddedAndBareDigits() {
        val task = PhraseSlots.instantiate(frame("sw", "train-departs-at"), hour = 8, minute = 5)
        assertTrue("Treni inaondoka 08:05." in task.accepted)
        assertTrue("Treni inaondoka 8:05." in task.accepted)
    }

    @Test
    fun aWrittenOutTimeIsAcceptedMidSentence() {
        val task = PhraseSlots.instantiate(RealFrames.frame("de", "it-is-now", source = "uk"), 18, 35)
        assertTrue("Es ist jetzt achtzehn Uhr fünfunddreißig." in task.accepted)
        assertTrue("Es ist jetzt 18:35 Uhr." in task.accepted)
    }
}

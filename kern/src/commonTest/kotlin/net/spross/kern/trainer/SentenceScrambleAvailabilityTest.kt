package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which phrases the sentence scramble may ask. */
class SentenceScrambleAvailabilityTest {

    private val words = listOf(
        ScrambleFixture.word("mouse", "Maus", seed = 1),
        ScrambleFixture.word("run", "laufen", seed = 2),
        ScrambleFixture.word("slow", "langsam", seed = 3),
    )

    private val phrases = listOf(
        ScrambleFixture.phrase("runs", "die Maus läuft.", listOf("mouse", "run"), seed = 10),
        ScrambleFixture.phrase("runs-slow", "die Maus läuft sehr langsam.", listOf("mouse", "run"), seed = 11),
        ScrambleFixture.phrase("locked", "der Hund schläft hier.", listOf("nothing-held"), seed = 12),
        ScrambleFixture.phrase("greeting", "guten Morgen alle!", emptyList(), seed = 13),
        ScrambleFixture.phrase("short", "na und?", listOf("mouse", "run"), seed = 14),
        ScrambleFixture.phrase("blank", "die … läuft schnell.", listOf("mouse", "run"), seed = 15),
        ScrambleFixture.phrase("careful", "Vorsicht, heiß!", listOf("mouse", "run"), seed = 17),
        ScrambleFixture.phrase("fragment", "auf dem Tisch", listOf("mouse", "run"), seed = 20),
    )

    /**
     * Any sentence of at least three words is asked, whatever the box holds of its components;
     * a shorter one, a fill-in-blank pattern and a fragment without a stop are not.
     */
    @Test
    fun everyPhraseWithAWordOrderIsAsked() {
        val report = SentenceScrambleAvailability.report(ScrambleFixture.box(words + phrases))
        assertEquals(setOf("runs", "runs-slow", "locked", "greeting"), report.phrases.map { it.card.id }.toSet())
    }

    /** One phrase carrying an order is a drill; a box holding none is not. */
    @Test
    fun theChipWaitsForAPhraseWithAnOrder() {
        assertTrue(SentenceScrambleAvailability.drillExists(ScrambleFixture.box(words + phrases)))
        val orderless = words + phrases.filter { it.id in setOf("short", "blank", "fragment") }
        assertFalse(SentenceScrambleAvailability.drillExists(ScrambleFixture.box(orderless)))
    }
}

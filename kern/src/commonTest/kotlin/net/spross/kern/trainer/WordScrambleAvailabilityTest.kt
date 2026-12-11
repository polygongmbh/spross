package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.model.CardKind

/** Which of the learner's own words the scramble may ask. */
class WordScrambleAvailabilityTest {

    private val shapes = listOf(
        ScrambleFixture.word("window", "Fenster", seed = 1),
        ScrambleFixture.word("cook", "kochen", CardKind.Verb, seed = 2),
        ScrambleFixture.word("fast", "schnell", CardKind.Adjective, seed = 3),
        ScrambleFixture.word("rainbow", "Regenbogen", seed = 4),
        ScrambleFixture.word("outside", "draußen", CardKind.Adjective, seed = 5),
        ScrambleFixture.word("wash", "sich waschen", CardKind.Verb, seed = 6),
        ScrambleFixture.word("sun", "Sonne", seed = 8),
        ScrambleFixture.word("shirt", "T-Shirt", seed = 10),
    )

    /** The shapes plus depth enough to open on: the pool floor is a count, and counts need one. */
    private val cards = shapes + ScrambleFixture.filler(count = 11, letters = 6, fromSeed = 100)

    private fun report() = WordScrambleAvailability.report(ScrambleFixture.box(cards))

    private fun ids(): List<String> = report().words.map { it.card.id }

    /** All three word kinds qualify. */
    @Test
    fun everySettledSingleWordOfEnoughLettersIsAsked() {
        val shaped = listOf("window", "cook", "fast", "rainbow", "outside", "sun")
        val asked = ids()
        assertTrue(shaped.all { it in asked }, "asked $asked")
    }

    /** A spelling carrying anything but letters, or two tokens, is nothing loose letters can be handed over as. */
    @Test
    fun aWordThatIsNotSpelledInLettersAloneIsNotAsked() {
        assertFalse("shirt" in ids())
        assertFalse("wash" in ids())
    }

    /** The Sprosse ceiling is read off the POOL: every Sprosse the report names holds words enough to be worth climbing. */
    @Test
    fun everySprosseOfTheLadderCanBeFilled() {
        val report = report()
        for (sprosse in 1..report.maxSprosse) {
            assertTrue(
                report.words.count { it.reach >= report.lettersAt(sprosse) } >=
                    WordScrambleAvailability.POOL_FLOOR,
                "Sprosse $sprosse cannot be filled",
            )
        }
    }

    /** The chip predicate is the pool floor, and an empty box offers nothing. */
    @Test
    fun theChipWaitsForAPoolWorthARun() {
        assertTrue(WordScrambleAvailability.drillExists(ScrambleFixture.box(cards)))
        val thin = cards.take(WordScrambleAvailability.POOL_FLOOR - 1)
        assertFalse(WordScrambleAvailability.drillExists(ScrambleFixture.box(thin)))
    }
}

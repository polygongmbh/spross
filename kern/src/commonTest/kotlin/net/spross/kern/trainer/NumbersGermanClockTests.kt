package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.catalog.Fixture
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Realization
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.Match

/**
 * German clock accepted-set behavior beyond the golden grid: the display stays the
 * 12-hour standard, while the accepted set also carries the colloquial "um <hour>",
 * the bare hour word, the day part and the "Minuten" readings.
 */
class NumbersGermanClockTests {

    private fun clock(hour: Int, minute: Int) = Numbers.clock(hour, minute, "de")

    /** The UI compares normalize-insensitively; lowercase mirrors its fallback. */
    private fun assertAccepts(task: NumbersTask, typed: String) {
        val normalized = typed.lowercase()
        assertTrue(
            task.accepted.any { it.lowercase() == normalized },
            "\"$typed\" not accepted for ${task.prompt}: ${task.accepted}",
        )
    }

    @Test
    fun theFullHourAcceptsTheColloquialAndTheDayPart() {
        assertAccepts(clock(18, 0), "um sechs")
        assertAccepts(clock(21, 0), "neun uhr abends")
    }

    /** "Es ist acht." — the bare hour word reads its own full hour, and no nearby time. */
    @Test
    fun theBareHourWordAnswersItsFullHourAlone() {
        assertAccepts(clock(20, 0), "acht")
        val bare = clock(20, 0).accepted.last { " " !in it }
        val normalizer = AnswerNormalizer.drill(Fixture.catalog().languages.getValue("de"))
        val forms = clock(19, 30).accepted
        val side = Realization(lang = "de", text = forms.first(), teaches = forms.drop(1))
        val card = Card(
            id = "drill", kind = CardKind.Noun, area = "drill", emoji = null, seedIndex = 0,
            components = emptyList(),
            source = side, target = side,
        )
        assertEquals(Match.Wrong, normalizer.evaluate(bare, card))
    }

    /** The half hour counts from ten out either side, and "Minuten" is optional. */
    @Test
    fun tenEitherSideOfHalfAndTheOptionalMinuten() {
        assertAccepts(clock(18, 40), "zehn nach halb sieben")
        assertAccepts(clock(18, 5), "fünf minuten nach sechs")
    }

    @Test
    fun oneOClockApocopatesTheHourWordBeforeUhr() {
        val task = clock(1, 0)
        assertEquals("ein Uhr", task.display)
        assertAccepts(task, "ein uhr nachts")
        // Bare "eins" (no "Uhr" following) keeps its full form.
        assertAccepts(task, "um eins")
        assertFalse(task.accepted.any { it.lowercase() == "eins uhr" }, "wrong 'eins Uhr' in ${task.accepted}")
    }

    @Test
    fun nonRoundMinutesAccept24HourReadingSpelledOut() {
        val task = clock(21, 17)
        assertEquals("neun Uhr siebzehn", task.display)
        assertAccepts(task, "einundzwanzig uhr siebzehn")
    }
}

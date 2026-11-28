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
 * German clock accepted-set behavior: the display stays the 12-hour standard
 * ("sechs Uhr", "Viertel nach eins"), while the accepted set additionally
 * carries the colloquial "um <hour>" full-hour reading and the formal
 * 24-hour reading ("achtzehn Uhr fünfunddreißig").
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
    fun fullHourAccepts24HourReadingDisplayStays12Hour() {
        val task = clock(18, 0)
        assertEquals("sechs Uhr", task.display)
        assertAccepts(task, "achtzehn uhr")
        // The colloquial "um sechs" full-hour reading stays accepted.
        assertAccepts(task, "um sechs")
    }

    @Test
    fun midnightAcceptsNullUhrAndVierundzwanzigUhr() {
        val task = clock(0, 0)
        assertEquals("Mitternacht", task.display)
        assertAccepts(task, "null uhr")
        assertAccepts(task, "vierundzwanzig uhr")
        // The colloquial full-hour readings were dropped at exactly the two hours a
        // speaker says them out loud, because the standard reading is a name there.
        assertAccepts(task, "zwölf uhr")
        assertAccepts(task, "um zwölf")
        assertAccepts(task, "zwölf uhr nachts")
        val noon = clock(12, 0)
        assertEquals("Mittag", noon.display)
        assertAccepts(noon, "zwölf uhr mittags")
    }

    /** "Es ist acht." — the bare hour word reads the full hour. */
    @Test
    fun theBareHourWordGradesRightAtItsFullHour() {
        assertAccepts(clock(20, 0), "acht")
    }

    /** The bare hour word answers its own hour alone: at every other time on the grid it grades wrong. */
    @Test
    fun theBareHourWordAnswersNoOtherTime() {
        val normalizer = AnswerNormalizer.drill(Fixture.catalog().languages.getValue("de"))
        val grid = (0..23).flatMap { h -> (0..55 step 5).map { m -> h to m } }
        val offenders = mutableListOf<String>()
        for (hour in 0..23) {
            val bare = clock(hour, 0).accepted.last { " " !in it }
            for ((h, m) in grid) {
                if (m == 0 && h % 12 == hour % 12) continue
                val forms = clock(h, m).accepted
                val side = Realization(lang = "de", text = forms.first(), teaches = forms.drop(1))
                val card = Card(
                    id = "drill", kind = CardKind.Noun, area = "drill", emoji = null, seedIndex = 0,
                    components = emptyList(),
                    source = side, target = side,
                )
                if (normalizer.evaluate(bare, card) != Match.Wrong) offenders += "\"$bare\" at $h:$m"
            }
        }
        assertEquals(emptyList<String>(), offenders)
    }

    /** Where the hour sits in the day, at the full hour — and the apocope holds. */
    @Test
    fun theFullHourAcceptsTheDayPart() {
        assertAccepts(clock(1, 0), "ein uhr nachts")
        assertAccepts(clock(13, 0), "ein uhr nachmittags")
        assertAccepts(clock(9, 0), "neun uhr vormittags")
        assertAccepts(clock(21, 0), "neun uhr abends")
        assertAccepts(clock(5, 0), "fünf uhr früh")
        assertAccepts(clock(18, 0), "sechs uhr abends")
        assertAccepts(clock(6, 0), "sechs uhr morgens")
        for (hour in 0..23) {
            assertFalse(clock(hour, 0).accepted.any { "eins Uhr" in it }, "hour $hour")
        }
    }

    /** The half hour counts from ten out either side, and "Minuten" is optional. */
    @Test
    fun tenEitherSideOfHalfAndTheOptionalMinuten() {
        assertAccepts(clock(18, 20), "zehn vor halb sieben")
        assertAccepts(clock(18, 40), "zehn nach halb sieben")
        assertAccepts(clock(18, 5), "fünf minuten nach sechs")
        assertAccepts(clock(18, 40), "zwanzig minuten vor sieben")
        assertAccepts(clock(18, 25), "fünf minuten vor halb sieben")
        // "Viertel Minuten nach" is not a reading.
        assertFalse(clock(18, 15).accepted.any { "Minuten" in it }, clock(18, 15).accepted.toString())
    }

    @Test
    fun quarterPastKeepsConversationalFormsNextTo24HourReading() {
        val task = clock(13, 15)
        assertEquals("Viertel nach eins", task.display)
        assertAccepts(task, "dreizehn uhr fünfzehn")
        // Existing conversational forms still pass.
        assertAccepts(task, "viertel nach eins")
        assertAccepts(task, "viertel zwei")
    }

    @Test
    fun oneOClockApocopatesTheHourWordBeforeUhr() {
        val task = clock(1, 0)
        assertEquals("ein Uhr", task.display)
        assertAccepts(task, "ein uhr")
        // Bare "eins" (no "Uhr" following) keeps its full form.
        assertAccepts(task, "um eins")
        assertFalse(task.accepted.any { it.lowercase() == "eins uhr" }, "wrong 'eins Uhr' in ${task.accepted}")
        // A minute after "Uhr" leaves the apocope in place.
        assertAccepts(clock(1, 5), "ein uhr fünf")
    }

    @Test
    fun nonRoundMinutesAccept24HourReadingSpelledOut() {
        val task = clock(21, 17)
        assertEquals("neun Uhr siebzehn", task.display)
        assertAccepts(task, "einundzwanzig uhr siebzehn")
        // No reading anywhere in the drill answers a digital prompt with digits.
        assertFalse(task.accepted.any { it.any(Char::isDigit) }, task.accepted.toString())
    }
}

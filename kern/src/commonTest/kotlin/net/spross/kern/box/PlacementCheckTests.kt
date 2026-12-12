package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.Realization

/** The shelf-by-shelf check around a baseline: what passes a shelf, which way the walk goes, and where it ends. */
class PlacementCheckTests {

    /** Twelve shelves (s01…s12) of three words, each target spelled out in letters so a slip has room. */
    private val cards: List<Card> = (0 until 36).map { n ->
        Card(
            id = "c$n", kind = CardKind.Noun, area = "s" + (n / 3 + 1).toString().padStart(2, '0'),
            emoji = null, seedIndex = n, components = emptyList(),
            source = Realization("de", "bedeutung" + letters(n)),
            target = Realization("sw", "kitabu" + letters(n)),
        )
    }
    private val target = cards.associate { it.id to it.target.text }

    private val check = PlacementCheck(
        cards,
        target = LanguageInfo("sw", "Kiswahili", "Swahili", "🇹🇿"),
        source = LanguageInfo("de", "Deutsch", "German", "🇩🇪"),
    )

    private fun letters(n: Int): String = "${'a' + n / 26}${'a' + n % 26}"

    /** Answers every word the check asks with [answer] until it finishes or [limit] answers are given. */
    private fun walk(
        state: PlacementCheckState,
        limit: Int = 100,
        answer: (PlacementCheckState) -> String,
    ): PlacementCheckState {
        var s = state
        repeat(limit) { if (!s.finished) s = check.answer(s, answer(s)) }
        return s
    }

    private fun knowing(s: PlacementCheckState) = target.getValue(s.probe!!.cardId)

    @Test
    fun theCheckStartsOnTheBaselinesLastShelf() {
        assertEquals("s02", check.open("s02", seed = 1).probe!!.area)
    }

    @Test
    fun twoKnownWordsPassAShelf() {
        val passed = walk(check.open(null, seed = 1), limit = 2, answer = ::knowing)
        assertEquals("s01", passed.throughArea)
        assertEquals("s02", passed.probe!!.area)
    }

    @Test
    fun aCheckCanRaiseTheBaseline() {
        val raised = walk(check.open("s04", seed = 1), answer = ::knowing)
        assertTrue(raised.finished)
        assertTrue(raised.throughArea!! > "s04")
    }

    @Test
    fun aCheckCanLowerTheBaseline() {
        val lowered = walk(check.open("s06", seed = 1)) { "" }
        assertTrue(lowered.finished)
        assertTrue((lowered.throughArea ?: "") < "s06")
    }

    /** Passing the baseline and then failing the shelf above settles on the baseline. */
    @Test
    fun theWalkStopsWhereItTurnsBack() {
        val settled = walk(check.open("s05", seed = 1)) { if (it.probe!!.area == "s05") knowing(it) else "" }
        assertTrue(settled.finished)
        assertEquals("s05", settled.throughArea)
    }

    /** One of each asks a third, which decides the shelf. */
    @Test
    fun aSplitAsksAThirdWord() {
        var s = check.open(null, seed = 1)
        s = check.answer(s, knowing(s))
        s = check.answer(s, "")
        assertEquals("s01", s.probe!!.area)
        s = check.answer(s, knowing(s))
        assertEquals("s01", s.throughArea)
    }

    @Test
    fun aForgivenSlipIsKnown() {
        val s = check.open(null, seed = 1)
        val slipped = check.answer(s, knowing(s).replaceFirst("kitabu", "kitaabu"))
        assertTrue(slipped.verdict!!.known)
    }

    @Test
    fun aWrongWordIsAMissShowingTheAnswer() {
        val s = check.open(null, seed = 1)
        val missed = check.answer(s, "nyumba")
        assertFalse(missed.verdict!!.known)
        assertEquals(knowing(s), missed.verdict!!.answer)
    }

    @Test
    fun aWalkOutOfWordsStillClimbingKnowsAtLeastThatMuch() {
        val capped = walk(check.open(null, seed = 1), answer = ::knowing)
        assertTrue(capped.finished && capped.capped)
    }

    /** The last shelf is never placed, so a check from near the end stops before it. */
    @Test
    fun theLastShelfIsNeverAsked() {
        val ended = walk(check.open("s10", seed = 1), answer = ::knowing)
        assertEquals("s11", ended.throughArea)
        assertNull(ended.probe)
    }

    @Test
    fun theSameSeedAsksTheSameDistinctWords() {
        val asked = { seed: Long ->
            var s = check.open(null, seed)
            val ids = mutableListOf<String>()
            repeat(6) { ids += s.probe!!.cardId; s = check.answer(s, if (ids.size % 3 == 2) "" else knowing(s)) }
            ids
        }
        assertEquals(asked(7), asked(7))
        assertEquals(asked(7).size, asked(7).toSet().size)
    }
}

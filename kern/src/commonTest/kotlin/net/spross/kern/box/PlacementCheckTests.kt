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

/** The check that searches the ladder from a baseline: what passes a shelf, where the check lands, and where it stops. */
class PlacementCheckTests {

    /** [shelves] shelves (s001, s002, …) of three words, each target spelled out in letters so a slip has room. */
    private class Ladder(shelves: Int) {
        val cards: List<Card> = (0 until shelves * 3).map { n ->
            Card(
                id = "c$n", kind = CardKind.Noun, area = "s" + (n / 3 + 1).toString().padStart(3, '0'),
                emoji = null, seedIndex = n, components = emptyList(),
                source = Realization("de", "bedeutung" + letters(n)),
                target = Realization("sw", "kitabu" + letters(n)),
            )
        }
        val target = cards.associate { it.id to it.target.text }
        /** Groups of three shelves, the first three ending the levels in turn. */
        val ladder = PlacementLadder(
            cards,
            cards.map { it.area }.distinct().chunked(3).mapIndexed { i, areas ->
                Box.group("g$i", *areas.toTypedArray(), level = PlacementLevel.entries.drop(1).getOrNull(i))
            },
        )
        val check = PlacementCheck(
            cards,
            target = LanguageInfo("sw", "Kiswahili", "Swahili", "🇹🇿"),
            source = LanguageInfo("de", "Deutsch", "German", "🇩🇪"),
        )

        fun knowing(s: PlacementCheckState) = target.getValue(s.probe!!.cardId)

        /** Answers every word the check asks with [answer] until it finishes or [limit] answers are given. */
        fun walk(state: PlacementCheckState, limit: Int = 100, answer: (PlacementCheckState) -> String): PlacementCheckState {
            var s = state
            repeat(limit) { if (!s.finished) s = check.answer(s, answer(s), Box.day1) }
            return s
        }

        private fun letters(n: Int): String = "${'a' + n / 676}${'a' + n / 26 % 26}${'a' + n % 26}"
    }

    private val twelve = Ladder(12)
    private val check = twelve.check
    private val basics = twelve.ladder.floor(PlacementLevel.Basics)

    @Test
    fun theCheckStartsOnTheBaselinesLastShelf() {
        assertEquals(basics, check.open(basics, seed = 1).probe!!.area)
    }

    @Test
    fun everyAnswerMissedPlacesNothing() {
        val missed = twelve.walk(check.open(basics, seed = 1)) { "" }
        assertTrue(missed.finished && !missed.capped)
        assertNull(missed.throughArea)
    }

    /** The last shelf is never placed, so the check climbs to the one before it. */
    @Test
    fun everyAnswerKnownClimbsToTheLastPlaceableShelf() {
        val known = twelve.walk(check.open(basics, seed = 1), answer = twelve::knowing)
        assertTrue(known.finished && !known.capped)
        assertEquals("s011", known.throughArea)
    }

    /** From below or above, the check lands on the last shelf the learner knows. */
    @Test
    fun aLearnerIsPlacedWhereTheirKnowledgeEnds() {
        val learner = { s: PlacementCheckState -> if (s.probe!!.area <= "s004") twelve.knowing(s) else "" }
        for (level in listOf(PlacementLevel.Basics, PlacementLevel.Comfortable)) {
            val placed = twelve.walk(check.open(twelve.ladder.floor(level), seed = 1), answer = learner)
            assertEquals("s004", placed.throughArea, "from $level")
        }
    }

    /** One of each asks a third, which decides the shelf. */
    @Test
    fun aSplitAsksAThirdWord() {
        var s = check.open(null, seed = 1)
        s = check.answer(s, twelve.knowing(s), Box.day1)
        s = check.answer(s, "", Box.day1)
        assertEquals("s001", s.probe!!.area)
        s = check.answer(s, twelve.knowing(s), Box.day1)
        assertEquals("s001", s.throughArea)
    }

    /** A ladder too long to search within the cap stops at the cap, knowing at least what it passed. */
    @Test
    fun aCheckOutOfWordsKnowsAtLeastWhatItPassed() {
        val long = Ladder(1 shl (PlacementCheck.MAX_WORDS / PlacementCheck.MAX_ASKED + 1))
        val splitting = { s: PlacementCheckState -> if (s.asked == 1) "" else long.knowing(s) }
        val capped = long.walk(long.check.open(null, seed = 1), answer = splitting)
        assertTrue(capped.finished && capped.capped)
        assertTrue(capped.wordsAsked <= PlacementCheck.MAX_WORDS)
        assertTrue(capped.throughArea != null)
    }

    /** Every first answer is kept across shelves, for the placement to book. */
    @Test
    fun theCheckKeepsEveryAnswer() {
        val walked = twelve.walk(check.open(basics, seed = 1), answer = twelve::knowing)
        assertEquals(walked.wordsAsked, walked.answers.size)
        assertTrue(walked.answers.all { it.known })
    }

    @Test
    fun aForgivenSlipIsKnown() {
        val s = check.open(null, seed = 1)
        val slipped = check.answer(s, twelve.knowing(s).replaceFirst("kitabu", "kitaabu"), Box.day1)
        assertTrue(slipped.verdict!!.known)
    }

    @Test
    fun aWrongWordIsAMissShowingTheAnswer() {
        val s = check.open(null, seed = 1)
        val missed = check.answer(s, "nyumba", Box.day1)
        assertFalse(missed.verdict!!.known)
        assertEquals(twelve.knowing(s), missed.verdict.answer)
    }

    @Test
    fun theSameSeedAsksTheSameDistinctWords() {
        val asked = { seed: Long ->
            var s = check.open(null, seed)
            val ids = mutableListOf<String>()
            repeat(6) { ids += s.probe!!.cardId; s = check.answer(s, if (ids.size % 3 == 2) "" else twelve.knowing(s), Box.day1) }
            ids
        }
        assertEquals(asked(7), asked(7))
        assertEquals(asked(7).size, asked(7).toSet().size)
    }
}

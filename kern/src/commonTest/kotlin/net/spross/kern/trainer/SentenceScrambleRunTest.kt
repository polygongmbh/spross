package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.TurnFeedback

/** The sentence run: what a placement is worth, and which orders count. */
class SentenceScrambleRunTest {

    private val words = listOf(
        ScrambleFixture.word("mouse", "Maus", seed = 1),
        ScrambleFixture.word("run", "laufen", seed = 2),
    )

    private val phrases = listOf(
        ScrambleFixture.phrase("runs", "die Maus läuft.", listOf("mouse", "run"), seed = 10),
        ScrambleFixture.phrase("sleeps", "die Maus schläft dort.", listOf("mouse", "run"), seed = 11),
        ScrambleFixture.phrase("eats", "die Maus frisst.", listOf("mouse", "run"), seed = 12),
        ScrambleFixture.phrase("waits", "die Maus wartet hier.", listOf("mouse", "run"), seed = 13),
        ScrambleFixture.phrase("slow", "die Maus läuft sehr langsam.", listOf("mouse", "run"), seed = 14),
        ScrambleFixture.phrase("asks", "läuft die Maus?", listOf("mouse", "run"), seed = 15),
    )

    /** Two phrases to a band: three Sprossen over the six phrases. */
    private val report = SentenceScrambleAvailability.report(ScrambleFixture.box(words + phrases)).copy(bandSize = 2)

    private fun open() = SentenceScrambleRun.openAt(SentenceScrambleRunConfig(report), 1, Random(5))

    private fun answered(state: SentenceScrambleRunState, correctly: Boolean = true) =
        reduce(arrange(state, correctly), SentenceScrambleIntent.ConfirmPending).state

    private fun reduce(
        state: SentenceScrambleRunState,
        intent: SentenceScrambleIntent,
        seed: Int = 11,
    ) = SentenceScrambleRun.reduce(state, intent, Random(seed))

    /** Place every atom in the order the phrase was authored in. */
    private fun arrange(state: SentenceScrambleRunState, correctly: Boolean): SentenceScrambleRunState {
        val task = assertNotNull(state.task)
        val order = task.canonical.let { if (correctly) it else it.reversed() }
        return order.fold(state) { carried, atom ->
            reduce(carried, SentenceScrambleIntent.PlaceAtom(task.shuffled.indexOfFirst { it.id == atom.id })).state
        }
    }

    /** Committing the last atom IS the answer; a right arrangement books it and arms the beat. */
    @Test
    fun thePlacementThatCompletesTheArrangementIsTheAnswer() {
        var state = open()
        val task = assertNotNull(state.task)
        state = reduce(state, SentenceScrambleIntent.PlaceAtom(task.shuffled.indexOfFirst { it.id == 0 }))
            .state
        assertEquals(TurnFeedback.Neutral, state.feedback, "an incomplete arrangement decides nothing")

        val done = arrange(open(), correctly = true)
        assertEquals(TurnFeedback.Correct, done.feedback)
    }

    /** A wrong order opens the card on the authored one rather than waiting to be permuted. */
    @Test
    fun aWrongArrangementRevealsTheAuthoredOrder() {
        val wrong = arrange(open(), correctly = false)
        assertEquals(TurnFeedback.Revealed, wrong.feedback)
        val booked = reduce(wrong, SentenceScrambleIntent.ConfirmPending).state
        assertEquals(listOf(AnswerOutcome.Wrong), booked.outcomes)
    }

    /** An atom can be taken back while the arrangement is still the learner's to give. */
    @Test
    fun anAtomComesBackWhileTheArrangementIsOpen() {
        var state = open()
        val task = assertNotNull(state.task)
        state = reduce(state, SentenceScrambleIntent.PlaceAtom(0)).state
        state = reduce(state, SentenceScrambleIntent.PlaceAtom(1)).state
        assertTrue(state.isPlaced(0))
        state = reduce(state, SentenceScrambleIntent.ReturnAtom(0)).state
        assertFalse(state.isPlaced(0))
        assertEquals(listOf(task.shuffled[1]), state.placedAtoms)
    }

    /** The ladder climbs band by band and ends on its summary once the top band is answered out. */
    @Test
    fun aLadderAnsweredOutEndsTheRun() {
        var state = open()
        repeat(phrases.size + 2) {
            if (state.finished) return@repeat
            state = answered(state)
        }
        assertTrue(state.finished)
    }

    // MARK: - What the store keeps

    /** An alternative word order from `orders` is accepted but flags [alternativeMatch]. */
    @Test
    fun anAlternativeOrderIsAcceptedAndFlagged() {
        val canonical = listOf(ScrambleAtom(0, "gehen"), ScrambleAtom(1, "Sie"), ScrambleAtom(2, "geradeaus"))
        val placed = listOf(canonical[1], canonical[0], canonical[2])
        val altAtoms = listOf(ScrambleAtom(0, "Sie"), ScrambleAtom(1, "gehen"), ScrambleAtom(2, "geradeaus"))
        assertFalse(ScrambleGrading.matchesCanonical(placed, canonical))
        assertTrue(ScrambleGrading.isSolved(placed, canonical, listOf(altAtoms)))

        val ordered = words + listOf(
            ScrambleFixture.phrase("formal", "Gehen Sie geradeaus.",
                listOf("mouse"), seed = 20, orders = listOf("Sie gehen geradeaus.")),
        )
        val report = SentenceScrambleAvailability.report(ScrambleFixture.box(ordered))
        val phrase = report.phrases.single { it.card.id == "formal" }
        assertEquals(1, phrase.alternativeOrders.size)
    }

    /** A phrase with one comma accepts its halves swapped, marks staying at the sentence's edges. */
    @Test
    fun aSingleCommaSwapsItsHalves() {
        fun swapped(text: String) = ScrambleCommaSwap.of(ScrambleTokenizer.atoms(text))?.let(ScrambleTokenizer::joined)
        assertEquals("help me, Mom!", swapped("Mom, help me!"))
        assertNull(swapped("Wait, think, go!"))
    }

    /** An order is authored plain, yet it must land on the chips the learner is dealt, stress marks and all. */
    @Test
    fun anOrderMapsOntoTheChipsWithTheirStress() {
        val ordered = words + listOf(
            ScrambleFixture.phrase("stress", "Мамо́, допоможи́ мені́!", listOf("mouse"), seed = 21,
                orders = listOf("Мамо, мені допоможи!")),
        )
        val report = SentenceScrambleAvailability.report(ScrambleFixture.box(ordered))
        assertEquals(2, report.phrases.single { it.card.id == "stress" }.alternativeOrders.size)
    }
}

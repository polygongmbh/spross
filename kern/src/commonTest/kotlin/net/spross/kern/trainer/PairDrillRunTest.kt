package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.session.AlmostReason
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.TurnFeedback
import net.spross.kern.trainer.CountryRunFixture.content
import net.spross.kern.trainer.CountryRunFixture.open

/**
 * The pair drill run both the atlas and the calendar step through ([PairDrillRun]): what an
 * intent does, what the ramp does with an answer, and what a close leaves behind — driven on
 * the one-country atlas, whose Sprosse 1 holds a single question.
 *
 * The verdicts are [TypedDrillVerdictsTest]'s and the booking [LadderStandingTest]'s; what each
 * drill grades and asks is its own test's.
 */
class PairDrillRunTest {

    private fun PairDrillRunState<CountryDrillTask>.reduce(intent: PairDrillIntent) =
        CountryDrillRun.reduce(this, intent, Random(7))

    /** The run stepped by one whole answer, the way the platform steps it. */
    private fun PairDrillRunState<CountryDrillTask>.answered(text: String) =
        reduce(PairDrillIntent.Submit(text)).state.reduce(PairDrillIntent.ConfirmPending).state

    private fun PairDrillRunState<CountryDrillTask>.missed() =
        reduce(PairDrillIntent.Reveal).state.reduce(PairDrillIntent.ConfirmPending).state

    private fun PairDrillRunState<CountryDrillTask>.closed() = CountryDrillRun.close(this, standingRecord = 0)

    // MARK: - The shared pricing

    /** Fast is earned by having STOOD on the top Sprosse: the app keeps the highest any run reached. */
    @Test
    fun fastIsOfferedOnlyOnceTheTopSprosseHasBeenReached() {
        assertFalse(PairDrill.fastUnlocked(bestSprosse = 3, top = 6))
        assertTrue(PairDrill.fastUnlocked(bestSprosse = 6, top = 6))
    }

    // MARK: - Where a run opens

    @Test
    fun aRunOpensOnTheFirstSprosseWithAQuestionStanding() {
        val run = CountryDrillRun.open(CountryRunFixture.config(), Random(7))
        assertEquals(1, run.sprosse)
        assertTrue(run.owesAnswer)
    }

    // MARK: - What a typed answer earns

    /** A keystroke reaches the live approve. */
    @Test
    fun aKeystrokeIsGradedForTheLiveApprove() {
        val finished = open().reduce(PairDrillIntent.InputChanged("Ujerumani"))
        assertEquals(TurnFeedback.Correct, finished.state.feedback)
    }

    /** A check reaches the verdict ladder with the drill's own grade: a slip holds on the proper spelling. */
    @Test
    fun aCheckIsGradedByTheDrill() {
        val slip = open().reduce(PairDrillIntent.Submit("Ujerumami"))
        assertEquals(TurnFeedback.Almost("Ujerumani", AlmostReason.Typo), slip.state.feedback)
    }

    @Test
    fun aRevealBooksAMiss() {
        assertEquals(listOf(AnswerOutcome.Wrong), open().missed().outcomes)
    }

    // MARK: - The ramp

    /** A Sprosse's clean wins carry the run, and the question moves on with each booking; Fast spends one. */
    @Test
    fun cleanWinsCarryTheRunAndFastSpendsOne() {
        var run = open(sprosse = 5)
        repeat(PairDrill.WINS_TO_ADVANCE) { run = run.answered(run.task.display) }
        assertEquals(6, run.sprosse)
        assertTrue(run.owesAnswer, "the next question is up, not the last one's verdict")

        val fast = open(fast = true, sprosse = 5)
        assertEquals(6, fast.answered(fast.task.display).sprosse)
    }

    // MARK: - Asking each question once

    /**
     * The Sprosse the fixture opens on holds ONE question, so answering it right leaves the
     * Sprosse with nothing: the run climbs past it rather than asking it again.
     */
    @Test
    fun aSprosseWithNothingLeftToAskIsClimbedPast() {
        val run = open().answered("Ujerumani")
        assertEquals(2, run.sprosse)
        assertFalse(run.task.kind == CountryTaskKind.CountryName && run.task.id == "germany")
    }

    /** A slip and a miss both leave the question in the pool — only a clean answer retires it. */
    @Test
    fun onlyACleanAnswerRetiresAQuestion() {
        assertEquals(1, open().answered("Ujerumami").sprosse)
        assertEquals(1, open().missed().sprosse)
    }

    /** A whole ladder answered out ends the run, each question asked once. */
    @Test
    fun aLadderAnsweredOutEndsTheRun() {
        var run = open(sprosse = CountryDrill.MAX_SPROSSE)
        val asked = mutableSetOf<String>()
        while (!run.finished) {
            asked += DrillSolved.key(run.task)
            run = run.answered(run.task.display)
        }
        assertEquals(CountryDrill.tasks(content, CountryDrill.MAX_SPROSSE).size, asked.size)
    }

    // MARK: - Leaving

    /** What a close files is keyed by the drill and the pair, in the direction it ran. */
    @Test
    fun aCloseFilesUnderTheDrillsOwnPairKey() {
        val bookings = open().answered("Ujerumani").closed().bookings()
        val key = CountryDrill.storageKey("de", "sw")
        assertEquals(mapOf(key to 2), bookings.sprossen)
        assertEquals(setOf(NumbersMode.clearedKey(key, false)), bookings.cleared.keys)
    }
}

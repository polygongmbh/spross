package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.session.AdvanceBeat
import net.spross.kern.session.AlmostReason
import net.spross.kern.session.Cue
import net.spross.kern.session.Match
import net.spross.kern.session.TurnFeedback

/**
 * The verdict ladder every typed drill climbs, pinned once here;
 * the run tests check only that their intents reach it.
 */
class TypedDrillVerdictsTest {

    private val almost = TurnFeedback.Almost("Ujerumani", AlmostReason.Typo)

    // MARK: - A keystroke

    /** Finishing the answer IS the answer: it approves itself on the live beat. */
    @Test
    fun anExactAnswerApprovesLive() {
        val verdict = assertNotNull(TypedDrillVerdicts.typed(TurnFeedback.Neutral) { true })
        assertEquals(TurnFeedback.Correct, verdict.feedback)
        assertTrue(DrillEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Live)) in verdict.effects)
    }

    // MARK: - A submit and a look-up

    @Test
    fun anExactSubmitArmsTheExplicitBeat() {
        val verdict = TypedDrillVerdicts.submit(Match.Exact)
        assertEquals(TurnFeedback.Correct, verdict.feedback)
        assertTrue(DrillEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Explicit)) in verdict.effects)
    }

    /** A slip holds on its spelling for the tap it waits on. */
    @Test
    fun aSlipHoldsAlmostWithoutABeat() {
        val verdict = TypedDrillVerdicts.submit(Match.Typo("Ujerumani"))
        assertEquals(almost, verdict.feedback)
        assertTrue(verdict.effects.none { (it as? DrillEffect.Cued)?.cue is Cue.ArmAdvance })
    }

    /** A refusal reveals, and carries the entry the answer really named where there is one. */
    @Test
    fun aRefusalRevealsAndNamesWhatTheAnswerWas() {
        val other = Match.OtherWord("Uhispania", listOf("Spanien"))
        val named = TypedDrillVerdicts.submit(other)
        assertEquals(TurnFeedback.Revealed, named.feedback)
        assertEquals(other, named.otherWord)
    }

    // MARK: - What the ramp books

    /** The confirming tap books a clean win, a held slip, or a reveal as a miss. */
    @Test
    fun theConfirmingTapBooksWhatTheTurnShows() {
        assertEquals(DrillBooking(correct = true, clean = true), TypedDrillVerdicts.confirmed(TurnFeedback.Correct))
        assertEquals(DrillBooking(correct = true, clean = false), TypedDrillVerdicts.confirmed(almost))
        assertEquals(DrillBooking(correct = false, clean = true), TypedDrillVerdicts.confirmed(TurnFeedback.Revealed))
        assertNull(TypedDrillVerdicts.confirmed(TurnFeedback.Neutral))
    }

    /** The beat only ever arms on a clean answer, so nothing else may ride it. */
    @Test
    fun anElapsedBeatBooksOnlyACleanAnswer() {
        assertEquals(DrillBooking(correct = true, clean = true), TypedDrillVerdicts.elapsed(TurnFeedback.Correct))
        assertNull(TypedDrillVerdicts.elapsed(almost))
    }
}

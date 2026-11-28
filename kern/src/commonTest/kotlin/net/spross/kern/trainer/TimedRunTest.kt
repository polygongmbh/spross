package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.session.AnswerControls
import net.spross.kern.session.Cue
import net.spross.kern.session.ToneKind
import net.spross.kern.session.TurnFeedback

/** A challenge against the clock: scored by the Sprosse each clean answer stood on, ended by [NumbersIntent.TimeUp]. */
class TimedRunTest {

    private val challenge = requireNotNull(
        NumbersChallenge.create(NumbersMode(NumbersExercise.Counting, "de"), Random(5)),
    )

    /** The run standing on script question [index]. */
    private fun at(index: Int) = challenge.open().copy(current = challenge.tasks[index].drawn, index = index)
        .let { it.copy(sprossen = it.sprossen + (NumbersExercise.Counting to challenge.tasks[index].sprosse)) }

    private fun NumbersRunState.send(intent: NumbersIntent) = NumbersRun.reduce(this, intent, null, Random(9)).state

    private fun NumbersRunState.answered() = send(NumbersIntent.Submit(currentTask.display))

    private fun NumbersRunState.missed() = send(NumbersIntent.Reveal)

    @Test
    fun aCleanAnswerScoresTheSprosseItWasAskedAt() {
        val late = at(6)
        assertEquals(challenge.tasks[6].sprosse, late.answered().score)
        assertEquals(0, late.missed().score, "a miss scores nothing")
    }

    @Test
    fun aLongerNumberEarnsMoreTimeAndAMissOrAnAlmostEarnsNone() {
        fun asking(prompt: String) = NumbersTask(NumbersReading.Cardinal, "de", prompt = prompt, accepted = listOf("x"), display = "x")
        val short = asking("7")
        val long = asking("4738")
        assertTrue(
            TimedRun.bonusSeconds(long, correct = true, clean = true) >
                TimedRun.bonusSeconds(short, correct = true, clean = true),
        )
        assertEquals(0, TimedRun.bonusSeconds(long, correct = false, clean = true), "a miss earns nothing")
        assertEquals(0, TimedRun.bonusSeconds(long, correct = true, clean = false), "an almost earns nothing")
        val run = at(4)
        assertTrue(run.answered().earnedSeconds > 0, "a clean answer in the run earns time")
        assertEquals(0, run.missed().earnedSeconds, "a miss in the run earns nothing")
    }

    /** Nothing is shown, so nothing waits: right, wrong and skipped alike ask the next question at once. */
    @Test
    fun aChallengeBooksEveryAnswerTheMomentItIsGraded() {
        val run = at(3)
        for ((intent, tone) in listOf(
            NumbersIntent.Submit(run.currentTask.display) to ToneKind.Correct,
            NumbersIntent.InputChanged(run.currentTask.display) to ToneKind.Correct,
            NumbersIntent.Submit("nichts") to ToneKind.Wrong,
            NumbersIntent.Submit("") to ToneKind.Wrong,
        )) {
            val step = NumbersRun.reduce(run, intent, null, Random(9))
            assertEquals(run.index + 1, step.state.index, "$intent")
            assertEquals(TurnFeedback.Neutral, step.state.feedback, "$intent")
            assertTrue(DrillEffect.Cued(Cue.Tone(tone)) in step.effects, "$intent")
        }
        assertEquals(1, run.send(NumbersIntent.Submit("nichts")).done)
    }

    @Test
    fun aChallengeShowsNoHintNoGlossAndSaysNoAnswer() {
        val run = at(0)
        assertNull(run.question.hint)
        assertNull(run.question.closing.note)
        assertNull(run.answerSaying)
        assertEquals(AnswerControls.Primary.SubmitOrSkip, run.controls.primary)
    }

    @Test
    fun timeUpEndsOnlyAChallenge() {
        assertTrue(at(0).send(NumbersIntent.TimeUp).finished)
        val plain = NumbersRun.open(NumbersMode(NumbersExercise.Counting, "de"), 0, emptyMap(), Random(5))
        assertFalse(plain.send(NumbersIntent.TimeUp).finished)
    }

    @Test
    fun aChallengeOffersNeitherTheLookUpNorAnEarlyFinish() {
        val twoMisses = at(0).missed().send(NumbersIntent.Reveal)
        assertFalse(twoMisses.offersLookUp)
        assertFalse(twoMisses.offersFinish)
    }
}

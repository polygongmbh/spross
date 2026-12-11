package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
    fun aCleanAnswerEarnsTimeAndAMissNone() {
        val run = at(4)
        assertTrue(run.answered().earnedSeconds > 0, "a clean answer in the run earns time")
        assertEquals(0, run.missed().earnedSeconds, "a miss in the run earns nothing")
    }

    /** Nothing is shown, so nothing waits: right, wrong and skipped alike ask the next question at once. */
    @Test
    fun aChallengeBooksEveryAnswerTheMomentItIsGraded() {
        val run = at(3)
        for (intent in listOf(NumbersIntent.Submit(run.currentTask.display), NumbersIntent.Submit("nichts"), NumbersIntent.Submit(""))) {
            assertEquals(run.index + 1, run.send(intent).index, "$intent")
        }
    }

    @Test
    fun timeUpEndsTheChallenge() {
        assertTrue(at(0).send(NumbersIntent.TimeUp).finished)
    }
}

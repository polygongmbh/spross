package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.LanguageInfo
import net.spross.kern.session.AdvanceBeat
import net.spross.kern.session.AlmostReason
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.Cue
import net.spross.kern.session.Match
import net.spross.kern.session.TurnFeedback

/**
 * What an answer does to a slot run: how it is graded, what it moves on the ramp, what the
 * almost rules cost it, when the run offers its way out, and what a close leaves behind.
 *
 * The ladder itself (`DrillUnlocks`, `DrillRamp`) is pinned by `DrillProgressionTests` and the
 * selection by `NumbersModeTest`; what is asserted here is the RUN that steps through them.
 */
class NumbersRunTest {

    private val de = LanguageInfo(code = "de", name = "Deutsch", englishName = "German", flag = "🇩🇪")

    /** The strictness every drill grades with: no article leniency. */
    private val normalizer = AnswerNormalizer(de, articleLeniency = false)

    private fun numbers(language: String = "de") = NumbersMode(NumbersExercise.Counting, language)

    private fun reduce(state: NumbersRunState, intent: NumbersIntent, rng: Random) =
        NumbersRun.reduce(state, intent, normalizer, rng)

    private fun answerRight(state: NumbersRunState, rng: Random): NumbersRunState {
        val answer = state.currentTask.accepted.first()
        val submitted = reduce(state, NumbersIntent.Submit(answer), rng).state
        return reduce(submitted, NumbersIntent.ConfirmPending, rng).state
    }

    private fun miss(state: NumbersRunState, rng: Random): NumbersRunState {
        val revealed = reduce(state, NumbersIntent.Reveal, rng).state
        return reduce(revealed, NumbersIntent.ConfirmPending, rng).state
    }

    // MARK: - The draw

    @Test
    fun everyRunStartsAtSprosseOneHoweverFarTheLearnerHasClimbed() {
        val mode = NumbersMode(listOf(NumbersExercise.Counting, NumbersExercise.Clock), "de", emptySet())
        val climbed = mapOf("Counting.de" to 6, "Clock.de" to 4)
        val state = NumbersRun.open(mode, 0, climbed, Random(11))
        assertEquals(mapOf(NumbersExercise.Counting to 1, NumbersExercise.Clock to 1), state.sprossen)
    }

    @Test
    fun aRunOpenedAtGivenSprossenStandsThereClampedToTheLadder() {
        val mode = NumbersMode(listOf(NumbersExercise.Counting, NumbersExercise.Clock), "de", emptySet())
        val forced = NumbersRun.openAt(mode, mapOf(NumbersExercise.Counting to 4), 0, emptyMap(), Random(7))
        assertEquals(4, forced.sprossen[NumbersExercise.Counting])
        assertEquals(1, forced.sprossen[NumbersExercise.Clock]) // left out of the map
        assertEquals(0, forced.done)

        val ceiling = mode.maxSprosse(NumbersExercise.Counting)
        val beyond = NumbersRun.openAt(mode, mapOf(NumbersExercise.Counting to ceiling + 40), 0, emptyMap(), Random(7))
        assertEquals(ceiling, beyond.sprossen[NumbersExercise.Counting])
    }

    // MARK: - Grading

    /**
     * A reversed task reuses the forward path unchanged: the accepted set already carries the
     * notation twins, and a digit-bearing word grades exact-only, so no separator forgives a
     * different time.
     */
    @Test
    fun aReversedTaskGradesThroughTheSameNormalizer() {
        val clock = Numbers.reversed(Numbers.clock(18, 5, "de"))
        assertEquals(Match.Exact, NumbersRun.grade("18:05", clock, normalizer))
        assertEquals(Match.Wrong, NumbersRun.grade("18:06", clock, normalizer))

        val number = Numbers.reversed(Numbers.number(12345, "de"))
        assertEquals(Match.Exact, NumbersRun.grade("12345", number, normalizer))
        // The grouped form is written with a narrow no-break space; an ordinary one still matches.
        assertEquals(Match.Exact, NumbersRun.grade("12 345", number, normalizer))
    }

    /**
     * "son las nueve" is both a finished answer and the first half of a longer one — a field
     * that confirms itself on the shorter reading takes the fuller answer away.
     */
    @Test
    fun anAnswerStillGrowingIntoALongerOneDoesNotConfirmItself() {
        val task = NumbersTask(
            kind = NumbersReading.Clock,
            language = "es",
            prompt = "21:00",
            accepted = listOf("son las nueve de la noche", "son las nueve"),
            display = "son las nueve de la noche",
        )
        assertTrue(NumbersRun.stillGrowing("son las nueve", task))
        // The reading the reveal TEACHES always confirms on its own.
        assertFalse(NumbersRun.stillGrowing("son las nueve de la noche", task))
        assertFalse(NumbersRun.stillGrowing("", task))
    }

    @Test
    fun finishingTheWordIsTheAnswerAndEditingItBackWithdrawsTheApproval() {
        val rng = Random(31)
        val state = NumbersRun.open(numbers(), 0, emptyMap(), rng)
        val answer = state.currentTask.accepted.first()
        val live = reduce(state, NumbersIntent.InputChanged(answer), rng)
        assertEquals(TurnFeedback.Correct, live.state.feedback)
        assertTrue(DrillEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Live)) in live.effects)

        val edited = reduce(live.state, NumbersIntent.InputChanged(answer.dropLast(1)), rng)
        assertEquals(TurnFeedback.Neutral, edited.state.feedback)
        assertTrue(DrillEffect.Cued(Cue.CancelAdvance) in edited.effects)
    }

    // MARK: - The ramp inside a run

    @Test
    fun cleanWinsClimbTheRunsExerciseAndAMissStepsItBack() {
        val rng = Random(7)
        var state = NumbersRun.open(numbers(), 0, emptyMap(), rng)
        repeat(numbers().winsToAdvance) { state = answerRight(state, rng) }
        assertEquals(2, state.currentSprosse)

        state = miss(state, rng)
        assertEquals(1, state.currentSprosse)
    }

    /**
     * A look-up while the answer is still owed books the task almost: the answer streak carries on, the
     * Sprosse banks nothing. After the answer is in, nothing is owed and reading is free.
     */
    @Test
    fun readingTheReferenceWhileTheAnswerIsOwedCostsTheSprosse() {
        val rng = Random(13)
        var state = NumbersRun.open(numbers(), 0, emptyMap(), rng)
        assertTrue(state.offersLookUp)
        state = reduce(state, NumbersIntent.LookUp, rng).state
        assertTrue(state.hintUsed)

        val submitted = reduce(state, NumbersIntent.Submit(state.currentTask.accepted.first()), rng)
        assertEquals(TurnFeedback.Correct, submitted.state.feedback)
        val booked = reduce(submitted.state, NumbersIntent.ConfirmPending, rng).state
        assertEquals(listOf(AnswerOutcome.Almost), booked.outcomes)
        assertEquals(1, booked.currentSprosse)
        assertEquals(0, booked.winsAtSprosse[NumbersExercise.Counting])
        assertEquals(1, booked.answerStreak, "almost extends the streak")

        val revealed = reduce(NumbersRun.open(numbers(), 0, emptyMap(), rng), NumbersIntent.Reveal, rng).state
        assertFalse(reduce(revealed, NumbersIntent.LookUp, rng).state.hintUsed)
    }

    /** A slip pauses instead of moving on, and the tap that ends the pause books it almost. */
    @Test
    fun aSlipHoldsTheAnswerAndBooksAlmost() {
        val rng = Random(19)
        val state = NumbersRun.open(numbers(), 0, emptyMap(), rng)
        val held = state.copy(feedback = TurnFeedback.Almost("sieben", AlmostReason.Typo))
        assertTrue(held.answerAccepted)
        val booked = reduce(held, NumbersIntent.ConfirmPending, rng).state
        assertEquals(listOf(AnswerOutcome.Almost), booked.outcomes)
        assertEquals(1, booked.currentSprosse)
    }

    /** A miss reveals; a drill has no "Wusste ich", so confirming it simply counts as a miss. */
    @Test
    fun aRevealedAnswerCarriesTheCardAndBooksAMiss() {
        val rng = Random(23)
        val state = NumbersRun.open(numbers(), 0, emptyMap(), rng)
        val revealed = reduce(state, NumbersIntent.Reveal, rng)
        assertTrue(revealed.state.showsAnswer)
        // Nothing typed is the same ask, so the check button and Enter agree.
        assertEquals(revealed.state, reduce(state, NumbersIntent.Submit("   "), rng).state)
        val booked = reduce(revealed.state, NumbersIntent.ConfirmPending, rng).state
        assertEquals(listOf(AnswerOutcome.Wrong), booked.outcomes)
    }

    // MARK: - Asking each prompt once

    /** A prompt answered right is retired: a run never comes back round to it. */
    @Test
    fun aPromptAnsweredRightIsNeverAskedAgain() {
        val rng = Random(41)
        var state = NumbersRun.open(NumbersMode(NumbersExercise.Clock, "de"), 0, emptyMap(), rng)
        val asked = mutableListOf<String>()
        repeat(20) {
            asked += state.currentTask.prompt
            state = answerRight(state, rng)
        }
        assertEquals(asked.size, asked.toSet().size, "a prompt came round twice: $asked")
    }

    /** A slip and a miss leave the prompt in the pool — only a clean answer retires it. */
    @Test
    fun onlyACleanAnswerRetiresAPrompt() {
        val rng = Random(43)
        val state = NumbersRun.open(numbers(), 0, emptyMap(), rng)
        assertEquals(1, answerRight(state, rng).solved.size)
        assertTrue(miss(state, rng).solved.isEmpty())

        val hinted = reduce(state, NumbersIntent.LookUp, rng).state
        assertTrue(answerRight(hinted, rng).solved.isEmpty(), "a look-up books almost, not right")
    }

    /**
     * Ten single digits is the whole of the first numbers Sprosse, so a run that has answered
     * them all is carried past it rather than asked one of them again — and the Sprosse it is
     * carried to is a Sprosse it stood on.
     */
    @Test
    fun aSprosseWithNothingLeftToAskIsClimbedPast() {
        val rng = Random(47)
        val digits = (0L..9L).map { DrillSolved.key(NumbersExercise.Counting, Numbers.number(it, "de")) }
        val spent = NumbersRun.open(numbers(), 0, emptyMap(), rng).copy(core = DrillRunCore(solved = digits.toSet()))

        val next = answerRight(spent, rng)
        assertEquals(2, next.currentSprosse)
        assertEquals(2, next.currentTask.prompt.length, "the second Sprosse asks two digits")
    }

    // MARK: - The place-value hint

    @Test
    fun eachNumberLengthIsIntroducedOnceAndNeverOnAReversedTask() {
        val rng = Random(29)
        val forward = NumbersRun.open(numbers("sw"), 0, emptyMap(), rng).copy(
            current = DrawnTask(NumbersExercise.Counting, Numbers.number(347, "sw"), reversed = false),
            sprossen = mapOf(NumbersExercise.Counting to 3),
        )
        assertNotNull(forward.placeValueHint)

        // Booked once, the length is introduced and never hinted again.
        val submitted = NumbersRun.reduce(
            forward,
            NumbersIntent.Submit(forward.currentTask.accepted.first()),
            null,
            rng,
        ).state
        val booked = NumbersRun.reduce(submitted, NumbersIntent.ConfirmPending, null, rng).state
        assertNull(booked.copy(current = forward.current).placeValueHint)

        // A reversed prompt IS the reading, which already names the place.
        val back = forward.copy(
            current = DrawnTask(NumbersExercise.Counting, Numbers.reversed(Numbers.number(347, "sw")), reversed = true),
        )
        assertNull(back.placeValueHint)
    }

    @Test
    fun eachFormIsIntroducedOnceAndNeverOnAReversedTask() {
        val rng = Random(31)
        val task = Numbers.sampleForms("de", 1, 0, rng)
        val forward = NumbersRun.open(numbers("de"), 0, emptyMap(), rng).copy(
            current = DrawnTask(NumbersExercise.Forms, task, reversed = false),
        )
        assertNotNull(forward.formHint)

        val submitted = NumbersRun.reduce(forward, NumbersIntent.Submit(task.accepted.first()), null, rng).state
        val booked = NumbersRun.reduce(submitted, NumbersIntent.ConfirmPending, null, rng).state
        assertNull(booked.copy(current = forward.current).formHint)

        val back = forward.copy(current = DrawnTask(NumbersExercise.Forms, Numbers.reversed(task), reversed = true))
        assertNull(back.formHint)
    }
}

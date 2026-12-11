package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.model.CardKind
import net.spross.kern.session.AdvanceBeat
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.Cue
import net.spross.kern.session.Match
import net.spross.kern.session.TurnFeedback

/** The word run: what an answer is worth, and that it ends. */
class WordScrambleRunTest {

    private val cards = listOf(
        ScrambleFixture.word("window", "Fenster", seed = 1),
        ScrambleFixture.word("cook", "kochen", CardKind.Verb, seed = 2),
        ScrambleFixture.word("fast", "schnell", CardKind.Adjective, seed = 3),
        ScrambleFixture.word("rainbow", "Regenbogen", seed = 4),
        ScrambleFixture.word("bike", "Fahrrad", seed = 5, teaches = listOf("Velo"), accepts = listOf("Farrad")),
    ) + ScrambleFixture.filler(count = 11, letters = 8, fromSeed = 100)

    private fun config() = WordScrambleRunConfig(
        report = WordScrambleAvailability.report(ScrambleFixture.box(cards)),
        normalizer = ScrambleFixture.normalizer,
    )

    private fun open(sprosse: Int = 1, seed: Int = 4) =
        WordScrambleRun.openAt(config(), sprosse, Random(seed))

    private fun reduce(state: WordScrambleRunState, intent: WordScrambleIntent, seed: Int = 9) =
        WordScrambleRun.reduce(state, intent, Random(seed))

    /** A question standing on its own, for the rules that are about grading rather than the draw. */
    private fun task(cardId: String, display: String, accepted: List<String>) = WordScrambleTask(
        cardId = cardId,
        language = ScrambleFixture.TARGET,
        sprosse = 1,
        scrambled = WordScrambleMasking.scramble(display, Random(1)),
        accepted = accepted,
        display = display,
        gloss = "en-$cardId",
    )

    /** Finishing the word IS the answer: the live approve books it and arms the beat. */
    @Test
    fun aFinishedSpellingApprovesItself() {
        val state = open()
        val typed = reduce(state, WordScrambleIntent.InputChanged(state.task!!.display))
        assertEquals(TurnFeedback.Correct, typed.state.feedback)
        assertTrue(typed.effects.any { it == DrillEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Live)) })
    }

    /**
     * The letters handed over are the question, so the form they spell is the whole answer:
     * another word of the same card spells something else and is refused like any other word.
     */
    @Test
    fun onlyTheFormTheLettersSpellIsAccepted() {
        val config = config()
        val bike = task("bike", "Fahrrad", listOf("Fahrrad"))
        assertEquals(Match.Exact, WordScrambleRun.grade("Fahrrad", bike, config))
        assertEquals(Match.Wrong, WordScrambleRun.grade("Velo", bike, config), "a synonym is another word")
    }

    /**
     * The slips forgiven scale with the word: one on a short spelling, more on a long one.
     * A learner who mistypes twice in fifteen letters has read the letters; one who mistypes
     * twice in five has not.
     */
    @Test
    fun theTyposForgivenScaleWithTheWordsLength() {
        val config = config()
        val short = task("cook", "kochen", listOf("kochen"))
        assertEquals(Match.Typo("kochen"), WordScrambleRun.grade("kochem", short, config))
        assertEquals(Match.Wrong, WordScrambleRun.grade("kochemm", short, config))

        val long = task("speed", "Geschwindigkeit", listOf("Geschwindigkeit"))
        assertEquals(Match.Typo("Geschwindigkeit"), WordScrambleRun.grade("Geschwundigkeid", long, config))
    }

    /** A look-up is a miss. */
    @Test
    fun aRevealBooksAMiss() {
        val revealed = reduce(open(), WordScrambleIntent.Reveal).state
        assertEquals(TurnFeedback.Revealed, revealed.feedback)
        val booked = reduce(revealed, WordScrambleIntent.ConfirmPending).state
        assertEquals(listOf(AnswerOutcome.Wrong), booked.outcomes)
    }

    /** Answering the top Sprosse out ends the run. */
    @Test
    fun aLadderAnsweredOutEndsTheRun() {
        var state = open(sprosse = config().report.maxSprosse)
        repeat(cards.size + 1) {
            if (state.finished) return@repeat
            state = answer(state)
        }
        assertTrue(state.finished)
    }

    /** Answer whatever stands exactly, and book it. */
    private fun answer(state: WordScrambleRunState): WordScrambleRunState {
        val typed = reduce(state, WordScrambleIntent.Submit(assertNotNull(state.task).display)).state
        return reduce(typed, WordScrambleIntent.ConfirmPending).state
    }
}

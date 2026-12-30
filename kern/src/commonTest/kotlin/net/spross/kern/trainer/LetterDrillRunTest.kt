package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.LanguageInfo
import net.spross.kern.session.AdvanceBeat
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.CatalogAnswerGrader
import net.spross.kern.session.Cue
import net.spross.kern.session.Match
import net.spross.kern.session.TurnFeedback

/**
 * The letter run: which Sprosse it opens on, what a tile and a typed glyph earn, the
 * dictation verdict ladder, and what a close leaves behind (which is figures and nothing else
 * — D12, the drill books no review and keeps no record).
 *
 * The ladder, the draw and the ramp step are kern's own and pinned elsewhere; what is
 * asserted here is the run that steps through them.
 */
class LetterDrillRunTest {

    private val xx = LanguageInfo(
        code = LetterDrillFixture.LANGUAGE,
        name = "Xx",
        englishName = "Xx",
        flag = "🏳️",
    )

    private val gapWords = LetterDrillFixture.alphabet.entries
        .associate { it.ref to LetterDrillFixture.example(it) }

    private fun report(
        dictation: List<LetterDrill.DictationCandidate> = emptyList(),
        refs: List<String> = LetterDrillFixture.allRefs,
    ) = LetterDrillAvailability.Report(
        language = LetterDrillFixture.LANGUAGE,
        alphabet = LetterDrillFixture.alphabet,
        promptableRefs = refs,
        dictationCandidates = dictation,
        gapWords = gapWords,
    )

    private fun config(
        report: LetterDrillAvailability.Report,
        cards: List<Card> = emptyList(),
        cleared: Set<Int> = emptySet(),
    ) = LetterDrillRunConfig(
        report = report,
        cards = cards.associateBy { it.id },
        dictationGrader = CatalogAnswerGrader(AnswerNormalizer(xx, articleLeniency = false), cards),
        cleared = cleared,
    )

    private fun reduce(state: LetterDrillRunState, intent: LetterDrillIntent, rng: Random) =
        LetterDrillRun.reduce(state, intent, rng)

    private fun dictationTask(card: Card) = LetterDrillTask(
        format = LetterFormat.Dictation,
        language = LetterDrillFixture.LANGUAGE,
        answerRef = card.id,
        promptText = card.target.text,
        promptKind = LetterPromptKind.Word,
        promptSlug = card.id,
        promptGlyph = null,
        choices = null,
        gapText = null,
        accepted = listOf(card.target.text),
        display = card.target.text,
        gloss = card.source.text,
    )

    // MARK: - Where a run opens

    /** A run opens on the lowest Sprosse no run answered out — the drill's own progress, whatever the box holds. */
    @Test
    fun aRunOpensOnTheLowestSprosseNoEarlierRunAnsweredOut() {
        assertEquals(3, LetterDrillRun.open(config(report(), cleared = setOf(1, 2, 4)), Random(3)).sprosse)
        // Everything answered out still opens a run, on the top Sprosse.
        val top = LetterDrill.MAX_SPROSSE_WITHOUT_DICTATION
        assertEquals(top, LetterDrillRun.open(config(report(), cleared = (1..top).toSet()), Random(3)).sprosse)
    }

    /** A Sprosse climbed off clean is what the close files. */
    @Test
    fun aCloseFilesTheSprossenTheRunClimbedOffClean() {
        val rng = Random(41)
        var state = LetterDrillRun.openAt(config(report()), 1, rng)
        while (state.task != null && state.sprosse <= 2) state = answeredRight(state, rng)
        assertEquals(setOf(1, 2), LetterDrillRun.close(state).clearedSprossen)
    }

    // MARK: - Tiles

    @Test
    fun aTileIsOneAttemptAndACleanHitArmsTheBeat() {
        val rng = Random(5)
        val state = LetterDrillRun.openAt(config(report()), 1, rng)
        val task = assertNotNull(state.task)
        assertEquals(LetterFormat.ChoiceEasy, task.format)
        assertTrue(task.choices.orEmpty().contains(task.display))

        val hit = reduce(state, LetterDrillIntent.Choose(task.display), rng)
        assertEquals(TurnFeedback.Correct, hit.state.feedback)
        assertTrue(DrillEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Explicit)) in hit.effects)
    }

    @Test
    fun aWrongTileStandsTheAnswerUpAndBooksAMiss() {
        val rng = Random(7)
        var state = LetterDrillRun.openAt(config(report()), 5, rng)
        assertEquals(LetterFormat.ChoiceConfusable, state.format)
        val wrong = assertNotNull(state.task!!.choices).first { it != state.task!!.display }
        state = reduce(state, LetterDrillIntent.Choose(wrong), rng).state
        assertEquals(TurnFeedback.Revealed, state.feedback)
        assertTrue(state.showsAnswer)

        state = reduce(state, LetterDrillIntent.ConfirmPending, rng).state
        assertEquals(listOf(AnswerOutcome.Wrong), state.outcomes)
    }

    @Test
    fun aMissedLetterNameTileKeepsTheCardClosed() {
        val rng = Random(7)
        var state = LetterDrillRun.openAt(config(report(refs = listOf("m", "n", "u", "v", "f"))), 5, rng)
        val wrong = assertNotNull(state.task?.choices).first { it != state.task?.display }
        state = reduce(state, LetterDrillIntent.Choose(wrong), rng).state
        assertTrue(state.showsAnswer)
        assertFalse(assertNotNull(state.question).opens)
    }

    // MARK: - Typed and dictated

    /** Finishing the answer IS the answer: an exact one approves itself, with no Check tap. */
    @Test
    fun anExactAnswerApprovesItselfWhileTyping() {
        val rng = Random(14)
        val state = LetterDrillRun.openAt(config(report()), 6, rng)
        val task = assertNotNull(state.task)
        val done = reduce(state, LetterDrillIntent.InputChanged(task.display), rng)
        assertEquals(TurnFeedback.Correct, done.state.feedback)
        assertTrue(DrillEffect.Cued(Cue.ArmAdvance(AdvanceBeat.Live)) in done.effects)
    }

    /** The dictation ladder: exact, then a slip, then the miss — where another form of the very card lands, since dictation asks the word that PLAYED. */
    @Test
    fun dictationCreditsOnlyTheWordThatPlayed() {
        val mouse = LetterDrillFixture.card("mouse", "миша", teaches = listOf("мишка"))
        val rainbow = LetterDrillFixture.card("rainbow", "Regenbogen")
        val grader = config(report(), listOf(mouse, rainbow)).dictationGrader

        assertEquals(
            Match.Exact,
            LetterDrillRun.grade("миша", dictationTask(mouse), mouse, grader),
        )
        assertEquals(
            Match.Wrong,
            LetterDrillRun.grade("мишка", dictationTask(mouse), mouse, grader),
        )
        assertEquals(
            Match.Typo("Regenbogen"),
            LetterDrillRun.grade("Regenbogem", dictationTask(rainbow), rainbow, grader),
        )
    }

    // MARK: - The way out, and the end

    /** Nothing left to ask ends the run on its summary, never on a blank card. */
    @Test
    fun aRunWhoseSamplingDriesUpEndsRatherThanBlanks() {
        val rng = Random(29)
        val dried = config(report(refs = emptyList()))
        var state = LetterDrillRun.openAt(config(report()), 1, rng)
        state = state.copy(config = dried)
        state = reduce(state, LetterDrillIntent.Choose(state.task!!.display), rng).state
        state = reduce(state, LetterDrillIntent.ConfirmPending, rng).state
        assertTrue(state.finished)
    }

    // MARK: - Asking each prompt once

    /** The question on screen, answered right the way its format takes an answer. */
    private fun answeredRight(state: LetterDrillRunState, rng: Random): LetterDrillRunState {
        val task = assertNotNull(state.task)
        val intent = if (task.choices == null) {
            LetterDrillIntent.Submit(task.display)
        } else {
            LetterDrillIntent.Choose(task.display)
        }
        return reduce(reduce(state, intent, rng).state, LetterDrillIntent.ConfirmPending, rng).state
    }

    /**
     * One promptable letter is one question per FORMAT, so answering it right empties both
     * Sprossen of that format at once: the run climbs past them rather than asking `m` again,
     * and the same letter is a question again where the next format asks it another way.
     */
    @Test
    fun aFormatAnsweredOutIsClimbedPast() {
        val rng = Random(41)
        val one = config(report(refs = listOf("m")))
        var state = LetterDrillRun.openAt(one, 1, rng)
        assertEquals("em", state.task?.promptText)

        state = answeredRight(state, rng)
        assertEquals(3, state.sprosse, "both easy Sprossen ask the same one question")
        assertEquals("em", state.task?.promptText, "the next format asks it another way")
    }

    /** A ladder answered out ends the run on its summary, never on a repeat. */
    @Test
    fun aLadderAnsweredOutEndsTheRun() {
        val rng = Random(43)
        var state = LetterDrillRun.openAt(config(report(refs = listOf("m"))), 1, rng)
        while (!state.finished) state = answeredRight(state, rng)
        assertEquals(3, state.done, "one question per format: two tile formats and the typed one")
    }

}

package net.spross.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.PresentationRole
import net.spross.kern.model.turnPrompt
import net.spross.kern.model.Rating
import net.spross.kern.model.Realization
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.CatalogAnswerGrader
import net.spross.kern.session.ChoicePool
import net.spross.kern.session.ToneKind
import net.spross.kern.session.TurnFeedback
import net.spross.kern.session.TurnMachine

/**
 * What the APP does with kern's turn — which intent each affordance sends, what the screen
 * reads back, and the acts an effect asks for. The rules themselves (what a rating is
 * worth, which miss opens a write-out, the recall clock) belong to `:kern:jvmTest`;
 * nothing here re-tests them.
 *
 * The harness is [TurnFlow] with the platform stripped out: record the tones, the focus
 * releases and the ratings booked, and read the beat off the flow instead of running one.
 */
class TurnWiringTest {

    private val sw = LanguageInfo(code = "sw", name = "Kiswahili", englishName = "Swahili", flag = "🇹🇿")
    private val de = LanguageInfo(code = "de", name = "Deutsch", englishName = "German", flag = "🇩🇪")

    private fun card(id: String, source: String, target: String, teaches: List<String> = emptyList()) = Card(
        id = id,
        kind = CardKind.Noun,
        area = "test",
        emoji = null,
        seedIndex = 0,
        components = emptyList(),
        source = Realization(lang = "de", text = source),
        target = Realization(lang = "sw", text = target, teaches = teaches),
    )

    private val knife = card("knife", "Messer", "kisu")
    private val language = card("language", "Sprache", "lugha")
    private val car = card("car", "Auto", "gari", teaches = listOf("motokaa"))
    private val swahili = card("swahili", "Suaheli", "lugha ya Kiswahili")

    /** The platform half, recorded: everything [TurnFlow] hands outside the turn. */
    private class Platform {
        val tones = mutableListOf<ToneKind>()
        val booked = mutableListOf<Rating>()
        var focusReleases = 0
        var screenReader = false
        var cannotListen = 0
    }

    private fun turn(
        card: Card,
        role: PresentationRole = PresentationRole.Produce,
        arrived: Boolean = false,
        firstExposure: Boolean = false,
        platform: Platform = Platform(),
    ): Pair<TurnFlow, Platform> {
        val normalizer = AnswerNormalizer(sw)
        val cards = listOf(knife, language, car, swahili)
        val machine = TurnMachine(
            CatalogAnswerGrader(normalizer, cards),
            normalizer,
            // A card asked by ear is typed in the SOURCE language, and graded under its rules.
            AnswerNormalizer(de),
        )
        val start = machine.begin(
            card = card,
            role = role,
            promptForm = turnPrompt(card, role, reviewCount = 0, arrived = arrived),
            firstExposure = firstExposure,
            arrived = arrived,
            nowEpochMillis = T0,
            pool = ChoicePool.of(cards),
        )
        var now = T0
        val flow = TurnFlow(
            machine = machine,
            start = start,
            nowMillis = { now += TICK_MS; now },
            onAnswer = { platform.booked += it.grade.rating },
            onTone = { platform.tones += it },
            onReleaseFocus = { platform.focusReleases += 1 },
            screenReaderOn = { platform.screenReader },
            onCannotListen = { platform.cannotListen += 1 },
        )
        return flow to platform
    }

    /** Typing IS the answer: the field's own text goes in, and the beat books it. */
    @Test
    fun aFinishedWordBooksOnceTheBeatElapses() {
        val (flow, platform) = turn(knife)
        flow.type("kisu")

        assertEquals(TurnFeedback.Correct, flow.feedback)
        flow.advanceElapsed()
        assertEquals(listOf(Rating.Easy), platform.booked)
    }

    /**
     * The primary button is one button with two jobs, and only the platform knows which:
     * an empty field asks to see the answer, a typed one checks it.
     */
    @Test
    fun theOneProduceButtonRevealsWhileTheFieldIsEmptyAndChecksOnceItIsNot() {
        val (blank, asked) = turn(language)
        blank.primary()
        assertEquals(listOf(ToneKind.Reveal), asked.tones)

        val (typed, checked) = turn(language)
        typed.type("neno")
        typed.primary()
        assertEquals(listOf(ToneKind.Wrong), checked.tones)
    }

    /** A tile picked once the options are up books on the beat, like a finished word. */
    @Test
    fun aPickedTileBooksOnceTheBeatElapses() {
        val (flow, platform) = turn(knife, role = PresentationRole.Recognize)
        flow.choose("Messer")
        assertTrue(platform.booked.isEmpty(), "no pick lands while the options are held back")
        flow.showOptions()
        flow.choose("Messer")
        flow.advanceElapsed()
        assertEquals(1, platform.booked.size)
    }

    /**
     * Where a screen reader runs no timer may arm — a timed change truncates the
     * announcement and moves the page — so the beat becomes a button, and it has to book
     * exactly what the beat would have.
     */
    @Test
    fun underAScreenReaderTheBeatBecomesATapThatBooksTheSame() {
        val platform = Platform().apply { screenReader = true }
        val (flow, _) = turn(knife, platform = platform)
        flow.type("kisu")

        assertNull(flow.armedBeat)
        assertTrue(flow.awaitsConfirm)
        flow.confirm()
        assertEquals(listOf(Rating.Easy), platform.booked)
    }

    /** An amber hold hands the keyboard back: it would cover the button it waits for. */
    @Test
    fun aHoldThatWaitsForATapGivesTheKeyboardBack() {
        // Asked by ear, so the answer is the MEANING — and the slip is graded in German.
        val (flow, platform) = turn(car, role = PresentationRole.Hear, arrived = true)
        flow.type("Ato")
        flow.primary()

        assertEquals(1, platform.focusReleases)
        flow.confirm()
        assertEquals(listOf(Rating.Hard), platform.booked)
    }

    /** "Can't listen right now?": the word goes on screen, the run hears of it, and the answer is unchanged. */
    @Test
    fun theWordGoesOnScreenWhereTheLearnerCannotListen() {
        val (flow, platform) = turn(car, role = PresentationRole.Hear, arrived = true)
        assertFalse(flow.promptInText)
        flow.showPromptText()

        assertTrue(flow.promptInText)
        flow.type("Auto")
        flow.advanceElapsed()
        assertEquals(listOf(Rating.Easy), platform.booked)
    }

    /**
     * The write-out mounts a field of its own: kern names the step, the text in it is
     * ours, so it opens empty and takes its own keystrokes.
     */
    @Test
    fun theWriteOutStepOpensAnEmptyFieldOfItsOwn() {
        val (flow, platform) = turn(language, role = PresentationRole.Recognize, firstExposure = true)
        flow.missAPick()
        flow.giveUp()

        assertEquals("", flow.copyInput)
        assertTrue(platform.booked.isEmpty(), "the rating is held until the word is written")

        flow.writeCopy("lugha")
        flow.advanceElapsed()
        assertEquals(listOf(Rating.Again), platform.booked, "the held rating, applied unchanged")
    }

    /** Leaving the step is always one tap away — a step you cannot leave is a trap. */
    @Test
    fun theWriteOutCanAlwaysBeLeft() {
        val (flow, platform) = turn(language, role = PresentationRole.Recognize, firstExposure = true)
        flow.missAPick()
        flow.giveUp()
        flow.skipCopy()
        assertEquals(listOf(Rating.Again), platform.booked)
    }

    private fun TurnFlow.missAPick() {
        val choices = state.choices!!
        showOptions()
        choose(choices.options.first { it != choices.answer })
    }

    private companion object {
        const val T0 = 1_700_000_000_000L

        /** Every read of the clock moves it, so a pick measures a real span; a word typed this fast is Easy. */
        const val TICK_MS = 1_000L
    }
}

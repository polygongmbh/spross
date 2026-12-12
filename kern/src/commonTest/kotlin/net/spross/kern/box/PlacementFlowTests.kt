package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.LanguageInfo
import net.spross.kern.session.TurnEffect
import net.spross.kern.session.TurnIntent
import net.spross.kern.session.TurnState

/** The order a level commits in, and the check asked on the session's turn. */
class PlacementFlowTests {

    /** Four shelves of three words (w01…w12, area1…area4). */
    private val words = (1..12).map { Box.word(it, area = "area" + ((it - 1) / 3 + 1)) }
    private val ladder = PlacementLadder(words)
    private val basics = ladder.floor(PlacementLevel.Basics)

    @Test
    fun aLevelWithAFloorIsCheckedBeforeTheAreasAreAsked() {
        val flow = PlacementFlow(ladder)
        assertEquals(PlacementStep.Check, flow.afterLevel(PlacementLevel.Basics))
        assertEquals(PlacementStep.Areas, flow.afterCheck(basics))
    }

    @Test
    fun justStartingGoesStraightToTheAreas() {
        assertEquals(PlacementStep.Areas, PlacementFlow(ladder).afterLevel(PlacementLevel.Starting))
    }

    @Test
    fun aBoxAlreadyLearningAnAreaDoesNotOfferIt() {
        val learning = BoxEngine.queue(Box.state(words), words.filter { it.area == "area4" }.map { it.id })
        assertEquals(listOf("area2", "area3"), PlacementFlow(ladder, learning).startAreas("area1"))
    }

    // The check on the session's turn

    private val target = LanguageInfo("sw", "Kiswahili", "Swahili", "🇹🇿")
    private val source = LanguageInfo("de", "Deutsch", "German", "🇩🇪")
    private val run = PlacementCheckRun(words, target, source)
    private val walk = PlacementCheck(words, target, source)

    /** [intents] put to the turn until it ends; the state it ended on. */
    private fun turn(start: TurnState, vararg intents: TurnIntent): TurnState {
        var state = start
        for (intent in intents) {
            val reduction = run.machine.reduce(state, intent, Box.day1)
            state = reduction.state
            if (reduction.effects.any { it is TurnEffect.Answer }) return state
        }
        error("the turn did not end")
    }

    @Test
    fun aWordRetypedAfterAMissCountsAsTheMiss() {
        val step = run.open(basics, seed = 1, nowEpochMillis = Box.day1)
        val answer = words.first { it.id == step.check.probe!!.cardId }.target.text
        val ended = turn(
            step.turn!!,
            TurnIntent.Submit("zzzz"),
            TurnIntent.InputChanged(answer),
            TurnIntent.AdvanceElapsed,
        )
        val next = run.answered(step, ended, answer, Box.day1)
        assertEquals(walk.answer(step.check, "zzzz"), next.check)
    }

    @Test
    fun aWordTypedRightCountsAsKnown() {
        val step = run.open(basics, seed = 1, nowEpochMillis = Box.day1)
        val answer = words.first { it.id == step.check.probe!!.cardId }.target.text
        val ended = turn(step.turn!!, TurnIntent.InputChanged(answer), TurnIntent.AdvanceElapsed)
        val next = run.answered(step, ended, answer, Box.day1)
        assertEquals(walk.answer(step.check, answer), next.check)
    }

    @Test
    fun aFinishedCheckAsksNoTurn() {
        var step = run.open(basics, seed = 1, nowEpochMillis = Box.day1)
        repeat(100) {
            val current = step.turn ?: return@repeat
            step = run.answered(step, turn(current, TurnIntent.Submit(""), TurnIntent.GiveUp), "", Box.day1)
        }
        assertTrue(step.check.finished)
        assertNull(step.turn)
    }
}

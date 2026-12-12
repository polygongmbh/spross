package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.session.AnswerControls.GiveUp
import net.spross.kern.session.AnswerControls.Primary
import net.spross.kern.session.AnswerControls.Slot

/** What stands under the review card, by where the turn stands. */
class AnswerControlsTests {

    private val knife = TurnFixture.knife

    @Test
    fun productionIsTypedWithOneSubmit() {
        val asking = TurnFixture.produce(knife).controls
        assertEquals(Slot.Typed("sw"), asking.slot)
        assertEquals(Primary.Submit, asking.primary)
    }

    /** Recognition is picked off tiles, held blank for the recall pause, with "don't know" beside them from the start. */
    @Test
    fun recognitionIsPickedOffTilesHeldForThePause() {
        val asking = TurnFixture.recognize(knife)
        assertTrue((asking.controls.slot as Slot.Choices).held)
        assertEquals(GiveUp.DontKnow, asking.controls.giveUp)
        assertNull(asking.controls.primary)
        val shown = TurnFixture.state(asking, TurnIntent.ShowOptions).controls.slot as Slot.Choices
        assertFalse(shown.held)
        assertTrue("Messer" in shown.options)
    }

    @Test
    fun aMissKeepsTheFieldOpenForTheRetypeWithAQuietSkip() {
        val missed = TurnFixture.state(TurnFixture.produce(knife), TurnIntent.Submit("mbwa")).controls
        assertEquals(Slot.Typed("sw", editable = true), missed.slot)
        assertEquals(GiveUp.Skip, missed.giveUp)
    }

    @Test
    fun aMissAskedByEarRetypesNothingAndGoesOnWithNext() {
        val missed = TurnFixture.state(TurnFixture.hear(knife), TurnIntent.Submit("Hund")).controls
        assertNull(missed.slot)
        assertEquals(GiveUp.Next, missed.giveUp)
    }

    @Test
    fun aCardAskedByEarOffersItsWordInWritingWhileItAsks() {
        val asking = TurnFixture.hear(knife)
        assertTrue(asking.controls.cantListen)
        assertEquals(Slot.Typed("de"), asking.controls.slot, "the meaning is owed")
    }

    @Test
    fun theWriteOutOwnsTheTurn() {
        val missed = TurnFixture.state(TurnFixture.recognize(knife, firstExposure = true), TurnIntent.DontKnow)
        val step = TurnFixture.state(missed, TurnIntent.GiveUp).controls
        assertEquals(Slot.WriteOut("sw", missed = false), step.slot)
        assertEquals(GiveUp.Skip, step.giveUp)
    }

    /** The pad has no `/` or `:` key, so a date or time owed with one gets the full keyboard. */
    @Test
    fun theNumberPadIsOfferedOnlyWhereItCanTypeAnAnswer() {
        assertTrue(typableOnNumberPad(listOf("3.6.", "3.6")))
        assertFalse(typableOnNumberPad(listOf("6/3", "06/03")))
    }
}

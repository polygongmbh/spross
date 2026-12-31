package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.model.CardKind
import net.spross.kern.model.FormTag
import net.spross.kern.model.PluralForm
import net.spross.kern.model.TaggedForm

/** What the card shows: the side it asks with, and the answer once there is nothing left to withhold. */
class QuestionTests {

    private val knife = TurnFixture.knife

    @Test
    fun recognitionAsksWithTheTargetAndOpensOntoTheMeaning() {
        assertEquals("kisu", TurnFixture.recognize(knife).question.prompt.text)
        val revealed = TurnFixture.opened(TurnFixture.recognize(knife)).question
        assertTrue(revealed.opens)
        assertEquals("Messer", revealed.answer.text)
    }

    /** RULE: other concepts' meanings join the meaning line on the reveal, and never a prompt that asks for the word. */
    @Test
    fun aSharedFormOpensOntoEveryMeaning() {
        assertEquals("verlassen / aufhören", TurnFixture.opened(TurnFixture.recognize(TurnFixture.leave)).question.answer.text)
        assertEquals("verlassen", TurnFixture.produce(TurnFixture.leave).question.prompt.text)
    }

    /** RULE: a prompt asks with one form; the reveal lists what the meaning also teaches, a bound stem excepted. */
    @Test
    fun onlyTheRevealListsTheFamily() {
        val car = TurnFixture.car
        assertEquals("Auto", TurnFixture.produce(car).question.prompt.text)
        assertEquals("Auto / Wagen", TurnFixture.opened(TurnFixture.recognize(car)).question.answer.text)
        val his = TurnFixture.card("his", "-ake", "sein", CardKind.Phrase, sourceTeaches = listOf("wake", "yake"))
        assertEquals("-ake", TurnFixture.opened(TurnFixture.recognize(his)).question.answer.text)
    }

    /** The plural is part of the reveal, whichever side the target word stands on. */
    @Test
    fun aRecognitionCardClosesOnThePlural() {
        val knives = knife.copy(target = knife.target.copy(forms = listOf(TaggedForm(FormTag.PLURAL, "visu"))))
        val revealed = TurnFixture.opened(TurnFixture.recognize(knives)).question
        assertEquals(PluralForm.Form("visu"), revealed.closing.plural)
    }

    /** RULE: a role only decides which side asks; each side reads the same whichever role put it there. */
    @Test
    fun eachSideReadsTheSameWhicheverRoleAskedIt() {
        val (produced, recognized, heard) = listOf(
            TurnFixture.produce(knife), TurnFixture.recognize(knife), TurnFixture.hear(knife),
        ).map { TurnFixture.opened(it).question }
        assertEquals(produced.prompt, recognized.answer)
        assertEquals(recognized.answer, heard.answer)
        assertEquals(produced.answer, recognized.prompt)
        assertEquals(recognized.prompt, heard.prompt)
        assertEquals(produced.closing, recognized.closing)
        assertEquals(recognized.closing, heard.closing)
    }

    @Test
    fun productionAsksWithTheSourceAndOpensOnlyOnAMiss() {
        val asking = TurnFixture.produce(knife)
        assertEquals("Messer", asking.question.prompt.text)
        assertFalse(TurnFixture.state(asking, TurnIntent.Submit("kisu")).question.opens)
        assertTrue(TurnFixture.state(asking, TurnIntent.Submit("mbwa")).question.opens)
    }

    /** A learner who cannot listen can still read the word a card asks by ear. */
    @Test
    fun aCardAskedByEarShowsItsWordInWritingOnRequest() {
        val asking = TurnFixture.hear(knife)
        assertEquals(Question.Form.Sound, asking.question.prompt.form)
        assertEquals("kisu", TurnFixture.state(asking, TurnIntent.ShowPromptText).question.prompt.text)
    }

    @Test
    fun aSettledTurnShowsTheTargetLanguageNote() {
        val noted = knife.copy(target = knife.target.copy(note = "Messer (de)", targetNote = "kisu kikali (sw)"))
        assertEquals("Messer (de)", TurnFixture.opened(TurnFixture.recognize(noted)).question.closing.note)
        assertEquals(
            "kisu kikali (sw)",
            TurnFixture.opened(TurnFixture.recognize(noted).copy(wordSettled = true)).question.closing.note,
        )
    }
}

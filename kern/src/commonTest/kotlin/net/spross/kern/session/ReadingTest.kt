package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.model.FormTag
import net.spross.kern.model.TaggedForm

/** What a turn says aloud, and in which language's voice. */
class ReadingTest {

    private val knife = TurnFixture.knife

    @Test
    fun recognitionSaysTheWordThenItsMeaning() {
        val asking = TurnFixture.recognize(knife)
        assertEquals(Saying("kisu", "sw"), asking.reading(null, hasTargetVoice = true).prompt)
        val revealed = TurnFixture.state(asking, TurnIntent.Reveal)
        assertEquals(Saying("Messer", "de"), revealed.reading(null, hasTargetVoice = true).answer)
    }

    /** A card asked by ear has nothing to ask with but the word said aloud. */
    @Test
    fun aCardAskedByEarSaysItsWord() {
        assertEquals(Saying("kisu", "sw"), TurnFixture.hear(knife).reading(null, hasTargetVoice = true).prompt)
    }

    @Test
    fun aPromptIsSaidInTheFormItShows() {
        val language = TurnFixture.language.let {
            it.copy(
                source = it.source.copy(forms = listOf(TaggedForm(FormTag.PLURAL, "Sprachen"))),
                target = it.target.copy(forms = listOf(TaggedForm(FormTag.PLURAL, "lugha"))),
            )
        }
        val asking = TurnFixture.produce(language).copy(promptForm = "Sprachen", promptTag = FormTag.PLURAL)
        assertEquals(Saying("Sprachen", "de"), asking.reading(null, hasTargetVoice = true).prompt)
    }
}

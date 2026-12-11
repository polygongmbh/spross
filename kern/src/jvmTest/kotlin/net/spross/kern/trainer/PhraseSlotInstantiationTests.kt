package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a phrase slot grades once rendered: both digit forms forward, the bare value reversed. */
class PhraseSlotInstantiationTests {

    private fun frame(target: String, slug: String) = RealFrames.frame(target, slug)

    /**
     * The sentence prompt is filled twice: once with the machine value everything parses,
     * once with the grouped one the learner reads. Both digit forms grade, so copying the
     * separator out of the prompt cannot cost the Sprosse.
     */
    @Test
    fun aLongSlotGroupsInTheDisplayedSentenceAndBothDigitFormsGrade() {
        val task = PhraseSlots.instantiate(frame("sw", "we-have-n-plates"), value = 12345L)
        assertTrue("Tuna sahani 12345." in task.accepted, task.accepted.toString())
        assertTrue("Tuna sahani 12\u202F345." in task.accepted, task.accepted.toString())
    }

    /**
     * Reversed, a phrase shows the target sentence and asks for the bare value —
     * never for the source sentence, which is a translation exercise the drill
     * does not grade.
     */
    @Test
    fun reversingAPhraseAsksForTheSlotValueOnly() {
        for (template in RealFrames.all) {
            val task = RealFrames.instantiate(template, value = 21L)
            val back = Numbers.reversed(task)
            val where = "${template.source}→${template.target} ${template.id}"
            assertEquals(task.display, back.prompt, where)
            assertTrue(back.accepted.isNotEmpty(), where)
            assertTrue(back.display in back.accepted, where)
            assertTrue(
                back.accepted.all { answer -> answer.all { c -> c.isDigit() || c in ":./" || c.isWhitespace() } },
                "$where: ${back.accepted}",
            )
        }
    }
}

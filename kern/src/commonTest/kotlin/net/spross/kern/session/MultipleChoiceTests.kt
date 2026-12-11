package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.model.CardKind

/** The tiles beside the answer: never a second right answer, never the same tile twice. */
class MultipleChoiceTests {

    private fun pick(answer: String, candidates: List<String>) = MultipleChoice.distractors(
        MultipleChoice.Option(answer, CardKind.Noun, "kitchen"),
        candidates.map { MultipleChoice.Option(it, CardKind.Noun, "kitchen") },
        MultipleChoice.SHORTLIST,
    )

    @Test
    fun distractorsExcludeTheAnswerCaseInsensitively() {
        assertEquals(listOf("Feuer"), pick("Wasser", listOf("wasser", "Feuer", "WASSER")))
    }

    @Test
    fun distractorsAreUniqueCaseInsensitively() {
        val picked = pick("Hund", listOf("Katze", "katze", "Maus"))
        assertEquals(2, picked.size)
        assertEquals(setOf("Katze", "Maus"), picked.toSet())
    }
}

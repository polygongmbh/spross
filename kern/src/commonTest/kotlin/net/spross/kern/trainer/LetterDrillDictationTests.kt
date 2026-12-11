package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Realization

/** The last Sprosse: words out of the box, spoken once, typed back. */
class LetterDrillDictationTests {
    private val cards = LetterDrillFixture.dictationCards()

    @Test
    fun theTaskPlaysTheCardAndAcceptsWhatItSays() {
        val task = assertNotNull(
            LetterDrill.sampleDictation(
                LetterDrillFixture.dictationCandidates(cards), null, 9, null, emptySet(), Random(3),
            ),
        )
        val card = cards.first { it.id == task.answerRef }
        assertEquals(card.id, task.promptSlug)
        // Transcription accepts what was spoken and nothing else.
        assertEquals(listOf(card.target.text), task.accepted)
    }

    @Test
    fun theGradingCardKeepsTheRealIdentityAndNarrowsOnlyTheAnswer() {
        val real = Card(
            id = "people/teacher-f",
            kind = CardKind.Verb,
            area = "people",
            emoji = null,
            seedIndex = 4,
            components = emptyList(),
            source = Realization(lang = "en", text = "teacher"),
            target = Realization(
                lang = "xx",
                text = "Lehrerin",
                teaches = listOf("Dozentin"),
                accepts = listOf("Lehrerinnen"),
            ),
        )
        val task = assertNotNull(
            LetterDrill.sampleDictation(
                LetterDrillFixture.dictationCandidates(listOf(real)), null, 9, null, emptySet(), Random(1),
            ),
        )
        val grading = LetterDrill.dictationGradingCard(real, task)

        // The identity survives — the grader skips the prompted concept by id, and the
        // learner's OWN word must never come back named as somebody else's.
        assertEquals(real.id, grading.id)
        // Only the answer set narrows: a synonym is a different word than the one played.
        assertEquals("Lehrerin", grading.target.text)
        assertTrue(grading.target.teaches.isEmpty() && grading.target.accepts.isEmpty())
    }
}

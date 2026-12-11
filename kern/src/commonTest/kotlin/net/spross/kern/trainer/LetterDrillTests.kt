package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.trainer.LetterDrill.AlphabetExampleWord

/**
 * The ladder, what may be asked at all, and how a typed glyph grades.
 * The Sprosse ramp itself is shared with the slot drill and lives in [DrillProgressionTests].
 */
class LetterDrillTests {
    private val fixture = LetterDrillFixture

    private fun sample(sprosse: Int, seed: Int, refs: List<String> = fixture.allRefs) =
        assertNotNull(
            LetterDrill.sample(
                fixture.alphabet, fixture.example, sprosse, refs, null, null, emptySet(), Random(seed),
            ),
        )

    @Test
    fun onlyEntriesThatCanBeAskedAreEverPrompted() {
        val asked = (1..400).map { sample(sprosse = 1, seed = it).answerRef }.toSet()
        // The prose rule row: never a question, never a tile.
        assertFalse("b d g" in asked)
        // Silent by authoring — it stays on the tiles and out of the prompts.
        assertFalse("h-length" in asked)
        // No example authored at all, so no gap word can be cut: filtered defensively.
        assertFalse("qu" in asked)
    }

    @Test
    fun thePromptableListIsTheOuterBound() {
        val refs = listOf("m", "ß")
        val asked = (1..100).map { sample(sprosse = 1, seed = it, refs = refs).answerRef }.toSet()
        assertEquals(setOf("m", "ß"), asked)
    }

    /** A word with no realization of its slug is plain text: no recording may play over a word it does not speak. */
    @Test
    fun anUnrealizedSlugPlaysNoRecording() {
        val degraded = (1..400).map { sample(sprosse = 6, seed = it) }.first { it.answerRef == "ch-ich" }
        assertEquals("Licht", degraded.promptText)
        assertEquals(LetterPromptKind.PlainText, degraded.promptKind)
        assertNull(degraded.promptSlug)
    }

    @Test
    fun theGapBlanksTheAskedGraphemeAndNothingElse() {
        val task = (1..400).map { sample(sprosse = 6, seed = it) }.first { it.answerRef == "ch-ach" }
        assertEquals("Na＿t", task.gapText)
        assertEquals(listOf("ch"), task.accepted)
    }

    @Test
    fun aRowWhoseWordsCannotBeGappedIsNeverAsked() {
        // "Wasser" holds no ß at all — the pool empties and the row leaves the draw, which
        // leaves the Sprosse with nothing to ask rather than an unanswerable question.
        val unusable = listOf(AlphabetExampleWord("Wasser", null))
        assertNull(
            LetterDrill.sample(
                fixture.alphabet, { unusable }, 6, listOf("ß"), null, null, emptySet(), Random(1),
            ),
        )
    }

    @Test
    fun typedGlyphsGradeExactlyAcrossCaseFormAndApostrophe() {
        val task = task(accepted = listOf("ü"))
        assertTrue(LetterDrill.gradeLetter("ü", task))
        assertTrue(LetterDrill.gradeLetter("Ü", task))
        // Decomposed input off an international keyboard is the same letter.
        assertTrue(LetterDrill.gradeLetter("ü", task))
        assertFalse(LetterDrill.gradeLetter("u", task))

        // The whole apostrophe class means the one letter the alphabet files store.
        val apostrophe = task(accepted = listOf("ʼ"))
        for (typed in listOf("'", "’", "ʼ")) {
            assertTrue(LetterDrill.gradeLetter(typed, apostrophe), "$typed must grade as the apostrophe")
        }
    }

    private fun task(accepted: List<String>) = LetterDrillTask(
        format = LetterFormat.Typed,
        language = LetterDrillFixture.LANGUAGE,
        answerRef = accepted.first(),
        promptText = "name",
        promptKind = LetterPromptKind.Name,
        promptSlug = null,
        promptGlyph = accepted.first(),
        choices = null,
        gapText = null,
        accepted = accepted,
        display = accepted.first(),
        gloss = null,
    )
}

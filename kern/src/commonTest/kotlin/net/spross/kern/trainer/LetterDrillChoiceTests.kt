package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What may stand on a choice tile: exactly one right answer among them. */
class LetterDrillChoiceTests {
    private val alphabet = LetterDrillFixture.alphabet

    private fun tasks(sprosse: Int, seeds: IntRange = 1..200): List<LetterDrillTask> = seeds.map {
        assertNotNull(
            LetterDrill.sample(
                alphabet, LetterDrillFixture.example, sprosse, LetterDrillFixture.allRefs,
                null, null, emptySet(), Random(it),
            ),
        )
    }

    private fun homophoneGlyphs(ref: String): Set<String> = alphabet.homophones(ref).map { it.glyph }.toSet()

    @Test
    fun everyChoiceQuestionOffersFourDistinctTilesWithOneAnswer() {
        for (sprosse in 1..5) {
            for (task in tasks(sprosse)) {
                val tiles = assertNotNull(task.choices, "Sprosse $sprosse: a choice format needs tiles")
                assertEquals(LetterDrill.CHOICE_COUNT, tiles.size, "Sprosse $sprosse, ${task.answerRef}: $tiles")
                assertEquals(tiles.distinct(), tiles, "a tile may never repeat: $tiles")
                // The two `ch` rows are one tile; a question can never offer its own glyph twice.
                val answer = LetterDrillFixture.entry(task.answerRef)
                assertEquals(
                    1,
                    tiles.count { it.equals(answer.glyph, ignoreCase = true) },
                    "${task.answerRef}: the answer glyph is on two tiles — $tiles",
                )
            }
        }
    }

    /** A tile that sounds like the spoken name would be a second right answer. */
    @Test
    fun homophonesAreKeptOffANameQuestion() {
        for (sprosse in 1..5) {
            for (task in tasks(sprosse)) {
                if (task.gapText != null) continue
                val homophones = homophoneGlyphs(task.answerRef)
                assertTrue(
                    task.choices.orEmpty().none { it in homophones },
                    "${task.answerRef}: ${task.choices} offers a tile that sounds identical",
                )
            }
        }
        // `v` and `f` share an IPA string, so a spoken NAME cannot decide between them.
        assertTrue(tasks(5).any { it.answerRef == "v" }, "the fixture must ask about v")
    }
}

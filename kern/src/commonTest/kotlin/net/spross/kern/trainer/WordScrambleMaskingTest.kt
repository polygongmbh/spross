package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** The masking: the same letters, mixed, and a word with too few letters to mix still comes back. */
class WordScrambleMaskingTest {

    private val word = "Fenster"

    private fun seeds() = (1..40).map { Random(it) }

    /** The mix hands over the word's own letters, so the spelling can always be put back. */
    @Test
    fun theMixKeepsTheWordsLetters() {
        for (rng in seeds()) {
            assertEquals(letters(word), letters(WordScrambleMasking.scramble(word, rng).display))
        }
    }

    /**
     * Where a swap is all the letters admit, it stands: the guard yields rather than hand back
     * the word itself. "Tal" anchored at the front has `al` to move, and `la` is a swap.
     */
    @Test
    fun aWordThatAdmitsNothingBetterGetsTheSwap() {
        for (rng in seeds()) {
            assertEquals("Tla", WordScrambleMasking.scramble("Tal", rng).display)
        }
    }

    /**
     * A word with no other arrangement left to it comes back as authored rather than looping:
     * "Ei" anchored at the front has one letter to move.
     */
    @Test
    fun aWordWithNothingLeftToMoveComesBackAsAuthored() {
        assertEquals("Ei", WordScrambleMasking.scramble("Ei", Random(3)).display)
    }

    /** A stress mark is part of its vowel, so it moves with it and never lands on another letter. */
    @Test
    fun aStressMarkMovesWithItsVowel() {
        for (rng in seeds()) {
            val mixed = WordScrambleMasking.scramble("пі\u0301вніч", rng).display
            assertEquals(1, Regex("і\u0301").findAll(mixed).count(), mixed)
            assertEquals(1, mixed.count { it == '\u0301' }, mixed)
        }
    }

    private fun letters(text: String): List<Char> = text.lowercase().toList().sorted()
}

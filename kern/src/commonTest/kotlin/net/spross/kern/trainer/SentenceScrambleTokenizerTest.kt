package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * How a phrase becomes atoms, and what an arrangement of them is worth. The two rules that
 * matter: rejoining gives the phrase back, and a repeated word is still two different atoms.
 */
class SentenceScrambleTokenizerTest {

    /** A mark stands as a chip of its own, and the join puts it back where it was cut from. */
    @Test
    fun aMarkStandsAsItsOwnChipAndTheJoinGivesThePhraseBack() {
        val text = "Wie geht es dir, mein Freund?"
        val atoms = ScrambleTokenizer.atoms(text)
        assertEquals(listOf("Wie", "geht", "es", "dir", ",", "mein", "Freund", "?"), atoms.map { it.text })
        assertEquals(text, ScrambleTokenizer.joined(atoms))
    }

    /** The authored order is the answer, and only in that order. */
    @Test
    fun onlyTheAuthoredOrderIsSolved() {
        val atoms = ScrambleTokenizer.atoms("der Mann und der Hund")
        assertTrue(ScrambleGrading.isSolved(atoms, atoms))
        assertFalse(ScrambleGrading.isSolved(atoms.reversed(), atoms))
        assertFalse(ScrambleGrading.isSolved(atoms.dropLast(1), atoms))
    }

    /**
     * The two identical words swapped read exactly right, so they ARE right: the ids are how the
     * run tells the atoms apart, never a second thing the learner has to get correct.
     */
    @Test
    fun swappingTwoIdenticalWordsStillReadsAsThePhrase() {
        val atoms = ScrambleTokenizer.atoms("der Mann und der Hund")
        val swapped = listOf(atoms[3], atoms[1], atoms[2], atoms[0], atoms[4])
        assertEquals(ScrambleTokenizer.joined(atoms), ScrambleTokenizer.joined(swapped))
        assertTrue(ScrambleGrading.isSolved(swapped, atoms))
    }
}

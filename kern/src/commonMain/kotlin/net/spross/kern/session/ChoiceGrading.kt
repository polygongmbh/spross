package net.spross.kern.session

import net.spross.kern.model.Rating

/**
 * A question answered by picking one of a few options → FSRS rating, by correctness and latency.
 * One table for the watch and both phones.
 *
 * Picking is recognition, and a slow right pick may be a guess,
 * so the clock grades down to Hard as well as up to Easy;
 * a wrong pick is Again whatever the clock says.
 * Easy is reachable on purpose: breadth over perfect single-word retention (kern README §5),
 * so effortless words stretch out fast and make room for new material.
 *
 * The clock runs from when the options appear, and its windows scale with the option text,
 * because reading four long options costs time before any of them can be picked.
 */
object ChoiceGrading {

    // Field-calibratable.
    /** The fixed reading and reaction floor. */
    const val BASE_MS: Long = 1800

    /** What each displayed character adds to the Good window. */
    const val PER_CHAR_MS: Long = 15

    /** The Easy window is this share of the Good window. */
    const val EASY_FACTOR: Double = 0.5

    /** The time it takes to read [chars] characters and act on them — the Good window. */
    fun budgetMs(chars: Int): Long = BASE_MS + PER_CHAR_MS * chars

    /**
     * How long a prompt stands alone before its options appear:
     * the Good window over the PROMPT, so recall gets as long as the word takes to read.
     * Trying to recall before the options can do the recalling is what makes
     * a multiple-choice question practice rather than a spotting game (van den Broek et al. 2023).
     */
    fun recallPauseMs(promptChars: Int): Long = budgetMs(promptChars)

    /** Again when wrong; else Easy very fast, Good fast, Hard slow, by [elapsedMs] since the options appeared. */
    fun rating(correct: Boolean, elapsedMs: Long, optionChars: Int): Rating {
        if (!correct) return Rating.Again
        val good = budgetMs(optionChars).toDouble()
        return when {
            elapsedMs <= good * EASY_FACTOR -> Rating.Easy
            elapsedMs <= good -> Rating.Good
            else -> Rating.Hard
        }
    }
}

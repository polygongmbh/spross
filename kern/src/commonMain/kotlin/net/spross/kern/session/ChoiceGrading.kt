package net.spross.kern.session

import net.spross.kern.model.Rating

/**
 * A question answered by picking one of a few options → FSRS rating, by correctness and latency.
 * One table for the watch and both phones.
 *
 * A right pick is Easy when it came fast, Good at a normal pace, Hard only when it took far longer;
 * a wrong pick is Again whatever the clock says.
 * Hard raises a word's FSRS difficulty for good (kern README §5), so its window leaves room for a missed tap on a small screen:
 * only a pick that took several reading windows shows a real struggle.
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

    /** The Easy window is this share of the reading window ([budgetMs]). */
    const val EASY_FACTOR: Double = 0.5

    /** A right pick slower than this many reading windows is Hard: four Easy windows. */
    const val HARD_FACTOR: Double = 2.0

    /** The time it takes to read [chars] characters and act on them. */
    fun budgetMs(chars: Int): Long = BASE_MS + PER_CHAR_MS * chars

    /**
     * How long a prompt stands alone before its options appear:
     * the reading window over the PROMPT, so recall gets as long as the word takes to read.
     * Trying to recall before the options can do the recalling is what makes
     * a multiple-choice question practice rather than a spotting game (van den Broek et al. 2023).
     */
    fun recallPauseMs(promptChars: Int): Long = budgetMs(promptChars)

    /** The mark a right pick wears for its pace, on the phones and the watch alike; Good, the usual pace, wears none. */
    fun pace(rating: Rating): ChoicePace? = when (rating) {
        Rating.Easy -> ChoicePace.Quick
        Rating.Hard -> ChoicePace.Slow
        else -> null
    }

    /** Again when wrong; else by the time since the options appeared, against the reading window of [optionChars]. */
    fun rating(correct: Boolean, elapsedMs: Long, optionChars: Int): Rating = when {
        !correct -> Rating.Again
        elapsedMs <= budgetMs(optionChars) * EASY_FACTOR -> Rating.Easy
        elapsedMs <= budgetMs(optionChars) * HARD_FACTOR -> Rating.Good
        else -> Rating.Hard
    }
}

/** A right pick's pace beyond the usual, drawn as [mark] on the picked tile: it says why a pick earned more or less than Good. */
enum class ChoicePace(val mark: String) {
    Quick("⚡"),
    Slow("⏳"),
}

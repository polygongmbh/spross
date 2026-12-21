package net.spross.kern.session

import net.spross.kern.model.Rating

/**
 * A typed answer written out exactly → Easy when it came fast, else Good, by the clock from the prompt's arrival.
 * Fast is the prompt's reading window ([ChoiceGrading.budgetMs]) plus the time to type the answer,
 * so a word written out fluently sheds difficulty the way a fast pick does (kern README §5).
 */
object TypedGrading {

    // Field-calibratable.
    /** What each character of the answer adds to the Easy window: a fluent thumb on a phone keyboard. */
    const val PER_CHAR_MS: Long = 300

    fun rating(elapsedMs: Long, promptChars: Int, answerChars: Int): Rating =
        if (elapsedMs <= ChoiceGrading.budgetMs(promptChars) + PER_CHAR_MS * answerChars) Rating.Easy else Rating.Good
}

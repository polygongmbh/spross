package net.spross.kern.session

import net.spross.kern.model.Rating

/**
 * A right answer → FSRS rating by how long it took, one clock for picked and typed answers on the phones and the watch.
 *
 * Easy within the time a fluent answer takes: a fixed floor plus what it costs to read and, for a typed answer, to type ([easyMs]);
 * Good after, and a pick past [SLOW_FACTOR] Easy windows Hard.
 * A wrong answer is Again whatever the clock says, and a typed answer is graded by its text first ([Match]).
 * Easy is reachable on purpose, so effortless words stretch out fast and make room for new material;
 * Hard raises a word's difficulty for good (kern README §5), so only a pick that took several Easy windows earns it,
 * and an exact typed answer never does.
 *
 * A pick's clock runs from when the options appear, a typed answer's from when the card does.
 */
object AnswerPace {

    // Field-calibratable.
    /** The fixed reaction floor of every Easy window. */
    const val BASE_MS: Long = 1000

    /** What each character to read adds. */
    const val READ_MS_PER_CHAR: Long = 10

    /** The floor a typed answer adds: finding the field and starting to type, so a two-letter word can be Easy too. */
    const val TYPE_BASE_MS: Long = 1000

    /** What each character to type adds. */
    const val TYPE_MS_PER_CHAR: Long = 500

    /** A right pick slower than this many Easy windows is Hard. */
    const val SLOW_FACTOR: Double = 4.0

    /** A prompt stands alone for this many Easy windows over it before its options appear. */
    const val RECALL_FACTOR: Double = 2.0

    /** The Easy window: the time a fluent answer takes to read [readChars] characters and type [typedChars]. */
    fun easyMs(readChars: Int, typedChars: Int = 0): Long =
        BASE_MS + READ_MS_PER_CHAR * readChars + if (typedChars > 0) TYPE_BASE_MS + TYPE_MS_PER_CHAR * typedChars else 0

    /**
     * How long a prompt stands alone before its options appear, so recall gets as long as the word takes to read.
     * Trying to recall before the options can do the recalling is what makes
     * a multiple-choice question practice rather than a spotting game (van den Broek et al. 2023).
     */
    fun recallPauseMs(promptChars: Int): Long = (easyMs(promptChars) * RECALL_FACTOR).toLong()

    /** A pick: Again when wrong, else by the time since the options appeared, against the Easy window over [optionChars]. */
    fun chosen(correct: Boolean, elapsedMs: Long, optionChars: Int): Rating {
        val easy = easyMs(optionChars)
        return when {
            !correct -> Rating.Again
            elapsedMs <= easy -> Rating.Easy
            elapsedMs <= easy * SLOW_FACTOR -> Rating.Good
            else -> Rating.Hard
        }
    }

    /** An answer typed out exactly: Easy within the window over reading the prompt and typing the answer, Good after. */
    fun typed(elapsedMs: Long, promptChars: Int, answerChars: Int): Rating =
        if (elapsedMs <= easyMs(promptChars, answerChars)) Rating.Easy else Rating.Good

    /** The mark a right answer wears for its pace; Good, the usual pace, wears none. */
    fun pace(rating: Rating): Pace? = when (rating) {
        Rating.Easy -> Pace.Quick
        Rating.Hard -> Pace.Slow
        else -> null
    }
}

/** A right answer's pace beyond the usual, drawn as [mark] beside it: it says why the answer earned more or less than Good. */
enum class Pace(val mark: String) {
    Quick("⚡"),
    Slow("⏳"),
}

package net.spross.kern.box

import kotlin.math.sqrt

/**
 * Today's recalls held against what the schedule predicted for them.
 *
 * A recall is the day's first answer on a word met before today; FSRS gives each one
 * a probability (its retrievability at that moment), so the day's expected count and its
 * spread follow from the words actually asked: a day of overdue or shaky words expects less,
 * and misses on words met today, which is how they are learned, never enter it.
 */
data class RecallCheck(
    /** Recalls asked today. */
    val asked: Int = 0,
    /** Of those, the ones not rated Again. */
    val recalled: Int = 0,
    /** Sum of the predicted recall probabilities. */
    val expected: Double = 0.0,
    /** Sum of p(1 − p): the variance of the recalled count. */
    val variance: Double = 0.0,
) {
    /** Share of today's recalls the learner got; null below [MIN_ASKED], where it says nothing yet. */
    val share: Double? get() = if (asked >= MIN_ASKED) recalled.toDouble() / asked else null

    /**
     * How many standard deviations the recalled count lies under the expected one;
     * null where [share] is.
     */
    val shortfall: Double?
        get() = if (share == null) null else (expected - recalled) / sqrt(variance.coerceAtLeast(MIN_VARIANCE))

    /**
     * The day is going clearly worse than the words asked would predict.
     *
     * The rule, not the remedy: what a surface does with it — suggest a break,
     * say nothing, soften the next prompt — is the app's call.
     */
    val strained: Boolean get() = (shortfall ?: return false) > STRAIN_DEVIATIONS

    /** One more recall, predicted at [probability]. */
    fun plus(probability: Double, got: Boolean): RecallCheck = RecallCheck(
        asked = asked + 1,
        recalled = recalled + if (got) 1 else 0,
        expected = expected + probability,
        variance = variance + probability * (1.0 - probability),
    )

    companion object {
        /** Below this many recalls a day has no share worth showing. */
        const val MIN_ASKED: Int = 10

        /**
         * Standard deviations under the expectation that count as strained:
         * ordinary days scatter about one either way, so two leaves them alone.
         */
        const val STRAIN_DEVIATIONS: Double = 2.0

        /** why: a day of near-certain recalls has almost no variance, and one slip must not read as a collapse. */
        const val MIN_VARIANCE: Double = 1.0
    }
}

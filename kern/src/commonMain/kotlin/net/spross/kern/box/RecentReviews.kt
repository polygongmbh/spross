package net.spross.kern.box

import net.spross.kern.model.Card
import net.spross.kern.model.Rating
import net.spross.kern.session.AnswerOutcome

/** One answered word and what its log says. */
data class RecentReview(
    val card: Card,
    val reviewedAtEpochMillis: Long,
    /** The latest answers, oldest first, at most [RecentReviews.OUTCOMES]. */
    val outcomes: List<AnswerOutcome>,
    /** Every answer the word has had, those beyond [outcomes] included. */
    val reviewCount: Int,
    /** When the word comes back; null while it is suspended. */
    val dueAtEpochMillis: Long?,
) {
    fun isDue(nowEpochMillis: Long): Boolean = dueAtEpochMillis != null && dueAtEpochMillis <= nowEpochMillis
}

/** The words the learner answered last, for looking back over them; reading it moves no schedule. */
object RecentReviews {
    /** How many stand before the learner asks for more. */
    const val GLANCE: Int = 4

    /** How far back the opened list reaches. */
    const val LIMIT: Int = 60

    /** How many of a word's answers are shown. */
    const val OUTCOMES: Int = 6

    /** Each answered word once, latest answer first; a word placed but never answered has no entry. */
    fun of(state: BoxState): List<RecentReview> =
        state.scheduling.values
            .filter { it.log.isNotEmpty() && it.cardId in state.cards }
            .sortedByDescending { it.log.last().date }
            .take(LIMIT)
            .map { sched ->
                RecentReview(
                    card = state.cards.getValue(sched.cardId),
                    reviewedAtEpochMillis = sched.log.last().date.toEpochMilliseconds(),
                    outcomes = sched.log.takeLast(OUTCOMES).map { logged(it.rating) },
                    reviewCount = sched.reviewCount,
                    dueAtEpochMillis = sched.due?.takeUnless { sched.suspended }?.toEpochMilliseconds(),
                )
            }

    /** The log keeps the rating alone, so Hard reads as [AnswerOutcome.Almost] whether the answer was slow or flawed. */
    private fun logged(rating: Rating): AnswerOutcome = when (rating) {
        Rating.Again -> AnswerOutcome.Wrong
        Rating.Hard -> AnswerOutcome.Almost
        Rating.Good, Rating.Easy -> AnswerOutcome.Right
    }
}

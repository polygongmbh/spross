package net.spross.kern.design

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import net.spross.kern.box.BoxState
import net.spross.kern.box.answered
import net.spross.kern.box.fsrsParameters
import net.spross.kern.fsrs.FsrsScheduler
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.Rating

/**
 * A box grown to any age with real schedules, without months of reviews behind it —
 * what a debug launch opens so the Box screens show a grown state, where [SampleTrees] only draws one.
 *
 * Cards are introduced in join order, the first [SPAN_DAYS] × age ago and the last an hour ago,
 * and each is answered at every due time until now, so every count, bar and badge is the box's own reading.
 * About one answer in seven is a miss, which leaves some cards slipped.
 */
object SampleBox {
    /** How long ago a fully grown box began. */
    const val SPAN_DAYS: Double = 180.0

    /** [state] with [age] (0…1) of its cards introduced and answered up to [nowEpochMillis]; their old schedules are replaced. */
    fun grown(state: BoxState, age: Double, nowEpochMillis: Long): BoxState {
        val now = Instant.fromEpochMilliseconds(nowEpochMillis)
        val scheduler = FsrsScheduler(state.config.fsrsParameters())
        val grown = state.cards.keys.take((state.cards.size * age.coerceIn(0.0, 1.0)).toInt())
        val scheduling = state.scheduling.toMutableMap()
        grown.forEachIndexed { index, id ->
            var at = now - (SPAN_DAYS * age * (1.0 - (index + 1.0) / grown.size)).days - 1.hours
            var sched = CardScheduling(cardId = id)
            while (at < now) {
                val miss = sched.log.isNotEmpty() && (index + sched.log.size) % 7 == 0
                sched = sched.answered(if (miss) Rating.Again else Rating.Good, at, scheduler)
                at = sched.due ?: break
            }
            scheduling[id] = sched
        }
        return state.copy(scheduling = scheduling, queued = state.queued - grown.toSet())
    }
}

package net.spross.kern.box

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlin.time.DurationUnit
import net.spross.kern.fsrs.FsrsScheduler
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.Rating

/**
 * What the learner actually did today, in cards — the day's own report.
 * Every count is read live from the review logs, so the numbers hold mid-session.
 */
data class TodayReport(
    /** Answer events today, retries included. */
    val answers: Int,
    /** Today's first answers ([TallyPartKind.Introduced]). */
    val introduced: Int,
    /** Answers rated Again today. */
    val missed: Int,
    /** Today's recalls against the schedule's prediction for them ([RecallCheck]). */
    val recallCheck: RecallCheck = RecallCheck(),
) {
    /**
     * Today's other answers ([TallyPartKind.Reviewed]) —
     * a day counts the answer that settled a card among them, where a round names it apart.
     */
    val reviewed: Int get() = answers - introduced

    /**
     * Whether the day was WORKED — the difference between a day finished and a day merely clear.
     * Nothing is due in either, but only one of them was earned,
     * and a surface must never claim a finish the learner never made.
     */
    val worked: Boolean get() = answers > 0

    /**
     * The day's answers spelled out ([tallyParts]), with no settled part —
     * empty on a day that was not [worked]: an unworked day has a state, not a tally.
     */
    fun tallyParts(): List<TallyPart> = tallyParts(introduced, reviewed, settled = 0)

    /** Share of today's recalls the learner got ([RecallCheck.share]). */
    val recall: Double? get() = recallCheck.share

    /** Today's recall is clearly worse than the schedule predicted ([RecallCheck.strained]). */
    val recallStrained: Boolean get() = recallCheck.strained
}

/** What a day with nothing left to do says about the next one. */
enum class TomorrowNote {
    /** Words are queued and waiting; the round they arrive in is the answer. */
    Queued,

    /** Nothing comes back tomorrow — the day ahead is open ground. */
    Empty,

    /** Cards fall due inside tomorrow; the count is the caller's own. */
    Due,
}

/**
 * Which of the three the done day leaves the learner with.
 *
 * Queued words outrank the due count: queuing was the learner's own move,
 * a finished day composes nothing, and so the next round is where those words turn up —
 * said as a fact about that round, never as something waiting to be answered.
 * [tomorrowDue] is what [BoxEngine.dueCount] reports at [endOfTomorrow],
 * so the horizon is the engine's rather than a second local-midnight derivation.
 */
fun tomorrowNote(hasQueuedWords: Boolean, tomorrowDue: Int): TomorrowNote = when {
    hasQueuedWords -> TomorrowNote.Queued
    tomorrowDue == 0 -> TomorrowNote.Empty
    else -> TomorrowNote.Due
}

internal fun todayReport(state: BoxState, nowEpochMillis: Long, tzId: String): TodayReport {
    val zone = zoneOf(tzId)
    val start = localDate(nowEpochMillis, tzId).atStartOfDayIn(zone)
    val end = localDate(nowEpochMillis, tzId).plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone)

    var answers = 0
    var missed = 0
    var introduced = 0
    var recall = RecallCheck()
    val scheduler = FsrsScheduler(state.config.fsrsParameters())
    // why: raw schedules rather than the join — an answer really happened, and switching
    // the known language must not un-happen a day's work.
    for (sched in state.scheduling.values) {
        if (sched.log.none { it.date >= start && it.date < end }) continue
        // why: replayed in recorded order, as the box itself was built, so each answer
        // sees the memory the scheduler held when it was asked.
        var before = CardScheduling(cardId = sched.cardId)
        sched.log.forEachIndexed { index, entry ->
            val today = entry.date >= start && entry.date < end
            if (today) {
                answers += 1
                if (entry.rating == Rating.Again) missed += 1
                if (index == 0) introduced += 1
                val previous = before.log.lastOrNull()?.date
                val memory = before.memory
                if (previous != null && previous < start && memory != null) {
                    val elapsed = (entry.date - previous).toDouble(DurationUnit.DAYS)
                    val p = scheduler.algorithm.retrievability(elapsed, memory.stability)
                    recall = recall.plus(p, got = entry.rating != Rating.Again)
                }
            }
            before = before.answered(entry.rating, entry.date, scheduler)
        }
    }
    return TodayReport(
        answers = answers,
        introduced = introduced,
        missed = missed,
        recallCheck = recall,
    )
}

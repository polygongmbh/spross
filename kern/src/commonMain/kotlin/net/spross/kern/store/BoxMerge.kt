package net.spross.kern.store

import kotlin.time.Instant
import net.spross.kern.box.answered
import net.spross.kern.box.fsrsParameters
import net.spross.kern.fsrs.FsrsScheduler
import net.spross.kern.model.BoxConfig
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.ReviewLogEntry

/**
 * Two copies of the learner's boxes made one — what an import and every sync do.
 *
 * Every rule reads the history rather than the state derived from it, so the result is the
 * same whichever copy is [merge]'s first argument (but for the order of [StoredBox.queued]
 * and which known language a box keeps), and merging the result again changes nothing.
 *
 * A deletion travels as a record of when it happened — a card forgotten, an own word taken out,
 * the box reset — and beats everything older on either copy, while an answer given after it stands.
 */
object BoxMerge {

    /** Every language either side holds; one both hold is [merge]d. */
    fun merge(local: StoredBoxes, remote: StoredBoxes): StoredBoxes = StoredBoxes(
        (local.boxes.keys + remote.boxes.keys).associateWith { target ->
            val mine = local.boxes[target]
            val theirs = remote.boxes[target]
            when {
                mine == null -> theirs!!
                theirs == null -> mine
                else -> merge(mine, theirs)
            }
        },
    )

    /**
     * One language's two copies.
     *
     * - a card both answered: the logs' union, an answer equal in date and rating counted once,
     *   replayed in date order — a merged history has no single recorded order.
     *   Where one log already holds the other, that side's schedule stands as recorded.
     * - a suspension: whichever side changed it later; with no time on either side, suspended.
     * - a card's cut-off — the latest of the box's reset, the card's forgetting and, for an own word,
     *   its removal: every answer and suspension at or before it is gone.
     * - an own word removed: gone, unless it was written again or answered after the removal.
     * - the queue: [local]'s order, then what only [remote] queued, minus every card now answered;
     *   a copy that has not seen the latest reset brings no queue and no drill days.
     * - own words by id and reports by card, the later `addedAt` / `reportedAt` winning a clash.
     * - drill days: the larger count of a day — the two counts overlap, so a sum would count
     *   the drills both copies already carried twice.
     */
    fun merge(local: StoredBox, remote: StoredBox): StoredBox {
        val scheduler = FsrsScheduler(BoxConfig.product().fsrsParameters())
        val resetAt = later(local.resetAt, remote.resetAt)
        val forgottenAt = latest(local.forgottenAt, remote.forgottenAt).filterValues { after(it, resetAt) }
        val removedAt = latest(local.ownWordsRemovedAt, remote.ownWordsRemovedAt)
        val changedAt = latest(local.suspensionChangedAt, remote.suspensionChangedAt).filterValues { after(it, resetAt) }
        val cutoff = { id: String -> later(later(resetAt, forgottenAt[id]), removedAt[id]) }

        val scheduling = (local.scheduling.keys + remote.scheduling.keys + changedAt.keys)
            .mapNotNull { id -> card(id, local, remote, cutoff(id), scheduler)?.let { id to it } }
            .toMap()
        val (ownWords, gone) = (local.ownWords + remote.ownWords)
            .groupBy { it.id }.values
            .map { clash -> clash.maxBy { it.addedAt } }
            .partition { word ->
                val removed = removedAt[word.id]
                removed == null || word.addedAt > removed || word.id in scheduling
            }
        val goneIds = gone.map { it.id }.toSet()
        val current = listOf(local, remote).filter { it.resetAt == resetAt }
        val queued = current.flatMap { it.queued }.distinct()
            .filter { scheduling[it]?.memory == null && it !in goneIds }
        return StoredBox(
            source = local.source ?: remote.source,
            scheduling = scheduling,
            queued = queued,
            ownWords = ownWords.sortedWith(compareBy({ it.addedAt }, { it.id })),
            reportedIssues = (remote.reportedIssues.keys + local.reportedIssues.keys - goneIds)
                .associateWith { id ->
                    listOfNotNull(local.reportedIssues[id], remote.reportedIssues[id]).maxBy { it.reportedAt }
                },
            lastExportAt = later(local.lastExportAt, remote.lastExportAt),
            drillDays = current.flatMap { it.drillDays.keys }.toSet()
                .associateWith { day -> current.maxOf { it.drillDays[day] ?: 0 } },
            suspensionChangedAt = changedAt,
            forgottenAt = forgottenAt,
            ownWordsRemovedAt = removedAt,
            resetAt = resetAt,
        )
    }

    /** One card's merged schedule, or null where the merge leaves it unscheduled. */
    private fun card(
        id: String,
        local: StoredBox,
        remote: StoredBox,
        cutoff: Instant?,
        scheduler: FsrsScheduler,
    ): CardScheduling? {
        val mine = local.scheduling[id]?.let { since(it, cutoff, scheduler) }
        val theirs = remote.scheduling[id]?.let { since(it, cutoff, scheduler) }
        val suspended = suspended(id, local, remote, cutoff)
        val answered = when {
            mine == null || mine.log.isEmpty() -> theirs?.takeIf { it.log.isNotEmpty() }
            theirs == null || theirs.log.isEmpty() -> mine
            else -> answered(mine, theirs, scheduler)
        }
        return when {
            answered != null -> answered.copy(suspended = suspended)
            // why: an unanswered schedule is a husk holding a suspension and nothing else.
            suspended -> CardScheduling(cardId = id, suspended = true)
            else -> null
        }
    }

    /** [sched] with only the answers after [cutoff], replayed where any were dropped. */
    private fun since(sched: CardScheduling, cutoff: Instant?, scheduler: FsrsScheduler): CardScheduling {
        if (cutoff == null || sched.log.all { it.date > cutoff }) return sched
        return replay(sched.cardId, sched.log.filter { it.date > cutoff }, scheduler)
    }

    private fun answered(mine: CardScheduling, theirs: CardScheduling, scheduler: FsrsScheduler): CardScheduling {
        val myAnswers = mine.log.toSet()
        val theirAnswers = theirs.log.toSet()
        return when {
            myAnswers == theirAnswers -> if (dueOf(theirs) > dueOf(mine)) theirs else mine
            myAnswers.containsAll(theirAnswers) -> mine
            theirAnswers.containsAll(myAnswers) -> theirs
            // why: the due is the one the last answer sets — neither stored due saw every answer.
            else -> replay(mine.cardId, (myAnswers + theirAnswers).toList(), scheduler)
        }
    }

    private fun replay(id: String, entries: List<ReviewLogEntry>, scheduler: FsrsScheduler): CardScheduling =
        entries.sortedWith(compareBy<ReviewLogEntry>({ it.date }, { it.rating.value }))
            .fold(CardScheduling(cardId = id)) { sched, entry -> sched.answered(entry.rating, entry.date, scheduler) }

    private fun suspended(id: String, local: StoredBox, remote: StoredBox, cutoff: Instant?): Boolean {
        val mine = local.scheduling[id]?.suspended == true
        val theirs = remote.scheduling[id]?.suspended == true
        val mineAt = local.suspensionChangedAt[id]
        val theirsAt = remote.suspensionChangedAt[id]
        if (cutoff != null && !after(later(mineAt, theirsAt) ?: return false, cutoff)) return false
        return when {
            mineAt == theirsAt -> mine || theirs
            theirsAt == null -> mine
            mineAt == null -> theirs
            theirsAt > mineAt -> theirs
            else -> mine
        }
    }

    private fun dueOf(sched: CardScheduling): Instant = sched.due ?: Instant.DISTANT_PAST

    /** Whether [at] comes after [cutoff]; everything does where there is none. */
    private fun after(at: Instant, cutoff: Instant?): Boolean = cutoff == null || at > cutoff

    private fun latest(a: Map<String, Instant>, b: Map<String, Instant>): Map<String, Instant> =
        (a.keys + b.keys).associateWith { later(a[it], b[it])!! }

    private fun later(a: Instant?, b: Instant?): Instant? = when {
        a == null -> b
        b == null -> a
        else -> if (b > a) b else a
    }
}

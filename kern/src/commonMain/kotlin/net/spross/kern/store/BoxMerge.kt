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
 * Nothing here deletes: what one copy dropped, the other brings back.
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
     * - the queue: [local]'s order, then what only [remote] queued, minus every card now answered.
     * - own words by id and reports by card, the later `addedAt` / `reportedAt` winning a clash.
     * - drill days: the larger count of a day — the two counts overlap, so a sum would count
     *   the drills both copies already carried twice.
     */
    fun merge(local: StoredBox, remote: StoredBox): StoredBox {
        val scheduler = FsrsScheduler(BoxConfig.product().fsrsParameters())
        val changedAt = (local.suspensionChangedAt.keys + remote.suspensionChangedAt.keys)
            .associateWith { later(local.suspensionChangedAt[it], remote.suspensionChangedAt[it])!! }
        val scheduling = (local.scheduling.keys + remote.scheduling.keys + changedAt.keys)
            .mapNotNull { id -> card(id, local, remote, scheduler)?.let { id to it } }
            .toMap()
        val queued = (local.queued + remote.queued.filter { it !in local.queued })
            .filter { scheduling[it]?.memory == null }
        return StoredBox(
            source = local.source ?: remote.source,
            scheduling = scheduling,
            queued = queued,
            ownWords = (local.ownWords + remote.ownWords)
                .groupBy { it.id }.values
                .map { clash -> clash.maxBy { it.addedAt } }
                .sortedWith(compareBy({ it.addedAt }, { it.id })),
            reportedIssues = (remote.reportedIssues.keys + local.reportedIssues.keys)
                .associateWith { id ->
                    listOfNotNull(local.reportedIssues[id], remote.reportedIssues[id]).maxBy { it.reportedAt }
                },
            lastExportAt = later(local.lastExportAt, remote.lastExportAt),
            drillDays = (local.drillDays.keys + remote.drillDays.keys)
                .associateWith { maxOf(local.drillDays[it] ?: 0, remote.drillDays[it] ?: 0) },
            suspensionChangedAt = changedAt,
        )
    }

    /** One card's merged schedule, or null where the merge leaves it unscheduled. */
    private fun card(
        id: String,
        local: StoredBox,
        remote: StoredBox,
        scheduler: FsrsScheduler,
    ): CardScheduling? {
        val mine = local.scheduling[id]
        val theirs = remote.scheduling[id]
        val suspended = suspended(id, local, remote)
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

    private fun answered(mine: CardScheduling, theirs: CardScheduling, scheduler: FsrsScheduler): CardScheduling {
        val myAnswers = mine.log.toSet()
        val theirAnswers = theirs.log.toSet()
        return when {
            myAnswers == theirAnswers -> if (dueOf(theirs) > dueOf(mine)) theirs else mine
            myAnswers.containsAll(theirAnswers) -> mine
            theirAnswers.containsAll(myAnswers) -> theirs
            else -> {
                val log = (myAnswers + theirAnswers)
                    .sortedWith(compareBy<ReviewLogEntry>({ it.date }, { it.rating.value }))
                // why: the due is the one the last answer sets — neither stored due saw every answer.
                log.fold(CardScheduling(cardId = mine.cardId)) { sched, entry ->
                    sched.answered(entry.rating, entry.date, scheduler)
                }
            }
        }
    }

    private fun suspended(id: String, local: StoredBox, remote: StoredBox): Boolean {
        val mine = local.scheduling[id]?.suspended == true
        val theirs = remote.scheduling[id]?.suspended == true
        val mineAt = local.suspensionChangedAt[id]
        val theirsAt = remote.suspensionChangedAt[id]
        return when {
            mineAt == theirsAt -> mine || theirs
            theirsAt == null -> mine
            mineAt == null -> theirs
            theirsAt > mineAt -> theirs
            else -> mine
        }
    }

    private fun dueOf(sched: CardScheduling): Instant = sched.due ?: Instant.DISTANT_PAST

    private fun later(a: Instant?, b: Instant?): Instant? = when {
        a == null -> b
        b == null -> a
        else -> if (b > a) b else a
    }
}

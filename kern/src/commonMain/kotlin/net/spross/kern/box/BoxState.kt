package net.spross.kern.box

import kotlin.time.Instant
import net.spross.kern.model.BoxConfig
import net.spross.kern.model.Card
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.JoinStamp

/**
 * In-memory box aggregate for one TARGET language under the current (source, target) join.
 * [cards] is derived from the catalog join and never persisted; the rest persists.
 * Schedules and queued entries whose card does not join the current profile stay in
 * their collections untouched (inert) — they revive when the user switches back.
 */
data class BoxState(
    val config: BoxConfig,
    /**
     * Joined cards by id — the join filter for every inventory read. The catalog join
     * plus whatever [ownWords] contributes to it; nothing else may put a card here.
     */
    val cards: Map<String, Card>,
    /** Identifies the join this state was built against; plans carry it for staleness. */
    val joinStamp: JoinStamp,
    /** ONE schedule per card, keyed by card id — join-independent. */
    val scheduling: Map<String, CardScheduling> = emptyMap(),
    /** User priority queue of card ids, front first. */
    val queued: List<String> = emptyList(),
    /**
     * Words the learner wrote themselves, in the order they wrote them. Unlike
     * [cards] these ARE persisted — they are content nothing else holds, so losing
     * them would lose the word, not merely a derivation of it.
     */
    val ownWords: List<OwnWord> = emptyList(),
    /**
     * Content problems the learner filed, by card id. Persisted and kept across a
     * [BoxEngine.reset] for the same reason [ownWords] is: a report is something they
     * WROTE, not progress the box computed, and clearing what the box knows must never
     * throw away what it holds.
     */
    val reportedIssues: Map<String, ReportedIssue> = emptyMap(),
    /**
     * When the learner last copied or mailed their words and reports out; null until
     * they ever have. What "only what is new" measures against — see [Feedback].
     */
    val lastExportAt: Instant? = null,
    /** Drill answers per day key ([dayKey]); a drill touches no card, so no log holds them. */
    val drillDays: Map<String, Int> = emptyMap(),
    /**
     * When the learner last suspended or revived each card, by card id.
     * The flag itself rides on the schedule; this is what lets a merge tell a fresh revival
     * from a stale suspension ([net.spross.kern.store.BoxMerge]), and it outlives a revived
     * husk the box drops.
     */
    val suspensionChangedAt: Map<String, Instant> = emptyMap(),
    /**
     * When the learner last dropped each card's answers ([BoxEngine.forget]), by card id.
     * Like the two below, a deletion record: the box no longer holds what was deleted,
     * so only this tells a merge that a copy still holding it is out of date
     * ([net.spross.kern.store.BoxMerge]).
     */
    val forgottenAt: Map<String, Instant> = emptyMap(),
    /** When each own word was taken back out, by its id — removed, merged onto a catalog word, or cleared with the outbox. */
    val ownWordsRemovedAt: Map<String, Instant> = emptyMap(),
    /** When each card was last queued or unqueued, by card id, so a merge keeps a removal while a later re-queue wins. */
    val queueChangedAt: Map<String, Instant> = emptyMap(),
    /** When each card's report was last dismissed or cleared with the outbox, by card id. */
    val reportsDismissedAt: Map<String, Instant> = emptyMap(),
    /** When the learner last reset the box ([BoxEngine.reset]); null where they never have. */
    val resetAt: Instant? = null,
    /** How much of the target the learner said they knew ([BoxEngine.place]); null where they were never asked. */
    val placement: BoxPlacement? = null,
)


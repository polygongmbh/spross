package net.spross.kern.store

import kotlin.time.Instant
import net.spross.kern.box.BoxPlacement
import net.spross.kern.box.BoxState
import net.spross.kern.box.OwnWord
import net.spross.kern.box.OwnWords
import net.spross.kern.box.ReportedIssue
import net.spross.kern.box.answerDays
import net.spross.kern.box.mergeAnswerDays
import net.spross.kern.model.BoxConfig
import net.spross.kern.model.Card
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.JoinStamp
import net.spross.kern.model.Language

/**
 * One target language's box as the store keeps it: what the learner did and wrote, and
 * nothing the build can work out again. Schedules arrive already replayed from their own
 * logs, so everything but `due` is this build's reading of them.
 */
data class StoredBox(
    /**
     * The known language the box was last studied under, or null in a document written
     * before the store recorded it.
     *
     * The target names the file; this names the other half of the pair the progress was
     * made under. Kept because the file travels: a restore that did not know it would
     * re-open every card — and every own word ([OwnWord.joins]) — under whichever known
     * language the receiving device happened to be set to.
     */
    val source: Language? = null,
    val scheduling: Map<String, CardScheduling> = emptyMap(),
    val queued: List<String> = emptyList(),
    val ownWords: List<OwnWord> = emptyList(),
    val reportedIssues: Map<String, ReportedIssue> = emptyMap(),
    val lastExportAt: Instant? = null,
    val drillDays: Map<String, Int> = emptyMap(),
    /** When each card's suspension last changed ([BoxState.suspensionChangedAt]). */
    val suspensionChangedAt: Map<String, Instant> = emptyMap(),
    /** The deletion records ([BoxState.forgottenAt], [BoxState.ownWordsRemovedAt], [BoxState.queueChangedAt], [BoxState.reportsDismissedAt], [BoxState.resetAt]). */
    val forgottenAt: Map<String, Instant> = emptyMap(),
    val ownWordsRemovedAt: Map<String, Instant> = emptyMap(),
    val queueChangedAt: Map<String, Instant> = emptyMap(),
    val reportsDismissedAt: Map<String, Instant> = emptyMap(),
    val resetAt: Instant? = null,
    /** The placement the box was given ([BoxState.placement]). */
    val placement: BoxPlacement? = null,
) {
    /**
     * Something the learner did or wrote. A language they only ever opened has a file like
     * any other, and [BoxBackup] leaves it out rather than carry an emptiness that would
     * overwrite a real box on the phone the file lands on.
     * A deletion record is content: left behind, the copy it deleted from would come back.
     */
    val hasContent: Boolean
        get() = scheduling.isNotEmpty() || queued.isNotEmpty() ||
            ownWords.isNotEmpty() || reportedIssues.isNotEmpty() || drillDays.isNotEmpty() ||
            forgottenAt.isNotEmpty() || ownWordsRemovedAt.isNotEmpty() ||
            queueChangedAt.isNotEmpty() || reportsDismissedAt.isNotEmpty() || resetAt != null

    /**
     * Attach a fresh catalog join to obtain a live [BoxState]. Calibration belongs to the
     * BUILD — steps, retention and caps are decisions this version makes — so the product
     * configuration is applied here rather than carried in the file.
     *
     * The learner's own words are joined in here rather than by the caller: they are the
     * box's own content, and a caller that had to remember to merge them would one day forget.
     */
    fun join(cards: List<Card>, joinStamp: JoinStamp): BoxState = BoxState(
        config = BoxConfig.product(),
        cards = (cards + OwnWords.cards(ownWords, joinStamp.source, joinStamp.target))
            .associateBy { it.id },
        joinStamp = joinStamp,
        scheduling = scheduling,
        queued = queued,
        ownWords = ownWords,
        reportedIssues = reportedIssues,
        lastExportAt = lastExportAt,
        drillDays = drillDays,
        suspensionChangedAt = suspensionChangedAt,
        forgottenAt = forgottenAt,
        ownWordsRemovedAt = ownWordsRemovedAt,
        queueChangedAt = queueChangedAt,
        reportsDismissedAt = reportsDismissedAt,
        resetAt = resetAt,
        placement = placement,
    )

    companion object {
        fun of(state: BoxState): StoredBox = StoredBox(
            source = state.joinStamp.source,
            scheduling = state.scheduling,
            queued = state.queued,
            ownWords = state.ownWords,
            reportedIssues = state.reportedIssues,
            lastExportAt = state.lastExportAt,
            drillDays = state.drillDays,
            suspensionChangedAt = state.suspensionChangedAt,
            forgottenAt = state.forgottenAt,
            ownWordsRemovedAt = state.ownWordsRemovedAt,
            queueChangedAt = state.queueChangedAt,
            reportsDismissedAt = state.reportsDismissedAt,
            resetAt = state.resetAt,
            placement = state.placement,
        )
    }
}

/**
 * Every target language the learner has — which is what ONE store file holds, and why the
 * cross-language streak needs no second read of anything.
 */
data class StoredBoxes(val boxes: Map<Language, StoredBox> = emptyMap()) {

    /** The store with [state]'s own language written back into it. */
    fun with(state: BoxState): StoredBoxes =
        StoredBoxes(boxes + (state.joinStamp.target to StoredBox.of(state)))

    /**
     * An import or a sync: every language [other] carries is merged into the one held here
     * ([BoxMerge]), and a language it says nothing about is left exactly as it was.
     */
    fun merging(other: StoredBoxes): StoredBoxes = BoxMerge.merge(this, other)

    /**
     * The language answered most recently — where a restore onto a phone with no box yet
     * opens, being the one the learner was last in. A file with nothing answered opens on
     * whichever language it lists first.
     */
    fun lastStudied(): Language? = boxes.maxByOrNull { (_, box) ->
        box.scheduling.values.maxOfOrNull { it.log.lastOrNull()?.date ?: Instant.DISTANT_PAST }
            ?: Instant.DISTANT_PAST
    }?.key

    /** Answers per day across every language but [target] — the cross-language streak's input. */
    fun answerDaysExcept(target: Language, tzId: String): Map<String, Int> = mergeAnswerDays(
        boxes.filterKeys { it != target }.values.map { answerDays(it.scheduling, tzId, it.drillDays) },
    )

    companion object {
        val EMPTY: StoredBoxes = StoredBoxes()
    }
}

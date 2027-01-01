package net.spross.app

import net.spross.kern.box.BoxBrowser
import net.spross.kern.catalog.pronunciation
import net.spross.kern.design.SampleTrees
import net.spross.kern.model.Card
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.RoundSummary
import net.spross.kern.session.SessionRun
import net.spross.kern.session.SessionRunState

data class SessionUi(
    val card: Card?,               // null ⇒ a board or, drained, the summary
    /** The learner said they cannot listen this run: a card asked by ear starts in writing. */
    val cannotListen: Boolean = false,
    val segments: List<AnswerOutcome>,
    val remaining: Int,
    /** Whether an endless refill would yield anything — what "Weiter üben" turns on. */
    val canPracticeMore: Boolean,
    /** What the finished round's summary says; null while a card is up. */
    val summary: RoundSummary? = null,
    /** The cards of the pairs board on screen; null where the step is a card or the summary. */
    val board: List<String>? = null,
)

/**
 * Whether the card's own form can be heard RIGHT NOW — the one fact kern's
 * `presentationRole` cannot have. Three ways it cannot, and each asks by sight
 * rather than putting up a card with nothing in it: no recording and no
 * voice, reading aloud switched off, and TalkBack, which suppresses every autoplay
 * so nothing may speak over the screen reader. A volume turned down is not one of
 * them: the screen asks for it to come up instead (`VolumeHint`).
 */
internal fun AppModel.audible(card: Card): Boolean {
    if (pronouncer.muted || pronouncer.readsScreenAloud) return false
    val pronunciation = catalog?.pronunciation(card.target.lang, card.target.text) ?: return false
    return pronouncer.canPronounce(pronunciation)
}

/** What the session screen draws for [active]: its current card's turn, or the summary once drained. */
internal fun AppModel.sessionUiFor(active: SessionRunState): SessionUi {
    val state = active.box
    val card = active.currentCardId?.let { state.cards[it] }
    active.boardCardIds?.let { board ->
        return SessionUi(
            card = null,
            segments = active.segments, remaining = active.remaining,
            canPracticeMore = false, board = board,
        )
    }
    return if (card == null) {
        // why: the day is folded and the numbers refreshed before this runs
        // (`DayBooked` precedes it in [dispatch]), so the finish names the streak
        // the answer just extended rather than the one it started with.
        val streakDays = numbers.stats?.streak ?: 0
        val sample = sampleTreesAge?.let(SampleTrees::round)
        val summary = if (sample != null) {
            RoundSummary.withArea(active, sample, streakDays, now(), tz())
        } else {
            val order = catalog?.let { cat -> numbers.stats?.let { BoxBrowser.areaNames(cat, it) } }.orEmpty()
            RoundSummary.of(active, order, streakDays, now(), tz())
        }
        SessionUi(
            card = null,
            segments = active.segments, remaining = 0,
            // why: `DayBooked` precedes this in [dispatch], so [BoxNumbers.homeStanding] was
            // taken against the box this summary is for — asking again would compose
            // the same round a second time.
            canPracticeMore = numbers.homeStanding?.canPracticeMore == true,
            summary = summary,
        )
    } else {
        SessionUi(
            card = card,
            cannotListen = active.cannotListen,
            segments = active.segments,
            remaining = active.remaining,
            // why: only the finished round shows this, and composing a whole round
            // to fill a field no card on screen reads is a pause between cards.
            canPracticeMore = numbers.homeStanding?.canPracticeMore == true,
        )
    }
}

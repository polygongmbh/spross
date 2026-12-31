package net.spross.app

import net.spross.kern.box.BoxBrowser
import net.spross.kern.box.BoxEngine
import net.spross.kern.catalog.pronunciation
import net.spross.kern.design.SampleTrees
import net.spross.kern.model.Card
import net.spross.kern.model.EmojiCue
import net.spross.kern.model.PresentationRole
import net.spross.kern.model.TurnAnswer
import net.spross.kern.model.PromptForm
import net.spross.kern.model.emojiCue
import net.spross.kern.model.presentationRole
import net.spross.kern.model.turnAnswer
import net.spross.kern.model.turnPrompt
import net.spross.kern.session.AnswerOutcome
import net.spross.kern.session.RoundSummary
import net.spross.kern.session.SessionRun
import net.spross.kern.session.SessionRunState

data class SessionUi(
    val card: Card?,               // null ⇒ a board or, drained, the summary
    val role: PresentationRole?,
    val promptForm: PromptForm?,   // the form the turn asks with (`turnPrompt`)
    /** Whether a produce or hear turn is typed or recalled; [TurnAnswer.Typed] elsewhere. */
    // layer-ok: the drained branch has no turn — every real one carries kern's rule
    val turnAnswer: TurnAnswer = TurnAnswer.Typed,
    /** `reviewCount == 0` — the word is being taught, so a miss is still written out. */
    val firstExposure: Boolean = false,
    /** A word that already sticks is never slowed down by a write-out. */
    val arrived: Boolean = false,
    /** Whether the word has cleared the settled bar (picks target-language notes). */
    val settled: Boolean = false,
    /** The learner said they cannot listen this run: a card asked by ear starts in writing. */
    val cannotListen: Boolean = false,
    /** Which face carries the picture; null when the word has none. */
    val emojiCue: EmojiCue?,
    val segments: List<AnswerOutcome>,
    val remaining: Int,
    /** Whether an endless refill would yield anything — what "Weiter üben" turns on. */
    val canPracticeMore: Boolean,
    /** What the finished round's summary says; null while a card is up. */
    val summary: RoundSummary? = null,
    /** The cards of the pairs board on screen; null where the step is a card or the summary. */
    val board: List<String>? = null,
)

private fun AppModel.hasArrived(cardId: String): Boolean =
    box?.let { BoxEngine.hasArrived(it, cardId) } == true

private fun AppModel.hasSettled(cardId: String): Boolean =
    box?.let { BoxEngine.hasSettled(it, cardId) } == true

/**
 * Whether the card's own form can be heard RIGHT NOW — the one fact kern's
 * [presentationRole] cannot have. Three ways it cannot, and each asks by sight
 * rather than putting up a card with nothing in it: no recording and no
 * voice, reading aloud switched off, and TalkBack, which suppresses every autoplay
 * so nothing may speak over the screen reader. A volume turned down is not one of
 * them: the screen asks for it to come up instead (`VolumeHint`).
 */
private fun AppModel.audible(card: Card): Boolean {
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
            card = null, role = null, promptForm = null, emojiCue = null,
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
            card = null, role = null, promptForm = null,
            emojiCue = null,
            segments = active.segments, remaining = 0,
            // why: `DayBooked` precedes this in [dispatch], so [BoxNumbers.homeStanding] was
            // taken against the box this summary is for — asking again would compose
            // the same round a second time.
            canPracticeMore = numbers.homeStanding?.canPracticeMore == true,
            summary = summary,
        )
    } else {
        val count = state.scheduling[card.id]?.reviewCount ?: 0
        val arrived = hasArrived(card.id)
        val settled = hasSettled(card.id)
        val role = presentationRole(count, arrived, audible(card))
        val promptForm = turnPrompt(card, role, count, arrived)
        SessionUi(
            card = card,
            role = role,
            promptForm = promptForm,
            turnAnswer = turnAnswer(card.id, count, settled),
            // The two facts the turn's write-out rule is decided on, read where the
            // count already is: a word being taught is written once as it is met,
            // and one past the growing bar is
            // never slowed down.
            firstExposure = count == 0,
            arrived = arrived,
            settled = settled,
            cannotListen = active.cannotListen,
            emojiCue = card.emoji?.let { emojiCue(role, arrived) },
            segments = active.segments,
            remaining = active.remaining,
            // why: only the finished round shows this, and composing a whole round
            // to fill a field no card on screen reads is a pause between cards.
            canPracticeMore = numbers.homeStanding?.canPracticeMore == true,
        )
    }
}

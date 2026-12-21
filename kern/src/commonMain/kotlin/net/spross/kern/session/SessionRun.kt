package net.spross.kern.session

import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.box.TallyPartKind
import net.spross.kern.box.tallyKind
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.Rating
import net.spross.kern.model.SessionPlan
import net.spross.kern.store.SaveScope

/**
 * The session run as pure state plus one reducer, the one machine both apps drive.
 *
 * Time discipline as everywhere in kern: `nowEpochMillis`/`tzId` come from the caller.
 * No default arguments: they do not cross the ObjC boundary, so every entry point is explicit.
 */
object SessionRun {

    /** No run yet: a closed, finished shell around the box. */
    fun idle(box: BoxState): SessionRunState = SessionRunState(
        box = box, step = SessionStep.Completed, queue = emptyList(), total = 0,
        tally = RoundTally(),
        endless = false, finished = true, active = false, joinStamp = null,
    )

    /** The box changed outside the run (a word queued, settings edited) — carry it in. */
    fun withBox(state: SessionRunState, box: BoxState): SessionRunState = state.copy(box = box)

    fun reduce(
        state: SessionRunState,
        intent: SessionIntent,
        nowEpochMillis: Long,
        tzId: String,
    ): SessionReduction = when (intent) {
        SessionIntent.Start -> begin(
            state, SessionComposer.composeSession(state.box, nowEpochMillis, tzId),
            SessionOpening.Day, nowEpochMillis, tzId,
        )
        SessionIntent.StartExtra -> startExtra(state, nowEpochMillis, tzId)
        SessionIntent.StartShort -> startShort(state, nowEpochMillis, tzId)
        is SessionIntent.Answer -> answer(state, intent.rating, intent.sharers, nowEpochMillis, tzId)
        is SessionIntent.AnswerBoard -> answerBoard(state, intent.ratings, nowEpochMillis, tzId)
        SessionIntent.SuspendCurrent -> suspendCurrent(state, nowEpochMillis, tzId)
        SessionIntent.CannotListen -> unchanged(state.copy(cannotListen = state.active))
        SessionIntent.ContinueEndless -> continueEndless(state, nowEpochMillis, tzId)
        SessionIntent.RecomposeIfStale -> recompose(state, nowEpochMillis, tzId)
        SessionIntent.Finish -> finish(state)
        SessionIntent.Close -> close(state, nowEpochMillis, tzId)
    }

    /**
     * The extra round is [SessionComposer.composeRound] itself — the day-done question is
     * [SessionComposer.composeSession]'s alone, and a round the learner opens is an ordinary one.
     *
     * why: one composer for every round,
     * so an extra round never arrives as a wall of first sights or a wall of cards dragged forward from days out.
     */
    private fun startExtra(state: SessionRunState, nowEpochMillis: Long, tzId: String): SessionReduction {
        val plan = SessionComposer.composeRound(state.box, nowEpochMillis, tzId)
        return if (plan.isEmpty) unchanged(state) else begin(state, plan, SessionOpening.Extra, nowEpochMillis, tzId)
    }

    /**
     * The short round is [SessionComposer.composeShortRound] — the day's own round taken
     * short, so it opens on exactly the days the full one does and closes the same way.
     */
    private fun startShort(state: SessionRunState, nowEpochMillis: Long, tzId: String): SessionReduction {
        val plan = SessionComposer.composeShortRound(state.box, nowEpochMillis, tzId)
        return if (plan.isEmpty) unchanged(state) else begin(state, plan, SessionOpening.Short, nowEpochMillis, tzId)
    }

    private fun begin(
        state: SessionRunState,
        plan: SessionPlan,
        opening: SessionOpening,
        nowEpochMillis: Long,
        tzId: String,
    ): SessionReduction = advance(
        state.copy(
            queue = plan.queue, total = plan.queue.size,
            tally = RoundTally(),
            endless = false, finished = false, active = true, joinStamp = plan.joinStamp,
            opening = opening, startBox = state.box, cannotListen = false,
            boardDueAt = PairsPlacement.FIRST_AFTER,
        ),
        emptyList(),
        nowEpochMillis,
        tzId,
    )

    /**
     * Apply one answer — every answer event is an FSRS review — then advance.
     * A sharer the learner has met is booked alike and leaves the queue as a board's cards do;
     * one never met stays new, to be taught as its own card.
     */
    private fun answer(
        state: SessionRunState,
        rating: Rating,
        sharers: List<String>,
        nowEpochMillis: Long,
        tzId: String,
    ): SessionReduction {
        val cardId = state.currentCardId ?: return unchanged(state)
        val met = sharers.filter { id -> state.box.scheduling[id]?.let { it.memory != null && !it.suspended } == true }
        val booked = (listOf(cardId) + met).distinct()
        return advance(booking(state, booked.map { it to rating }, nowEpochMillis), listOf(SessionEffect.Save(SaveScope.BOX)), nowEpochMillis, tzId)
    }

    /**
     * Apply a cleared board's answers, one FSRS review per card in board order, then advance.
     * The board's cards leave the queue wherever they stood; the next board waits [PairsPlacement.SPACING] answers.
     */
    private fun answerBoard(state: SessionRunState, ratings: List<Rating>, nowEpochMillis: Long, tzId: String): SessionReduction {
        val ids = state.boardCardIds ?: return unchanged(state)
        if (ratings.size != ids.size) return unchanged(state)
        val booked = booking(state, ids.zip(ratings), nowEpochMillis)
        val next = booked.copy(boardDueAt = booked.tally.answered + PairsPlacement.SPACING)
        return advance(next, listOf(SessionEffect.Save(SaveScope.BOX)), nowEpochMillis, tzId)
    }

    /**
     * One FSRS review per card, in order; each leaves the queue wherever it stood and counts in the tally,
     * and one from outside the queue joins the total, so the count on screen keeps adding up.
     */
    private fun booking(state: SessionRunState, answers: List<Pair<String, Rating>>, nowEpochMillis: Long): SessionRunState {
        var box = state.box
        var tally = state.tally
        for ((cardId, rating) in answers) {
            val before = box.scheduling[cardId] ?: CardScheduling(cardId = cardId)
            box = BoxEngine.answer(box, cardId, rating, nowEpochMillis)
            val kind = box.scheduling[cardId]?.let { tallyKind(before, it) } ?: TallyPartKind.Reviewed
            tally += RoundAnswer(cardId, rating, kind)
        }
        val done = answers.map { it.first }.toSet()
        val queued = state.queue.toSet()
        return state.copy(
            box = box,
            tally = tally,
            queue = state.queue.filterNot { it in done },
            total = state.total + done.count { it !in queued },
        )
    }

    /**
     * Suspend the card on screen and step past it.
     * It counts as nothing — no entry in [SessionRunState.tally] —
     * so the round it leaves is the round the learner actually did.
     * [SessionRunState.total] shrinks with it: the count on screen is a promise,
     * and a word taken out of the round was never owed.
     */
    private fun suspendCurrent(
        state: SessionRunState,
        nowEpochMillis: Long,
        tzId: String,
    ): SessionReduction {
        val cardId = state.currentCardId ?: return unchanged(state)
        val box = BoxEngine.setSuspended(state.box, cardId, true, nowEpochMillis)
        val next = state.copy(
            box = box,
            queue = state.queue.drop(1),
            // why: never below what has been answered — `segments` draws one part per
            // rating, and a total under that would claim fewer parts than it holds.
            total = maxOf(state.total - 1, state.answered),
        )
        return advance(next, listOf(SessionEffect.Save(SaveScope.BOX)), nowEpochMillis, tzId)
    }

    /**
     * Next step: composed queue → endless refill (only once asked for) → done.
     *
     * why: no mid-run drain.
     * Cards coming due while the learner sits there stay out of the queue,
     * so "12/30" never quietly becomes "12/37" and the finish line holds still for someone counting down to it.
     * They are still due — the summary offers them as extra practice.
     */
    private fun advance(
        state: SessionRunState,
        effects: List<SessionEffect>,
        nowEpochMillis: Long,
        tzId: String,
    ): SessionReduction {
        val next = state.queue.firstOrNull()
        if (next != null) {
            val step = PairsPlacement.board(state)?.let { SessionStep.Board(it) } ?: SessionStep.Card(next)
            return SessionReduction(state.copy(step = step), effects)
        }
        if (state.endless) {
            refilled(state, nowEpochMillis, tzId)?.let { return SessionReduction(it, effects) }
        }
        val done = finish(state)
        return SessionReduction(done.state.copy(step = SessionStep.Completed), effects + done.effects)
    }

    /**
     * Pull the next endless batch onto the queue; null when dry.
     *
     * A refill is a round like any other, pull-aheads included: spacing spent on the
     * soonest-due cards costs nearly nothing (`docs/growth-evidence.md`), and withholding them
     * only made every refill an all-new one. So the run ends when the learner closes it rather
     * than when the catalog does — which is what "endless" is asked for.
     */
    private fun refilled(state: SessionRunState, nowEpochMillis: Long, tzId: String): SessionRunState? {
        val more = SessionComposer.composeRound(state.box, nowEpochMillis, tzId).queue
        if (more.isEmpty()) return null
        return state.copy(queue = more, total = state.total + more.size, step = SessionStep.Card(more.first()))
    }

    /** Endless stays asked-for even when the refill comes back dry — the run just stays on its summary. */
    private fun continueEndless(state: SessionRunState, nowEpochMillis: Long, tzId: String): SessionReduction {
        val asked = state.copy(endless = true)
        val refilled = refilled(asked, nowEpochMillis, tzId) ?: return unchanged(asked)
        // Re-open so the next finish books the new delta.
        return unchanged(refilled.copy(finished = false))
    }

    /**
     * The box's join moved under a running session (source switch, catalog update)
     * → recompose against the live join, as the round that opened the run.
     */
    private fun recompose(state: SessionRunState, nowEpochMillis: Long, tzId: String): SessionReduction {
        val stamp = state.joinStamp
        if (!state.active || state.finished || stamp == null || stamp == state.box.joinStamp) {
            return unchanged(state)
        }
        val plan = when (state.opening) {
            SessionOpening.Day -> SessionComposer.composeSession(state.box, nowEpochMillis, tzId)
            SessionOpening.Extra -> SessionComposer.composeRound(state.box, nowEpochMillis, tzId)
            SessionOpening.Short -> SessionComposer.composeShortRound(state.box, nowEpochMillis, tzId)
        }
        return advance(
            state.copy(
                queue = plan.queue,
                total = state.answered + plan.queue.size,
                joinStamp = plan.joinStamp,
            ),
            emptyList(), nowEpochMillis, tzId,
        )
    }

    /**
     * Close the run out. Every answer is already in the box and the day is counted off the
     * logs, so nothing is booked here — only the surfaces drawn from the box are behind,
     * which is why this save carries the snapshots.
     */
    private fun finish(state: SessionRunState): SessionReduction {
        if (state.finished) return unchanged(state)
        return SessionReduction(
            state.copy(finished = true),
            listOf(SessionEffect.Save(SaveScope.BOX_AND_SNAPSHOTS), SessionEffect.DayBooked),
        )
    }

    /**
     * Close the run. The step and queue stay as they were — the platform may still be animating
     * the summary away and needs its content; a start resets everything anyway.
     */
    private fun close(state: SessionRunState, nowEpochMillis: Long, tzId: String): SessionReduction {
        val ended = if (!state.finished && state.answered > 0) {
            finish(state)
        } else {
            unchanged(state)
        }
        return SessionReduction(
            ended.state.copy(finished = true, endless = false, active = false),
            ended.effects + SessionEffect.DayBooked,
        )
    }

    private fun unchanged(state: SessionRunState) = SessionReduction(state, emptyList())
}

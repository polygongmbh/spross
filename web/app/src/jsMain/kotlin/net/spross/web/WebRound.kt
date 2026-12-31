@file:OptIn(ExperimentalJsExport::class)

package net.spross.web

import net.spross.kern.box.BoxEngine
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.design.ChoiceTile
import net.spross.kern.model.PluralForm
import net.spross.kern.model.presentationRole
import net.spross.kern.model.turnAnswer
import net.spross.kern.model.turnPrompt
import net.spross.kern.session.AnswerControls
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.CatalogAnswerGrader
import net.spross.kern.session.ChoicePool
import net.spross.kern.session.Cue
import net.spross.kern.session.PairsBoard
import net.spross.kern.session.PairsBoards
import net.spross.kern.session.PairsEffect
import net.spross.kern.session.PairsIntent
import net.spross.kern.session.Question
import net.spross.kern.session.SessionIntent
import net.spross.kern.session.SessionRun
import net.spross.kern.session.SessionRunState
import net.spross.kern.session.TurnEffect
import net.spross.kern.session.TurnFeedback
import net.spross.kern.session.TurnIntent
import net.spross.kern.session.TurnMachine
import net.spross.kern.session.TurnState
import net.spross.kern.session.controls
import net.spross.kern.session.question
import net.spross.kern.session.reading

/**
 * One round over the open box: the phone's own [SessionRun], each card through [TurnMachine]
 * and each board of pairs through [PairsBoards], with every answer written back into [app]'s box.
 * Begun by [WebApp.round]; the page draws [card] or [board] and hands every intent in.
 */
@JsExport
class WebRound private constructor(private val app: WebApp, private var run: SessionRunState) {
    private val target = run.box.joinStamp.target
    private val source = run.box.joinStamp.source
    private val words = AnswerNormalizer(app.catalog.languages.getValue(target))
    private val meanings = AnswerNormalizer(app.catalog.languages.getValue(source))
    private val grader = CatalogAnswerGrader(words, run.box.cards.values.toList())
    private var turn: TurnState? = null
    private var machine: TurnMachine? = null
    private var pairs: PairsBoard? = null

    /** `card`, `board` or `done`. */
    fun step(): String = when {
        turn != null -> "card"
        pairs != null -> "board"
        else -> "done"
    }

    /** The card on screen; null where the step is not a card. */
    fun card(): WebTurn? = turn?.let { view(it) }

    /** The board on screen; null where the step is not a board. */
    fun board(): WebBoard? = pairs?.let { board ->
        fun faces(list: List<net.spross.kern.session.PairsFace>) =
            list.map { WebFace(it.text, it.lang, board.state(it).name.lowercase()) }.toTypedArray()
        WebBoard(faces(board.words), faces(board.meanings), board.cleared)
    }

    fun position(): Int = run.position
    fun total(): Int = run.total

    /** Every answer so far, as `right`/`almost`/`wrong`. */
    fun segments(): Array<String> = run.segments.map { it.name.lowercase() }.toTypedArray()

    /** What the finished round did, by kind (`introduced`, `reviewed`, `settled`), each `kind count`. */
    fun summary(): Array<String> = run.tally.parts().map { "${it.kind.name.lowercase()} ${it.count}" }.toTypedArray()

    // MARK: - A card

    fun input(text: String, nowMillis: Double) = turnIntent(TurnIntent.InputChanged(text), nowMillis)
    fun submit(text: String, nowMillis: Double) = turnIntent(TurnIntent.Submit(text), nowMillis)
    fun showOptions(nowMillis: Double) = turnIntent(TurnIntent.ShowOptions, nowMillis)
    fun choose(option: String, nowMillis: Double) = turnIntent(TurnIntent.Choose(option), nowMillis)
    fun confirm(nowMillis: Double) = turnIntent(TurnIntent.ConfirmPending, nowMillis)
    fun beatElapsed(nowMillis: Double) =
        if (pairs != null) boardIntent(PairsIntent.Done, nowMillis) else turnIntent(TurnIntent.AdvanceElapsed, nowMillis)
    fun giveUp(nowMillis: Double) = turnIntent(TurnIntent.GiveUp, nowMillis)
    fun copySubmit(text: String, nowMillis: Double) = turnIntent(TurnIntent.CopySubmit(text), nowMillis)
    fun skipCopy(nowMillis: Double) = turnIntent(TurnIntent.SkipCopy, nowMillis)
    fun showPromptText(nowMillis: Double): WebEffects {
        run = SessionRun.reduce(run, SessionIntent.CannotListen, nowMillis.toLong(), app.tzId).state
        return turnIntent(TurnIntent.ShowPromptText, nowMillis)
    }

    // MARK: - A board

    /** A tap on the [index]th face of the `word` or `meaning` column. */
    fun tapBoard(side: String, index: Int, nowMillis: Double): WebEffects {
        val board = pairs ?: return WebEffects()
        val column = if (side == "word") board.words else board.meanings
        val face = column.getOrNull(index) ?: return WebEffects()
        return boardIntent(PairsIntent.Tap(face), nowMillis)
    }

    /** The cleared board's Next, where no beat runs. */
    fun boardDone(nowMillis: Double) = boardIntent(PairsIntent.Done, nowMillis)

    // MARK: - Reducing

    private fun turnIntent(intent: TurnIntent, nowMillis: Double): WebEffects {
        val state = turn ?: return WebEffects()
        val reduction = machine!!.reduce(state, intent, nowMillis.toLong())
        turn = reduction.state
        var out = WebEffects()
        for (effect in reduction.effects) {
            out = when (effect) {
                is TurnEffect.Answer -> booked(SessionIntent.Answer(effect.grade, effect.sharers), nowMillis, out)
                is TurnEffect.PrimeField -> out.copy(primeField = effect.text)
                is TurnEffect.Cued -> cued(effect.cue, out)
            }
        }
        return out
    }

    private fun boardIntent(intent: PairsIntent, nowMillis: Double): WebEffects {
        val board = pairs ?: return WebEffects()
        val reduction = PairsBoards.reduce(board, intent, nowMillis.toLong())
        pairs = reduction.board
        var out = WebEffects()
        for (effect in reduction.effects) {
            out = when (effect) {
                is PairsEffect.Answer -> booked(SessionIntent.AnswerBoard(effect.grades), nowMillis, out)
                is PairsEffect.Cued -> cued(effect.cue, out)
            }
        }
        return out
    }

    private fun cued(cue: Cue, out: WebEffects): WebEffects = when (cue) {
        is Cue.ArmAdvance -> out.copy(beatMs = cue.beat.delayMs.toInt())
        Cue.CancelAdvance -> out.copy(cancelBeat = true)
        is Cue.Tone -> out.copy(tone = cue.kind.name.lowercase())
        Cue.ReleaseFocus -> out.copy(releaseFocus = true)
    }

    /** The turn or board is over: the run books it, the box is written back, and the next step goes up. */
    private fun booked(intent: SessionIntent, nowMillis: Double, out: WebEffects): WebEffects {
        run = SessionRun.reduce(run, intent, nowMillis.toLong(), app.tzId).state
        app.box = run.box
        begin(nowMillis)
        return out.copy(booked = true)
    }

    /** The step the run stands on, set up exactly as the apps set it up. */
    private fun begin(nowMillis: Double) {
        val box = run.box
        turn = null
        machine = null
        pairs = run.boardCardIds?.let { PairsBoards.deal(box, it, nowMillis.toLong(), nowMillis.toLong()) }
        val card = run.currentCardId?.let { box.cards[it] } ?: return
        val count = box.scheduling[card.id]?.reviewCount ?: 0
        val arrived = BoxEngine.hasArrived(box, card.id)
        val audible = target in app.voices ||
            app.saying(card.target.lang, card.target.text, null).recordingPath != null
        val role = presentationRole(count, arrived, audible)
        val settled = BoxEngine.hasSettled(box, card.id)
        val m = TurnMachine(grader, words, meanings)
        machine = m
        turn = m.begin(
            card = card,
            role = role,
            promptForm = turnPrompt(card, role, count, arrived),
            firstExposure = count == 0,
            arrived = arrived,
            nowEpochMillis = nowMillis.toLong(),
            pool = ChoicePool.of(box, app.catalog.languages),
            answer = turnAnswer(card.id, count, settled),
            cannotListen = run.cannotListen,
            wordSettled = settled,
        )
    }

    private fun view(state: TurnState): WebTurn {
        val q = state.question
        val c = state.controls
        val reading = state.reading(app.catalog, target in app.voices)
        val slot = c.slot
        val choices = slot as? AnswerControls.Slot.Choices
        return WebTurn(
            key = q.key,
            prompt = side(q.prompt),
            answer = side(q.answer),
            opens = q.opens,
            emoji = q.emoji,
            emojiCue = q.emojiCue.name.lowercase(),
            plural = when (val p = q.closing.plural) {
                is PluralForm.Form -> p.text
                PluralForm.SameAsSingular -> "="
                PluralForm.PluralOnly -> "only"
                null -> null
            },
            alternates = q.closing.alternates.map { it.text }.toTypedArray(),
            note = q.closing.note,
            otherWord = q.otherWord?.word,
            slot = when (slot) {
                is AnswerControls.Slot.Typed -> "typed"
                is AnswerControls.Slot.WriteOut -> "writeout"
                is AnswerControls.Slot.Choices -> "choices"
                null -> "none"
                else -> "other"
            },
            slotLang = when (slot) {
                is AnswerControls.Slot.Typed -> slot.lang
                is AnswerControls.Slot.WriteOut -> slot.lang
                else -> null
            },
            slotAsk = when (slot) {
                is AnswerControls.Slot.Typed -> LanguageChoices.answerPlaceholder(app.catalog, slot.lang)
                is AnswerControls.Slot.WriteOut -> LanguageChoices.writeOutPlaceholder(app.catalog, slot.lang)
                else -> null
            },
            options = choices?.options?.map {
                WebOption(it, ChoiceTile.of(it, choices.answer, state.tilesChosen).name.lowercase())
            }?.toTypedArray() ?: emptyArray(),
            held = choices?.held == true,
            recallPauseMs = state.recallPauseMs.toInt(),
            fieldFeedback = when (c.fieldFeedback) {
                TurnFeedback.Neutral -> "neutral"
                TurnFeedback.Correct -> "correct"
                is TurnFeedback.Almost -> "almost"
                TurnFeedback.Revealed -> "revealed"
            },
            correction = (state.feedback as? TurnFeedback.Almost)?.shownForm,
            primary = c.primary?.name?.lowercase(),
            confirm = c.confirm?.name?.lowercase(),
            giveUp = c.giveUp?.name?.lowercase(),
            cantListen = c.cantListen,
            promptSaying = reading.prompt?.let { app.saying(it.lang, it.form, it.article) },
            answerSaying = reading.answer?.let { app.saying(it.lang, it.form, it.article) },
        )
    }

    private fun side(s: Question.Side): WebSide = WebSide(
        text = s.text,
        lang = s.lang,
        form = s.form.name.lowercase(),
        article = s.article,
        gender = s.gender?.name?.lowercase(),
    )

    internal companion object {
        fun start(app: WebApp, extra: Boolean, nowMillis: Double): WebRound? {
            val box = app.box ?: return null
            val intent = if (extra) SessionIntent.StartExtra else SessionIntent.Start
            val run = SessionRun.reduce(SessionRun.idle(box), intent, nowMillis.toLong(), app.tzId).state
            if (run.completed) return null
            return WebRound(app, run).also { it.begin(nowMillis) }
        }
    }
}

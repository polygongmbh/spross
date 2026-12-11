@file:OptIn(ExperimentalJsExport::class)

package net.spross.web.review

import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.CatalogSource
import net.spross.kern.catalog.pronunciation
import net.spross.kern.model.JoinStamp
import net.spross.kern.model.PluralForm
import net.spross.kern.model.ClosingNote
import net.spross.kern.model.presentationRole
import net.spross.kern.model.turnAnswer
import net.spross.kern.model.turnPrompt
import net.spross.kern.session.AnswerControls
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.CatalogAnswerGrader
import net.spross.kern.session.Cue
import net.spross.kern.session.Question
import net.spross.kern.session.Saying
import net.spross.kern.session.SelfGrading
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
import net.spross.kern.store.BoxBackup
import net.spross.kern.store.StoredBoxes

/**
 * Browser adapter for the review round: the phone's own [SessionRun] and [TurnMachine],
 * driven by a page over one box from a [BoxBackup] document — the file an export writes
 * and the document sync carries.
 *
 * Everything the page draws is narrowed to JS-clean types (no Long, no List, no sealed
 * classes): epoch millis cross as Double, enums as their lowercased names.
 * [read] answers a catalog-relative path with the file's text, or null where it does not exist.
 * [voiceLangs] are the languages the browser has a speech voice for — the one fact kern cannot know.
 */
@JsExport
class WebReview(
    read: (String) -> String?,
    backupJson: String,
    private val source: String,
    private val target: String,
    private val tzId: String,
    voiceLangs: Array<String>,
) {
    private val catalog: Catalog = Catalog.load(
        object : CatalogSource {
            override fun read(path: String): String? = read(path)
        },
    )
    private val stored: StoredBoxes = BoxBackup.decode(backupJson)
    private val voices = voiceLangs.toSet()
    private val words = AnswerNormalizer(catalog.languages.getValue(target))
    private val meanings = AnswerNormalizer(catalog.languages.getValue(source))
    private val grader: CatalogAnswerGrader
    private var run: SessionRunState
    private var turn: TurnState? = null
    private var machine: TurnMachine? = null

    init {
        val opened = BoxEngine.open(
            stored.boxes[target],
            catalog.join(source, target),
            JoinStamp(source, target, catalog.fingerprint),
        )
        grader = CatalogAnswerGrader(words, opened.box.cards.values.toList())
        run = SessionRun.idle(opened.box)
    }

    fun dueCount(nowMillis: Double): Int = BoxEngine.dueCount(run.box, nowMillis.toLong())

    /** Opens the day's round; false where it comes back empty. */
    fun start(nowMillis: Double): Boolean {
        run = SessionRun.reduce(run, SessionIntent.Start, nowMillis.toLong(), tzId).state
        beginTurn(nowMillis)
        return turn != null
    }

    /** The card on screen, or null once the round is done. */
    fun view(): WebTurn? = turn?.let { view(it) }

    fun input(text: String, nowMillis: Double): WebEffects = turnIntent(TurnIntent.InputChanged(text), nowMillis)
    fun submit(text: String, nowMillis: Double): WebEffects = turnIntent(TurnIntent.Submit(text), nowMillis)
    fun reveal(nowMillis: Double): WebEffects = turnIntent(TurnIntent.Reveal, nowMillis)
    fun confirm(nowMillis: Double): WebEffects = turnIntent(TurnIntent.ConfirmPending, nowMillis)
    fun beatElapsed(nowMillis: Double): WebEffects = turnIntent(TurnIntent.AdvanceElapsed, nowMillis)
    fun giveUp(nowMillis: Double): WebEffects = turnIntent(TurnIntent.GiveUp, nowMillis)
    fun copySubmit(text: String, nowMillis: Double): WebEffects = turnIntent(TurnIntent.CopySubmit(text), nowMillis)
    fun skipCopy(nowMillis: Double): WebEffects = turnIntent(TurnIntent.SkipCopy, nowMillis)
    fun showPromptText(nowMillis: Double): WebEffects = turnIntent(TurnIntent.ShowPromptText, nowMillis)

    /** [verdict] is `unknown`, `tough` or `knew` ([SelfGrading.Verdict]). */
    fun selfGrade(verdict: String, nowMillis: Double): WebEffects = turnIntent(
        TurnIntent.SelfGrade(SelfGrading.Verdict.entries.first { it.name.lowercase() == verdict }),
        nowMillis,
    )

    /** Every answer of the run so far, as `right`/`almost`/`wrong`. */
    fun segments(): Array<String> = run.segments.map { it.name.lowercase() }.toTypedArray()

    /** The whole backup with this box written back — what a download saves and a sync push carries. */
    fun exportBackup(): String = BoxBackup.encode(stored.with(run.box))

    private fun turnIntent(intent: TurnIntent, nowMillis: Double): WebEffects {
        val state = turn ?: return WebEffects()
        val reduction = machine!!.reduce(state, intent, nowMillis.toLong())
        turn = reduction.state
        var out = WebEffects()
        for (effect in reduction.effects) {
            out = when (effect) {
                is TurnEffect.Answer -> {
                    run = SessionRun.reduce(run, SessionIntent.Answer(effect.rating), nowMillis.toLong(), tzId).state
                    beginTurn(nowMillis)
                    out.copy(rating = effect.rating.name.lowercase(), saved = true, finished = turn == null)
                }
                is TurnEffect.PrimeField -> out.copy(primeField = effect.text)
                is TurnEffect.Cued -> when (val cue = effect.cue) {
                    is Cue.ArmAdvance -> out.copy(beatMs = cue.beat.delayMs.toInt())
                    Cue.CancelAdvance -> out.copy(cancelBeat = true)
                    is Cue.Tone -> out.copy(tone = cue.kind.name.lowercase())
                    Cue.ReleaseFocus -> out.copy(releaseFocus = true)
                }
            }
        }
        return out
    }

    /** The turn the run's current card arrives with, decided exactly as the apps decide it. */
    private fun beginTurn(nowMillis: Double) {
        val box: BoxState = run.box
        val card = run.currentCardId?.let { box.cards[it] }
        if (card == null) {
            turn = null
            return
        }
        val count = box.scheduling[card.id]?.reviewCount ?: 0
        val arrived = BoxEngine.hasArrived(box, card.id)
        val audible = target in voices ||
            catalog.pronunciation(card.target.lang, card.target.text).recordingPath != null
        val role = presentationRole(card.id, count, arrived, audible)
        val m = TurnMachine(grader, words, meanings)
        machine = m
        turn = m.begin(
            card = card,
            role = role,
            promptForm = turnPrompt(card, role, count, arrived),
            firstExposure = count == 0,
            arrived = arrived,
            nowEpochMillis = nowMillis.toLong(),
            answer = turnAnswer(card.id, count, BoxEngine.hasSettled(box, card.id)),
            cannotListen = run.cannotListen,
        )
    }

    private fun view(state: TurnState): WebTurn {
        val q = state.question
        val c = state.controls
        val reading = state.reading(catalog, target in voices)
        val slot = c.slot
        return WebTurn(
            key = q.key,
            position = run.position,
            total = run.total,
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
            note = when (val n = q.closing.note) {
                is ClosingNote.Own -> n.text
                is ClosingNote.AlsoMeans -> n.meanings.joinToString(" / ")
                null -> null
            },
            otherWord = q.otherWord?.word,
            slot = when (slot) {
                is AnswerControls.Slot.Typed -> "typed"
                is AnswerControls.Slot.WriteOut -> "writeOut"
                AnswerControls.Slot.SelfGrade -> "selfGrade"
                null -> "none"
                else -> "other"
            },
            slotLang = when (slot) {
                is AnswerControls.Slot.Typed -> slot.lang
                is AnswerControls.Slot.WriteOut -> slot.lang
                else -> null
            },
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
            promptSaying = reading.prompt?.let { saying(it) },
            answerSaying = reading.answer?.let { saying(it) },
        )
    }

    private fun side(s: Question.Side): WebSide = WebSide(
        text = s.text,
        lang = s.lang,
        form = s.form.name.lowercase(),
        article = s.article,
        gender = s.gender?.name?.lowercase(),
    )

    /** A recording where the catalog holds one for the form; else the page's voice says [WebSaying.utterance]. */
    private fun saying(s: Saying): WebSaying {
        val p = catalog.pronunciation(s.lang, s.form, s.article)
        return WebSaying(p.utterance, p.lang, p.recordingPath, p.leadMs.toInt(), p.endMs.toInt())
    }
}

@JsExport
class WebSide internal constructor(
    val text: String?,
    val lang: String?,
    /** [Question.Form] by name: `word`, `sound`, … */
    val form: String,
    val article: String?,
    val gender: String?,
)

@JsExport
class WebSaying internal constructor(
    val utterance: String,
    val lang: String,
    /** Catalog-relative path of the recording; null → the page's voice. */
    val recordingPath: String?,
    val leadMs: Int,
    val endMs: Int,
)

/**
 * One review card and the controls under it, as kern's [Question] and [AnswerControls] state them.
 * Nothing is worded: the page labels every control itself.
 */
@JsExport
class WebTurn internal constructor(
    val key: String,
    val position: Int,
    val total: Int,
    val prompt: WebSide,
    /** Shown only while [opens]. */
    val answer: WebSide,
    val opens: Boolean,
    val emoji: String?,
    /** `upfront` or `onreveal` ([net.spross.kern.model.EmojiCue]). */
    val emojiCue: String,
    /** The plural, or the catalog's sentinel `=`/`only`; null for none. */
    val plural: String?,
    val alternates: Array<String>,
    val note: String?,
    val otherWord: String?,
    /** `typed`, `writeOut`, `selfGrade` or `none`. */
    val slot: String,
    val slotLang: String?,
    val fieldFeedback: String,
    val correction: String?,
    /** `submit`, `reveal`, or null. */
    val primary: String?,
    /** `always`, `whennobeat`, or null. */
    val confirm: String?,
    /** `skip`, `next`, or null. */
    val giveUp: String?,
    val cantListen: Boolean,
    val promptSaying: WebSaying?,
    val answerSaying: WebSaying?,
)

/** What one intent asks of the page: a beat to arm or cancel, a tone, a primed field, a booked rating. */
@JsExport
class WebEffects internal constructor(
    /** Arm the beat: call [WebReview.beatElapsed] after this many ms; 0 arms none. */
    val beatMs: Int = 0,
    val cancelBeat: Boolean = false,
    /** `correct`, `almost`, `wrong` or `reveal`. */
    val tone: String? = null,
    val primeField: String? = null,
    val releaseFocus: Boolean = false,
    /** The rating booked when a turn ended; the run has moved to the next card. */
    val rating: String? = null,
    /** The box changed: persist [WebReview.exportBackup]. */
    val saved: Boolean = false,
    val finished: Boolean = false,
) {
    internal fun copy(
        beatMs: Int = this.beatMs,
        cancelBeat: Boolean = this.cancelBeat,
        tone: String? = this.tone,
        primeField: String? = this.primeField,
        releaseFocus: Boolean = this.releaseFocus,
        rating: String? = this.rating,
        saved: Boolean = this.saved,
        finished: Boolean = this.finished,
    ) = WebEffects(beatMs, cancelBeat, tone, primeField, releaseFocus, rating, saved, finished)
}

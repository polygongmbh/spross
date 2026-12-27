@file:OptIn(ExperimentalJsExport::class)

package net.spross.web

/*
 * What the page draws, narrowed to JS-clean types: no Long, no List, no sealed classes.
 * Nothing here is worded — the page labels every control from its own copy.
 */

/**
 * A language as the onboarding's pickers list it: its code, its tile label (flag and own name),
 * and the second line under it — its name in the page's language, English.
 */
@JsExport
class WebLanguage internal constructor(val code: String, val label: String, val subtitle: String?)

/** What today's round holds; [kind] is a [net.spross.kern.session.SessionOfferKind] by name. */
@JsExport
class WebHome internal constructor(
    val kind: String,
    val reviews: Int,
    val newCards: Int,
    val doneToday: Int,
    val canPracticeMore: Boolean,
    val streak: Int,
    val active: Int,
)

@JsExport
class WebShelfGroup internal constructor(
    val id: String,
    val title: String,
    val emojis: String,
    /** The group the Box opens on ([net.spross.kern.box.BoxBrowser.defaultExpandedGroupId]). */
    val opensFirst: Boolean,
    val areas: Array<WebShelf>,
)

/** One area: its naming, its progress, and its control ([net.spross.kern.box.ShelfControl] by name). */
@JsExport
class WebShelf internal constructor(
    val area: String,
    val title: String,
    val subtitle: String?,
    val emoji: String,
    val total: Int,
    val settled: Int,
    val growing: Int,
    val queueable: Int,
    val queued: Int,
    /** `queue`, `unqueue`, `allqueued` or `settled`. */
    val control: String,
)

/** One word on a shelf; [state] is `suspended`, `queued`, `plain`, or its stage (`fresh`, `growing`, `settled`, `lapsed`). */
@JsExport
class WebCardRow internal constructor(
    val id: String,
    val emoji: String?,
    val article: String?,
    val target: String,
    val source: String,
    val state: String,
)

@JsExport
class WebSide internal constructor(
    val text: String?,
    val lang: String?,
    /** [net.spross.kern.session.Question.Form] by name: `word`, `sound`, … */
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
    /** dB to apply at play time; the file itself is never altered. */
    val gainDb: Double,
)

/** One tile of a choice turn; [tile] is a [net.spross.kern.design.ChoiceTile] by name. */
@JsExport
class WebOption internal constructor(val text: String, val tile: String)

/** One card of the round and the controls under it, as kern's `Question` and `AnswerControls` state them. */
@JsExport
class WebTurn internal constructor(
    val key: String,
    val prompt: WebSide,
    /** Shown only while [opens]. */
    val answer: WebSide,
    val opens: Boolean,
    val emoji: String?,
    /** `upfront` or `onreveal`. */
    val emojiCue: String,
    /** The plural, or the catalog's sentinel `=`/`only`; null for none. */
    val plural: String?,
    val alternates: Array<String>,
    val note: String?,
    val otherWord: String?,
    /** `typed`, `writeout`, `choices` or `none`. */
    val slot: String,
    val slotLang: String?,
    /** What a typed slot asks for, in the language it wants ("Auf Deutsch …"). */
    val slotAsk: String?,
    val options: Array<WebOption>,
    /** The tiles keep their place, blank, for the recall pause; a tap on one shows them early. */
    val held: Boolean,
    /** How long the page lets the prompt stand alone before calling `showOptions`. */
    val recallPauseMs: Int,
    val fieldFeedback: String,
    val correction: String?,
    /** `submit`, or null. */
    val primary: String?,
    /** `always`, `whennobeat`, or null. */
    val confirm: String?,
    /** `skip`, `next`, or null. */
    val giveUp: String?,
    val cantListen: Boolean,
    val promptSaying: WebSaying?,
    val answerSaying: WebSaying?,
)

/** One face of a pairs board; [state] is `open`, `selected`, `missed` or `matched`. */
@JsExport
class WebFace internal constructor(val text: String, val lang: String, val state: String)

@JsExport
class WebBoard internal constructor(val words: Array<WebFace>, val meanings: Array<WebFace>, val cleared: Boolean)

/** What one intent asks of the page: a beat to arm or cancel, a tone, a primed field, a booked answer. */
@JsExport
class WebEffects internal constructor(
    /** Arm the beat: call `beatElapsed` after this many ms; 0 arms none. */
    val beatMs: Int = 0,
    val cancelBeat: Boolean = false,
    /** `correct`, `almost`, `wrong` or `reveal`. */
    val tone: String? = null,
    val primeField: String? = null,
    val releaseFocus: Boolean = false,
    /** A card or board was booked into the box: save `WebApp.document()`, and the round has moved on. */
    val booked: Boolean = false,
) {
    internal fun copy(
        beatMs: Int = this.beatMs,
        cancelBeat: Boolean = this.cancelBeat,
        tone: String? = this.tone,
        primeField: String? = this.primeField,
        releaseFocus: Boolean = this.releaseFocus,
        booked: Boolean = this.booked,
    ) = WebEffects(beatMs, cancelBeat, tone, primeField, releaseFocus, booked)
}

/** One credit row: every recording one author gave one language under one license. */
@JsExport
class WebCredit internal constructor(
    val language: String,
    val author: String,
    val license: String,
    /** The deed; null for the public domain, which has none. */
    val licenseUrl: String?,
    val files: Array<WebCreditFile>,
)

@JsExport
class WebCreditFile internal constructor(val label: String, val pageUrl: String)

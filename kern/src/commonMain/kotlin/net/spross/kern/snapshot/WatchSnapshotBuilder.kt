package net.spross.kern.snapshot

import kotlin.time.Instant
import kotlinx.serialization.Serializable
import net.spross.kern.box.BoxState
import net.spross.kern.box.Inventory
import net.spross.kern.box.Statistics
import net.spross.kern.box.Urgency
import net.spross.kern.model.Card
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.EmojiCue
import net.spross.kern.model.FormTag
import net.spross.kern.model.Language
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.PromptSide
import net.spross.kern.model.shape
import net.spross.kern.model.article
import net.spross.kern.model.emojiCue
import net.spross.kern.model.presentationRole
import net.spross.kern.model.recognitionPrompt
import net.spross.kern.session.AnswerPace
import net.spross.kern.session.ChoicePool
import net.spross.kern.session.MultipleChoice
import net.spross.kern.session.Pace
import net.spross.kern.session.SharedForms
import net.spross.kern.store.StoreJson
import net.spross.kern.trainer.letters

/**
 * Phone-side builder of the watch application-context snapshot, v7:
 * one entry per CARD with BOTH sides pre-resolved, so the watch stays pure
 * Swift and never joins. [WatchEntryDto.nextRole]/[WatchEntryDto.promptForm]
 * are resolved from the log count at build time; the watch presents
 * accordingly: multiple choice in both roles, never typed.
 * [WatchEntryDto.distractors] ships the multiple-choice tiles already ranked
 * and already on the entry's own option side, so the watch only shuffles.
 * Capped at [ENTRY_CAP] to stay under the ~60 KB `updateApplicationContext`
 * limit, and at [MAX_TEXT_CHARS] per side so nothing arrives that a tile
 * cannot hold.
 */
object WatchSnapshotBuilder {
    const val SCHEMA_VERSION: Int = 11
    const val ENTRY_CAP: Int = 120

    /**
     * Longest text the watch will carry, per side. Four tiles in a 2×2 grid on a
     * 41 mm face hold about this much before the words shrink past reading, and a
     * four-way pick between sentences is exposure rather than recall anyway — a
     * longer phrase is taught on the phone, where it has a card to itself.
     *
     * Unlike [ENTRY_CAP] this is not a wire budget but a legibility one, so it
     * gates the option POOL as well: a distractor too long for its tile breaks
     * the question exactly as badly as an answer too long for its tile.
     */
    const val MAX_TEXT_CHARS: Int = 24

    private const val RECOGNIZE = "recognize"

    fun build(
        state: BoxState,
        nowEpochMillis: Long,
        languages: Map<Language, LanguageInfo> = emptyMap(),
    ): String =
        StoreJson.encodeSorted(
            WatchSnapshotDoc.serializer(),
            doc(state, nowEpochMillis, languages),
        )

    /**
     * [languages] are `languages.json`'s: [MultipleChoice.optionForm] reads their
     * `optionalVerbPrefixes`, and each side's articles and spelling key which concepts show a form alike.
     * A language missing from the map keeps every verb in its citation form and adds no fold of its own.
     */
    internal fun doc(
        state: BoxState,
        nowEpochMillis: Long,
        languages: Map<Language, LanguageInfo> = emptyMap(),
    ): WatchSnapshotDoc {
        val citationPrefixes = languages.mapValues { it.value.optionalVerbPrefixes }
        val target = state.joinStamp.target
        val now = Instant.fromEpochMilliseconds(nowEpochMillis)
        val ranked = Inventory.active(state).mapNotNull { sched ->
            if (sched.memory == null) return@mapNotNull null
            val due = sched.due ?: return@mapNotNull null
            // why: one predicate for both lists below — a card the watch cannot
            // render is also a card it must not offer as somebody else's tile.
            if (!fitsOnWatch(state.cards.getValue(sched.cardId))) return@mapNotNull null
            Ranked(due <= now, sched)
        }
        val urgency = compareBy<Ranked, CardScheduling>(Urgency.weakestFirst) { it.sched }
        // why: the cap fills due-first, so the watch never under-reports due cards,
        // then soonest-due, so a night without the phone still finds tomorrow's
        // cards aboard; what it keeps then ships weakest first — the practice order,
        // which the due batch and the complication read too.
        val (due, ahead) = ranked.partition { it.isDue }
        val entries = (due.sortedWith(urgency) + ahead.sortedBy { it.sched.due })
            .take(ENTRY_CAP)
            .sortedWith(urgency)
            .map { entry(it.sched, state.cards.getValue(it.sched.cardId), Statistics.hasArrived(it.sched)) }
        // why: options are drawn from every card the learner has met, not just the
        // capped entries — the cap is a wire budget, and a pool that small leaves a
        // question no same-class company to keep. Unscheduled cards stay out: a word
        // first met as somebody else's wrong answer is no longer new when it arrives.
        val pool = ranked.map { state.cards.getValue(it.sched.cardId) }
        // why: the index and both option sides are the POOL's, not an entry's —
        // built once here rather than once per shipped entry, which would be most
        // of what a snapshot costs.
        val shared = SharedForms.printed(languageInfo(languages, target), pool)
        val prompts = SharedForms.prompts(languageInfo(languages, state.joinStamp.source), pool)
        val fresh = ranked.filterNot { Statistics.hasArrived(it.sched) }.map { it.sched.cardId }.toSet()
        val reviewCounts = ranked.associate { it.sched.cardId to it.sched.reviewCount }
        val options = ChoicePool(pool, reviewCounts, fresh, citationPrefixes)
        return WatchSnapshotDoc(
            schemaVersion = SCHEMA_VERSION,
            chromeLanguage = chromeLanguage(state),
            pair = "${state.joinStamp.source}-${state.joinStamp.target}",
            generated = nowEpochMillis,
            entries = entries.map { offer(it, state, options, shared, prompts) },
            grading = ChoiceClockDto(
                AnswerPace.BASE_MS, AnswerPace.READ_MS_PER_CHAR, AnswerPace.SLOW_FACTOR, AnswerPace.RECALL_FACTOR,
                Pace.Quick.mark, Pace.Slow.mark,
            ),
        )
    }

    /**
     * Whether every form [card] can put on the watch clears [MAX_TEXT_CHARS].
     * Both sides count, since either can be the option side once the role flips,
     * and their `teaches` count with them — a rotated prompt form
     * (`recognitionPrompt`) or tile is rendered just as the canonical one is.
     */
    private fun fitsOnWatch(card: Card): Boolean =
        listOf(card.source, card.target).all { side ->
            (listOf(side.text) + side.teaches).all { it.letters().size <= MAX_TEXT_CHARS }
        }

    private data class Ranked(val isDue: Boolean, val sched: CardScheduling)

    private data class BuiltEntry(val dto: WatchEntryDto, val promptTag: FormTag?)

    /**
     * [built] with its multiple-choice options resolved: the wrong ones ranked out
     * of [pool], and its own [WatchEntryDto.optionForm] whenever the form it is
     * offered in differs from the form it is taught in. Every option is read on
     * ENTRY's side and form — never on its own, or the watch would offer source meanings
     * and target words, or singulars and plurals, in the same question.
     */
    private fun offer(
        built: BuiltEntry,
        state: BoxState,
        options: ChoicePool,
        shared: SharedForms,
        prompts: SharedForms,
    ): WatchEntryDto {
        val entry = built.dto
        val role = entry.nextRole
        val card = state.cards.getValue(entry.cardId)
        val answer = options.own(role == RECOGNIZE, card, built.promptTag)
        // why: a concept the prompt stands for as well answers it too — offered as the wrong tile,
        // it marks a right answer wrong — and shares the review. Asked what a word means, that is every concept printing
        // the word; asked for the word, every concept whose meaning shows alike — the phone's rule (`TurnGrading.sharers`).
        val sharers = if (role == RECOGNIZE) {
            shared.concepts(entry.promptForm, card)
        } else {
            prompts.concepts(card.source.text, card)
        }.map { it.id }.distinct()
        return entry.copy(
            optionForm = answer.text.takeIf { it != sideText(entry, role) },
            distractors = MultipleChoice.distractors(
                answer = answer,
                candidates = options.candidates(role == RECOGNIZE, entry.cardId, sharers.toSet(), built.promptTag),
            ),
            sharers = sharers,
        )
    }

    private fun languageInfo(languages: Map<Language, LanguageInfo>, lang: Language): LanguageInfo =
        languages[lang] ?: LanguageInfo(lang, lang, lang, flag = "")

    /** [dto]'s taught text on the side a question in [role] asks the learner to pick. */
    private fun sideText(dto: WatchEntryDto, role: String): String =
        if (role == RECOGNIZE) dto.sourceText else dto.targetText

    private fun entry(sched: CardScheduling, card: Card, arrived: Boolean): BuiltEntry {
        val reviewCount = sched.reviewCount
        // The watch plays nothing, so a hear turn falls back to recognition as on a silent phone.
        val nextRole = presentationRole(reviewCount, arrived, audible = false)
        val cue = emojiCue(nextRole, arrived)
        val prompt = recognitionPrompt(card, reviewCount, arrived)
        val isRecognize = nextRole.shape.asks != PromptSide.Source
        return BuiltEntry(
            dto = WatchEntryDto(
                cardId = card.id,
                sourceText = card.source.text,
                targetText = card.target.text,
                // The picture rides on the field that names WHEN it may be seen, so the
                // watch cannot show a reveal one early by reading the wrong key. Exactly
                // one of the two is ever set, and neither for a card with no emoji.
                emoji = card.emoji?.takeIf { cue == EmojiCue.Upfront },
                revealEmoji = card.emoji?.takeIf { cue == EmojiCue.OnReveal },
                article = card.target.article,
                gender = wireGender(card),
                due = sched.due!!.toEpochMilliseconds(),
                nextRole = if (isRecognize) RECOGNIZE else "produce",
                promptForm = prompt.text,
            ),
            // A produce watch entry always prompts `sourceText` (citation), never an inflected form.
            promptTag = if (isRecognize) prompt.tag else null,
        )
    }
}

/** Watch document; dates are epoch millis for trivial Swift decoding. */
@Serializable
internal data class WatchSnapshotDoc(
    val schemaVersion: Int,
    /** The language the watch's and the complication's chrome is written in (`chromeLanguage`). */
    val chromeLanguage: String,
    /** The language pair the entries are written for (`source-target`), so the watch can tell a switch from a refresh. */
    val pair: String,
    val generated: Long,
    val entries: List<WatchEntryDto>,
    val grading: ChoiceClockDto,
)

/**
 * [AnswerPace]'s figures, so the wrist's pause, haptic and speed mark read kern's numbers;
 * the rating the schedule books is the phone's, from the facts the answer event carries.
 */
@Serializable
internal data class ChoiceClockDto(
    val baseMs: Long,
    val perCharMs: Long,
    val slowFactor: Double,
    val recallFactor: Double,
    val quickMark: String,
    val slowMark: String,
)

/**
 * One drainable card with both sides. [nextRole] "produce": prompt [sourceText],
 * reveal the target family. "recognize":
 * prompt [promptForm] (the rotated target form), reveal [sourceText] decorated.
 * [emoji]/[revealEmoji] split the picture by the emoji policy's cue — the first may
 * be seen from frame one, the second only once the answer is out. [distractors] are
 * the ranked wrong options for THIS entry's role — the watch picks three and
 * shuffles them with the answer, which it reads off [optionForm].
 */
@Serializable
internal data class WatchEntryDto(
    val cardId: String,
    val sourceText: String,
    val targetText: String,
    val emoji: String? = null,
    /**
     * The same picture where the policy holds it back — shown once the tile is
     * tapped and nothing is left to give away. Its own field rather than a flag
     * beside [emoji], so a surface that shows pictures upfront cannot leak one by
     * forgetting to read the flag.
     */
    val revealEmoji: String? = null,
    /** The article shown in front of [targetText] — and only in front of it, never a rotated [promptForm]. */
    val article: String? = null,
    /** `masculine`/`feminine`/`neuter` ([wireGender]); the tint reads this, never [article]. */
    val gender: String? = null,
    val due: Long,
    val nextRole: String,
    val promptForm: String,
    val distractors: List<String> = emptyList(),
    /**
     * This entry's own option, when it is offered in a different form than its
     * canonical text — a rotated `teaches` form ([MultipleChoice.offeredForms]) or one
     * stripped of its class marker ([MultipleChoice.optionForm]); absent whenever the
     * two agree. The reveal keeps the taught form.
     */
    val optionForm: String? = null,
    /** The met cards whose prompt in this role is this entry's own: the watch books its answer for each too. */
    val sharers: List<String> = emptyList(),
)

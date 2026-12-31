package net.spross.kern.model

/**
 * `Adjective` is the catch-all for non-noun, non-verb single words —
 * adjectives, adverbs, and interjections (`draußen`, `immer`, `Vorsicht`).
 * Engine-wise it is a plain word: introducible on its own, never phrase-gated,
 * never verb-prefix-stripped.
 *
 * `Phrase` vs `Idiom` is meaning, not length or word count: a `Phrase` says what its
 * words say (`i-dont-understand` = "to-understand" negated) and MAY link those words as
 * `components` to gate its unlock (`kern/README.md`); an `Idiom` is figurative — its meaning isn't
 * read off its parts — so `components` is rejected on it at parse time
 * (`CatalogParser.kt`), and it always wears [IDIOM_EMOJI] instead of a per-concept one.
 * A `Phrase` with `components: []` is still literal, just gated by nothing (seed order).
 */
enum class CardKind { Noun, Verb, Adjective, Phrase, Idiom }

/**
 * Fixed kind-marker emoji for every idiom card. Deliberately uniform across all
 * idiom concepts — never a per-concept meaning cue like other kinds' emoji — so a
 * learner recognizes "this is figurative" from the glyph alone, before reading
 * either language's text, on the very first exposure (`Catalog.kt` applies it at
 * join time; a per-concept `emoji` is rejected on idiom concepts at parse time).
 */
const val IDIOM_EMOJI = "🎭"

/**
 * The glyph a kind wears where a card carries no picture of its own — verbs and
 * phrases never get a seed emoji, so in a list of them every row would otherwise
 * start with the same blank.
 *
 * Kern's rather than each app's, and for once not because a rule lives here: it is
 * a MAP, and a map two platforms each keep is a map that ends up disagreeing,
 * until the same word wears two different pictures.
 */
fun kindEmoji(kind: CardKind): String = when (kind) {
    CardKind.Noun -> "🧩"
    CardKind.Verb -> "⚡"
    CardKind.Adjective -> "✨"
    CardKind.Phrase -> "💬"
    CardKind.Idiom -> IDIOM_EMOJI
}

/** One concept rendered in one language, as joined for a concrete (source, target) profile. */
data class Realization(
    val lang: Language,
    /** Canonical answer/display form. */
    val text: String,
    /** Distinct-knowledge alternates — rotate through recognition prompts, all accepted. */
    val teaches: List<String> = emptyList(),
    /** Accepted surface forms of the same knowledge — grading/display only, never prompted. */
    val accepts: List<String> = emptyList(),
    /** Inflected forms beside [text] — gender, number, case or noun class, each tagged. */
    val forms: List<TaggedForm> = emptyList(),
    /** Alternative valid word orders of the same sentence — scramble-only, never prompted. */
    val orders: List<String> = emptyList(),
    /** Language-specific bare facts (`article`/`gender`/`plural`, …). */
    val grammar: Map<String, String> = emptyMap(),
    /**
     * Already selected by the profile's SOURCE language at join time — the UI cannot leak.
     * Always null on a card's [Card.source]: a note explains the language it sits on, and
     * that side's language is the one the learner already speaks.
     */
    val note: String? = null,
    /** Note written in [lang] itself, shown once the word has settled (`noteFor`). */
    val targetNote: String? = null,
) {
    /** The note for this word: target-language once [settled] (if authored), else [note]. */
    fun noteFor(settled: Boolean): String? = if (settled) targetNote ?: note else note
}

/**
 * Derived, language-symmetric card for one (source, target) profile.
 * Derived at load from the catalog join — never persisted.
 */
data class Card(
    /**
     * The concept's catalog slug — globally unique, never contains `|` or `/`.
     * Area-independent on purpose: reclassifying a concept keeps its schedule.
     */
    val id: String,
    val kind: CardKind,
    val area: String,
    val emoji: String?,
    /**
     * [emoji] depicts the meaning itself, plainly enough to stand in for the word (🍎 apple, 🐕 dog):
     * what a face showing the picture alone needs (the memory game's picture deck).
     * False wherever the picture is only a cue or an anchor (`catalog/areas/README.md`).
     */
    val depicts: Boolean = false,
    /** The picture a tagged form wears instead of [emoji] (`f` → 👩‍🏫). */
    val formEmoji: Map<FormTag, String> = emptyMap(),
    /** Global catalog position (groups → areas → concepts), join-independent. */
    val seedIndex: Int,
    /**
     * Phrase component card ids (slugs), already filtered to components the
     * TARGET realizes — the unlock gate reads them as-is.
     */
    val components: List<String>,
    /** Known-language side (the prompt on produce). */
    val source: Realization,
    /** Learning-language side (the answer on produce, the prompt on recognize). */
    val target: Realization,
)

/** The picture a prompt in [tag] shows: the form's own where the concept gives it one. */
fun Card.emojiFor(tag: FormTag?): String? = tag?.let { formEmoji[it] } ?: emoji

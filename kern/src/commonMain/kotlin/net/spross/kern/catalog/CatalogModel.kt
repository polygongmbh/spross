package net.spross.kern.catalog

import net.spross.kern.box.PlacementLevel
import net.spross.kern.model.CardKind
import net.spross.kern.model.FormTag
import net.spross.kern.model.Language
import net.spross.kern.model.TaggedForm
import net.spross.kern.trainer.NumbersReading
import net.spross.kern.trainer.PhraseTemplate
import net.spross.kern.trainer.SwahiliConcord

/** One ordered group from `areas.json`. */
data class AreaGroup(
    val id: String,
    /** The group's illustrative icon, language-neutral like [areaEmojis]; required by the parser. */
    val emoji: String,
    val titles: Map<Language, String>,
    /** Area names in manifest order — the default progression within this group. */
    val areas: List<String>,
    /**
     * area → illustrative emoji, language-neutral display metadata owned by the manifest.
     * Total over [areas]: the parser requires an emoji on every entry.
     */
    val areaEmojis: Map<String, String>,
    /** The placement level this group ends, from its `level` key: a level's floor is this group's last word shelf. */
    val level: PlacementLevel? = null,
) {
    /**
     * The heading in [source], then [Catalog.FALLBACK_SOURCE], then the id itself —
     * a manifest that forgot one language still names its group, and one named by its id is a visible content bug rather than a blank.
     */
    fun title(source: Language): String =
        titles[source] ?: titles[Catalog.FALLBACK_SOURCE] ?: id.replaceFirstChar { it.uppercaseChar() }

    /** [title] after [emoji], the way a level's choice lists its groups. */
    fun label(source: Language): String = "$emoji ${title(source)}"
}

/** A target language a source can learn, with its joinable concept count. */
data class AvailableTarget(
    val code: Language,
    val name: String,
    val conceptCount: Int,
)

/** Language-neutral concept as authored in `<area>/concepts.json`. */
internal data class CatalogConcept(
    val area: String,
    val slug: String,
    val kind: CardKind,
    val emoji: String?,
    /** [emoji] shows the meaning itself, so the picture alone can stand for the word ([net.spross.kern.model.Card.depicts]). */
    val depicts: Boolean = false,
    /** The picture a tagged form wears instead of [emoji] (`f` → 👩‍🏫). */
    val formEmoji: Map<FormTag, String>,
    /** Same-area word slugs (phrases only). */
    val components: List<String>,
    /** Global catalog position across groups → areas → concepts. */
    val seedIndex: Int,
) {
    /**
     * Card identity — the bare slug, globally unique across areas (lint-enforced).
     * Area and [kind] stay free to change: moving a concept to another area keeps its
     * FSRS schedule, which is keyed by this id.
     */
    val id: String get() = slug
}

/** One `<area>/<lang>.json` as authored: the area's headings plus its realizations. */
internal data class RawArea(
    val title: String,
    /** The optional flavor clause under [title]; null where this area authors none. */
    val subtitle: String?,
    val words: Map<String, RawRealization>,
)

/** One realization as authored, before profile selection. */
internal data class RawRealization(
    val text: String,
    val teaches: List<String>,
    val accepts: List<String>,
    val forms: List<TaggedForm>,
    /** Alternative valid word orders of the same sentence — scramble-only, never prompted. */
    val orders: List<String>,
    val grammar: Map<String, String>,
    /** Keyed by the language written in: the reader's own, else this file's. */
    val notes: Map<Language, String>,
)

/**
 * A sentence frame as authored in `phrases/frames.json` — language-neutral, exactly like
 * [CatalogConcept]: a slug plus the [slot] kind its single `{slot}` takes. Frames are not
 * scheduled cards, so they carry no area, no kind and no seedIndex.
 */
internal data class CatalogFrame(
    val slug: String,
    val slot: NumbersReading,
)

/**
 * One `phrases/<lang>.json` as authored: what this language does with numbers, and the
 * frames it renders. The notes describe the LANGUAGE, not any one frame, which is why
 * they sit beside [frames] rather than inside one.
 */
internal data class RawDrills(
    /** Keyed by explanation language, like a realization's notes; a few lines each. */
    val numberNotes: Map<Language, List<String>>,
    val frames: Map<String, RawFrame>,
)

/** One frame rendered in one language, as authored in `phrases/<lang>.json`. */
internal data class RawFrame(
    /** Carries exactly one `{slot}`, and `{count}` iff [count] is authored. */
    val text: String,
    /** Accept-only alternate renderings of [text] (the du/Sie register split). */
    val accepts: List<String>,
    /** Counted-noun agreement for the `{count}` marker; `numbers` frames only. */
    val count: PhraseTemplate.CountForms?,
    /** This realization counts a masculine/indeclinable noun: одна/дві are wrong. */
    val masculineNumeral: Boolean,
    /** The counted noun's Bantu class, so the numeral agrees with it; Swahili only. */
    val swahiliNounClass: SwahiliConcord.NounClass?,
    /** Keyed by explanation language; the source at join time, else this file's own. */
    val notes: Map<Language, String>,
)

/**
 * One concept as the alphabet's example resolver sees it — the two halves of example
 * resolution kept apart: [realizations] answers "does THIS
 * language have a word for it" per language, so the target-side example and the
 * reader-side meaning never depend on each other.
 */
internal class CatalogSlug(
    val emoji: String?,
    val realizations: Map<Language, RawRealization>,
)

internal class CatalogArea(
    val name: String,
    val concepts: List<CatalogConcept>,
    val titles: Map<Language, String>,
    /** Optional flavor clauses, keyed like [titles] — absent for an area authoring none. */
    val subtitles: Map<Language, String>,
    /** lang → slug → realization; only languages whose file exists. */
    val realizations: Map<Language, Map<String, RawRealization>>,
)

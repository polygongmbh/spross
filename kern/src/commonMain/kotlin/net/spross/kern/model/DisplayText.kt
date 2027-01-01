package net.spross.kern.model

/**
 * How a realization's authored plural reads.
 *
 * The sentinels are the catalog's ("=" / "only"); the words a surface prints for each
 * ("= Pl.", "nur Pl.") are chrome and stay with the surface.
 */
sealed class PluralForm {
    /** Authored "=": the plural is the singular. */
    data object SameAsSingular : PluralForm()

    /** Authored "only": the word has no singular to teach. */
    data object PluralOnly : PluralForm()

    /** The word's `pl` form. */
    data class Form(val text: String) : PluralForm()
}

/**
 * The plural [realization] carries, or null where it carries none:
 * its `pl` form, else the catalog's sentinels in `grammar.plural`.
 *
 * Grammar is target-side only (contract §2) — the caller passes the realization it renders.
 */
fun pluralForm(realization: Realization): PluralForm? {
    realization.forms.firstOrNull { it.tag == FormTag.PLURAL }?.let { return PluralForm.Form(it.written) }
    return when (realization.grammar["plural"]) {
        "=" -> PluralForm.SameAsSingular
        "only" -> PluralForm.PluralOnly
        else -> null
    }
}

/**
 * The word's remaining family — its canonical text, its `teaches` and [forms], each form marked with its tag —
 * minus every form in [shown].
 *
 * The exclusion is the whole point of the line: a recognition prompt rotates a synonym in,
 * so without it the reveal offers the learner the very word they are looking at as though
 * it were another one, while dropping the citation form they have not seen.
 * Empty where nothing is left to offer, which is a line the surface does not draw.
 * `accepts` never appears — it grades an answer, it does not teach a form.
 */
fun alternates(realization: Realization, shown: List<String>, forms: List<TaggedForm>): List<Alternate> =
    (listOf(realization.text) + realization.teaches).filterNot { it in shown }.map { Alternate(it, null) } +
        forms.filterNot {
            it.text in shown || FormDimension.NounClass in it.tag.dimensions || it.tag == FormTag.PLURAL
        }.map { Alternate(it.written, it.tag) }

/**
 * What a card's citation form carries beyond the headword itself:
 * its plural and Swahili noun class (the grammar line), its remaining non-plural family
 * (the "also" line — never plural forms, which belong to the grammar line), its note,
 * and any additional meanings the known side teaches (excluding bound stems).
 *
 * Read by both platforms' box-row long-press previews so they stay in step with the session reveal.
 */
data class WordDetails(
    val plural: PluralForm? = null,
    val nounClass: NounClass? = null,
    val alternates: List<Alternate> = emptyList(),
    val note: String? = null,
    val sourceTeaches: List<String> = emptyList(),
)

/**
 * The known side's taught meanings in display order — headword first, then `teaches`
 * (omitted for bound stems, whose `teaches` are inflected agreements rather than meanings).
 */
fun sourceMeanings(source: Realization): List<String> =
    if (source.text.startsWith("-")) listOf(source.text) else listOf(source.text) + source.teaches

fun wordDetails(card: Card, settled: Boolean = false): WordDetails = WordDetails(
    plural = pluralForm(card.target),
    nounClass = shownNounClass(card),
    alternates = alternates(
        realization = card.target,
        shown = listOf(card.target.text),
        forms = card.target.forms.filterNot { FormDimension.Number in it.tag.dimensions },
    ),
    note = card.target.noteFor(settled),
    sourceTeaches = sourceMeanings(card.source).drop(1),
)

/** What stands between two halves of one word on a single line, the learning side first. */
internal const val PAIR_JOINER = " → "

/**
 * The card as one line — target side first, as every exposure surface reads it:
 * a reported card's row, a catalog match's word.
 */
val Card.pairLine: String get() = target.text + PAIR_JOINER + source.text

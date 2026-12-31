package net.spross.app

import net.spross.kern.model.Alternate
import net.spross.kern.model.FormTag
import net.spross.kern.model.NounClass
import net.spross.kern.model.PluralForm
import net.spross.kern.model.formGlyph

/**
 * The WORDS this platform wraps around kern's reveal rules.
 *
 * Which forms are left to offer once the ones on screen are taken out is
 * `model/DisplayText.kt`'s — one definition for both apps.
 * The "auch:" label and the " / " between forms are chrome and stay here;
 * a question card words its own lines (`QuestionCardWords.kt`).
 */
object CardDisplay {

    /** "Pl. viti · Klasse KI-/VI-" — whichever of the two the word has; null where it has neither. */
    fun grammarLine(plural: PluralForm?, nounClass: NounClass?, chrome: Chrome): String? = listOfNotNull(
        plural?.let { pluralText(it, chrome) },
        nounClass?.let { chrome.sessionGrammarClass.format(it.label) },
    ).takeIf { it.isNotEmpty() }?.joinToString(" · ")

    /** Which plural is a sentinel is kern's ([PluralForm]); the labels each one wears are chrome. */
    private fun pluralText(plural: PluralForm, chrome: Chrome): String = when (plural) {
        PluralForm.SameAsSingular -> chrome.sessionGrammarPluralEquals
        PluralForm.PluralOnly -> chrome.sessionGrammarPluralOnly
        is PluralForm.Form -> chrome.sessionGrammarPlural.format(plural.text)
    }

    /** "auch: die Lehrerin ♀ / …" — each form with the marker that says which one it is. */
    fun alsoLine(family: List<Alternate>, chrome: Chrome): String? =
        family.takeIf { it.isNotEmpty() }
            ?.joinToString(" / ") { alternate -> alternate.marker?.let { "${alternate.text} ${marker(it, chrome)}" } ?: alternate.text }
            ?.let { chrome.sessionGrammarAlso.format(it) }

    /** A form tag as the badge reads it: gender as its glyph, the rest as the grammar's abbreviation. */
    fun marker(tag: FormTag, chrome: Chrome): String =
        tag.parts.joinToString(" ") { part -> formGlyph(part) ?: abbreviation(part, chrome) }

    /** [marker] as a screen reader says it: the gender glyphs by name. */
    fun markerSpoken(tag: FormTag, chrome: Chrome): String = tag.parts.joinToString(" ") { part ->
        when (part) {
            "f" -> chrome.a11yGlyphFeminineForm
            "m" -> chrome.a11yGlyphMasculineForm
            "n" -> chrome.a11yGlyphNeuterForm
            else -> abbreviation(part, chrome)
        }
    }

    private fun abbreviation(part: String, chrome: Chrome): String =
        when (part) {
            "pl" -> chrome.formMarkerPl
            "nom" -> chrome.formMarkerNom
            "gen" -> chrome.formMarkerGen
            "dat" -> chrome.formMarkerDat
            "acc" -> chrome.formMarkerAcc
            "ins" -> chrome.formMarkerIns
            "loc" -> chrome.formMarkerLoc
            "voc" -> chrome.formMarkerVoc
            else -> chrome.formMarkerClass.format(part)
        }
}

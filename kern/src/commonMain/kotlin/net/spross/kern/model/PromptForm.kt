package net.spross.kern.model

/** What a prompt stands on: the form on screen or playing, and its tag — null for the citation form or a synonym. */
data class PromptForm(val text: String, val tag: FormTag?)

/**
 * The form a turn asks with, by its [shape]:
 * a prompt in the target rotates the target's citation, its `teaches` and every tagged form;
 * a prompt in the source rotates the source's citation, its `teaches` and those of its tagged forms whose tag the target has too,
 * so a prompt only ever asks for a form the answer side can give;
 * a prompt by ear plays the target citation.
 * Until the word has [arrived] every prompt keeps to the citation, so one form lands before the others join.
 */
fun turnPrompt(card: Card, role: PresentationRole, reviewCount: Int, arrived: Boolean): PromptForm {
    val shape = role.shape
    val forms = if (shape.asks == PromptSide.Source) produceForms(card) else recognitionForms(card.target)
    return if (shape.byEar || !arrived) forms.first() else rotated(card.id, forms, reviewCount, arrived)
}

private fun recognitionForms(target: Realization): List<PromptForm> =
    (listOf(target.text) + target.teaches).map { PromptForm(it, null) } + target.forms.map { PromptForm(it.text, it.tag) }

private fun produceForms(card: Card): List<PromptForm> {
    val answerable = card.target.forms.mapTo(mutableSetOf()) { it.tag }
    return (listOf(card.source.text) + card.source.teaches).map { PromptForm(it, null) } +
        card.source.forms.filter { it.tag in answerable }.map { PromptForm(it.text, it.tag) }
}

/** How a side says a form tagged elsewhere: its own form for it, and the [marker] for what that form cannot show. */
data class Counterpart(val text: String, val marker: FormTag?)

/**
 * [side]'s form for a prompt in [tag] (null = citation): the one agreeing on every dimension [side] inflects along,
 * marked with the rest of [tag] — `Lehrerin` is `teacher` ♀ in English, `profesora` in Spanish.
 * A side that lacks the agreeing form says its citation and marks the whole tag.
 */
fun counterpart(side: Realization, tag: FormTag?): Counterpart {
    if (tag == null) return Counterpart(side.text, null)
    val inflected = side.inflectedDimensions
    val own = tag.values.filterKeys { it in inflected }
    val form = if (own.isEmpty()) side.text else side.forms.firstOrNull { it.tag.values == own }?.text
    val unshown = (if (form == null) tag.values else tag.values - own.keys) - FormDimension.NounClass
    return Counterpart(form ?: side.text, FormTag(unshown).takeIf { unshown.isNotEmpty() })
}

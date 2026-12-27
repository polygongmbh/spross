package net.spross.kern.session

import net.spross.kern.model.Card
import net.spross.kern.model.FormTag
import net.spross.kern.model.CardKind
import net.spross.kern.model.LanguageInfo

/**
 * Produce grading with the whole join in view.
 *
 * [AnswerNormalizer] sees one card, so a word that is really ANOTHER concept's
 * answer can land inside this card's typo budget — sw `kufunga` (schließen) is
 * one edit from `kufungua` (öffnen) and graded as a forgiven slip. A form the
 * catalog already accepts elsewhere is that word, never a slip of this one:
 * it grades [Match.OtherWord], which names what the learner actually wrote.
 *
 * Exactness is the whole test: only forms the owning concept would itself accept
 * exactly count, so the check never widens what counts as wrong — it re-labels a
 * miss, and withdraws typo credit where the catalog can prove the word is taken.
 *
 * What the learner WROTE is not always the whole string: where the normalizer reached
 * its verdict by peeling a mistyped article, the remainder is the form that matched,
 * so it is probed too ([AnswerNormalizer.articlePeeledRemainder]) — otherwise a slip
 * behind a fumbled article bridges one concept's word to another unchallenged.
 *
 * The join answers a second question from each side — which concepts show a word alike:
 * a target form, for a card asked what it means ([conceptsSharing]), and the source prompt
 * of a produce card ([promptSharers]). Both are [SharedForms], keyed on the word as the
 * learner sees and hears it, article included, so they are built apart from [owners],
 * which forgives the article this one keeps.
 */
class CatalogAnswerGrader(
    private val normalizer: AnswerNormalizer,
    cards: List<Card>,
) {

    /** Comparison form → the concepts that accept it exactly, seed order. */
    private val owners: Map<String, List<Card>> = buildOwners(cards)

    private val cards: List<Card> = cards

    /** Which concepts print a target form, article and all ([SharedForms.printed]). */
    private val sharedForms = SharedForms.printed(normalizer.answerLanguage, cards)

    /**
     * The source side's index, in the source language's shape — which only a turn knows, so it is
     * built on the first ask and kept with this grader, which outlives the turns it serves.
     */
    private var prompts: SharedForms? = null
    private var promptLanguage: LanguageInfo? = null

    /**
     * [Match.Exact] whenever this card accepts the input — a form two concepts
     * share belongs to the prompted one first. Otherwise the other concept's
     * word if the catalog owns the input, else the plain one-card verdict.
     */
    fun grade(input: String, card: Card, promptTag: FormTag? = null): Match {
        val direct = normalizer.evaluate(input, card, promptTag)
        if (direct == Match.Exact) return direct
        return otherWord(input, card) ?: direct
    }

    /**
     * Every OTHER concept that LISTS [form] on its target side — what a target-language
     * merge means besides what [card] teaches. The rule and its reasons are
     * [SharedForms]; this is the same join, already built.
     */
    fun conceptsSharing(form: String, card: Card): List<Card> = sharedForms.concepts(form, card)

    /**
     * Every OTHER concept whose source shows [form] as [card]'s does, in [source]'s shape
     * ([SharedForms.prompts]) — a source-language merge (de `gehen` is to go AND to walk), so a
     * typed answer to the prompt may be any of their words. The article and citation prefix the
     * word is shown with (de `der Husten`, en "to ") keep noun/verb homographs apart.
     * A tagged form is no key here, so it shares as its citation does.
     */
    internal fun promptSharers(card: Card, source: LanguageInfo, form: String = card.source.text): List<Card> {
        val index = prompts?.takeIf { promptLanguage == source }
            ?: SharedForms.prompts(source, cards).also { prompts = it; promptLanguage = source }
        return index.concepts(form.takeIf { it in card.source.teaches } ?: card.source.text, card)
    }

    private fun otherWord(input: String, card: Card): Match.OtherWord? {
        val hits = otherOwners(input, card)
        if (hits.isEmpty()) return null
        return Match.OtherWord(
            word = hits.first().target.text,
            meanings = hits.map { it.source.text }.distinct(),
        )
    }

    /** The OTHER concepts whose word [input] is, the one it names first — what [Match.OtherWord] is made of. */
    internal fun otherOwners(input: String, card: Card): List<Card> {
        // why: a form the prompted card accepts belongs to it first (see [grade]), and a
        // fumbled article in front of it changes nothing about that — otherwise a word
        // two concepts share would be withdrawn from the one that was asked for.
        val peeled = normalizer.articlePeeledRemainder(input)
            ?.takeIf { normalizer.evaluate(it, card) != Match.Exact }
        // The whole string first, so a form owned outright names itself before the
        // remainder a mistyped article leaves behind does.
        return (ownersOf(input) + ownersOf(peeled))
            .filter { it.id != card.id }
            .distinctBy { it.id }
    }

    /**
     * Every concept that accepts [text] exactly. Null (nothing was peeled) owns nothing.
     *
     * why: dropping a citation prefix off the INPUT is the verb rule, so it may only
     * reach verb owners — a noun that happens to start like a stem does not own "kupika".
     */
    private fun ownersOf(text: String?): List<Card> {
        if (text == null) return emptyList()
        val typed = normalizer.comparisonForms(text, verbLeniency = false)
        val stemmed = normalizer.comparisonForms(text, verbLeniency = true).drop(1)
        return typed.flatMap { owners[it].orEmpty() } +
            stemmed.flatMap { owners[it].orEmpty() }.filter { it.kind == CardKind.Verb }
    }

    private fun buildOwners(cards: List<Card>): Map<String, List<Card>> {
        val index = mutableMapOf<String, MutableList<Card>>()
        for (card in cards.sortedBy { it.seedIndex }) {
            val verb = card.kind == CardKind.Verb
            val accepted = listOf(card.target.text) + card.target.teaches + card.target.accepts + card.target.forms.map { it.written }
            for (form in accepted) {
                for (shape in normalizer.comparisonForms(form, verbLeniency = verb)) {
                    val holders = index.getOrPut(shape) { mutableListOf() }
                    if (holders.none { it.id == card.id }) holders += card
                }
            }
        }
        return index
    }
}

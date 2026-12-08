package net.spross.kern.session

import net.spross.kern.model.FormTag
import net.spross.kern.model.PresentationRole
import net.spross.kern.model.alternates
import net.spross.kern.model.answerForms
import net.spross.kern.model.article
import net.spross.kern.model.counterpart
import net.spross.kern.model.emojiFor
import net.spross.kern.model.closingNote
import net.spross.kern.model.emojiCue
import net.spross.kern.model.pluralForm
import net.spross.kern.model.shownArticle
import net.spross.kern.model.shownGender

/** Between the forms of one side said in the same breath — a meaning and what it also teaches. */
internal const val FORM_JOIN = " / "

/**
 * The review card as it stands: grammar on the target side only, and only on the form the
 * catalog cites — a rotated synonym is a different word and may carry another gender or plural.
 * The plural belongs to the reveal whatever the role, so every prompt asks as bare as every other.
 *
 * Its prompt and answer by role:
 * - recognize asks with the rotated target form and opens onto the meaning, with no context cue,
 *   since any cue precise enough to disambiguate would hand over the answer;
 * - produce asks with the source word and opens onto the target;
 * - hear asks with a sound and opens onto the meaning; the word takes the sound's
 *   place once nothing is left to withhold — the learner cannot listen, or the card has opened.
 */
val TurnState.question: Question
    get() = Question(
        key = card.id,
        ask = null,
        prompt = promptSide,
        answer = answerSide,
        emoji = card.emojiFor(promptTag),
        emojiCue = emojiCue(role, arrived),
        opens = answerRevealed,
        closing = Question.Closing(
            plural = pluralForm(card.target).takeIf { shownTarget == card.target.text },
            // The prompt still stands above the reveal, so whatever form it put on screen is no alternative;
            // nor is a citation the prompt's form disagrees with (sw `lengo` under `Ziele`).
            alternates = answerForms(card, promptTag).let { forms ->
                alternates(
                    card.target,
                    shown = listOf(shownTarget) +
                        if (card.target.text in forms.right) emptyList() else listOf(card.target.text) + card.target.teaches,
                    forms = forms.rightForms,
                )
            },
            note = closingNote(card.target, alsoMeans),
        ),
        otherWord = otherWord,
    )

private val TurnState.askedByEar: Boolean get() = role == PresentationRole.Hear

/** The target form the open card shows, on whichever side. */
private val TurnState.shownTarget: String
    get() = when {
        role == PresentationRole.Recognize -> promptForm
        askedByEar -> card.target.text
        else -> answerText
    }

private val TurnState.promptSide: Question.Side
    get() = when {
        role == PresentationRole.Recognize -> targetSide(promptForm)
        askedByEar && (promptInText || answerRevealed) -> targetSide(card.target.text)
        // The meaning is withheld on purpose, so no cue rides along with the sound either.
        askedByEar -> Question.Side(
            text = null, lang = card.target.lang, form = Question.Form.Sound,
            saying = targetSide(card.target.text).saying,
        )
        else -> Question.Side(text = promptForm, lang = card.source.lang, form = Question.Form.Word)
    }

private val TurnState.answerSide: Question.Side
    get() = if (role == PresentationRole.Produce) {
        targetSide(answerText)
    } else {
        // The meaning in the prompt's form: its own where the source has one, else its citation marked.
        val meaning = counterpart(card.source, promptTag)
        val synonyms = card.source.teaches.takeIf { meaning.text == card.source.text }.orEmpty()
        Question.Side(
            text = (listOf(meaning.text) + synonyms).joinToString(FORM_JOIN),
            lang = card.source.lang, form = Question.Form.Word,
            marker = meaning.marker,
        )
    }

/** [form] on the target side: its article only where it is the cited form, and the speaker that says it. */
private fun TurnState.targetSide(form: String): Question.Side {
    val article = formArticle(form)
    return Question.Side(
        text = form, lang = card.target.lang, form = Question.Form.Word,
        article = article,
        gender = card.target.shownGender(article),
        saying = Saying(form, card.target.lang, article),
    )
}

/** The article [form] is shown with: the card's own on its citation, a tagged form's own, none on a synonym. */
internal fun TurnState.formArticle(form: String): String? =
    shownArticle(card.target.article, form, card.target.text)
        ?: card.target.forms.firstOrNull { it.text == form }?.article

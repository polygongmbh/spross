package net.spross.kern.session

import net.spross.kern.model.FormTag
import net.spross.kern.model.PromptSide
import net.spross.kern.model.alternates
import net.spross.kern.model.answerForms
import net.spross.kern.model.article
import net.spross.kern.model.counterpart
import net.spross.kern.model.emojiFor
import net.spross.kern.model.emojiCue
import net.spross.kern.model.nounClass
import net.spross.kern.model.pluralForm
import net.spross.kern.model.shownArticle
import net.spross.kern.model.shownGender

/** Between the meanings on one side of the card: its own, what it also teaches, and what the prompted form means besides. */
internal const val FORM_JOIN = " / "

/**
 * The review card as it stands: grammar on the target side only, and only on the form the
 * catalog cites — a rotated synonym is a different word and may carry another gender or plural.
 *
 * Each side is built once ([targetSide], [meaningSide]);
 * the turn's [TurnState.shape] decides which of them asks, always with one form, and which the card opens onto.
 * The plural closes the card, so no prompt carries more than another.
 * A prompt in the target carries no context cue, since any cue precise enough to disambiguate
 * would hand over the answer. A prompt by ear is a sound, and the word takes its place
 * once nothing is left to withhold — the learner cannot listen, or the card has opened.
 */
val TurnState.question: Question
    get() = Question(
        key = card.id,
        ask = null,
        prompt = if (shape.asks == PromptSide.Target) heardOrTargetSide else meaningSide,
        answer = if (shape.asks == PromptSide.Target) meaningSide else targetSide,
        emoji = card.emojiFor(promptTag),
        emojiCue = emojiCue(role, arrived),
        opens = answerRevealed,
        closing = Question.Closing(
            plural = pluralForm(card.target).takeIf { targetForm == card.target.text },
            nounClass = nounClass(card).takeIf { targetForm == card.target.text },
            // The prompt still stands above the reveal, so whatever form it put on screen is no alternative;
            // nor is a citation the prompt's form disagrees with (sw `lengo` under `Ziele`).
            alternates = answerForms(card, promptTag).let { forms ->
                alternates(
                    card.target,
                    shown = listOf(targetForm) +
                        if (card.target.text in forms.right) emptyList() else listOf(card.target.text) + card.target.teaches,
                    forms = forms.rightForms,
                )
            },
            note = card.target.note,
        ),
        otherWord = otherWord,
    )

/** The target side, or the sound standing in for it while a prompt by ear still withholds the word. */
private val TurnState.heardOrTargetSide: Question.Side
    get() = if (shape.byEar && !promptInText && !answerRevealed) {
        // The meaning is withheld on purpose, so no cue rides along with the sound either.
        Question.Side(text = null, lang = card.target.lang, form = Question.Form.Sound, saying = targetSide.saying)
    } else {
        targetSide
    }

/** The target word: its article only where it is the cited form, and the speaker that says it. */
private val TurnState.targetSide: Question.Side
    get() {
        val form = targetForm
        val article = formArticle(form)
        return Question.Side(
            text = form, lang = card.target.lang, form = Question.Form.Word,
            article = article,
            gender = card.target.shownGender(article),
            saying = Saying(form, card.target.lang, article),
        )
    }

/**
 * The meaning: the one form asked with where it is the prompt.
 * As the answer it is the whole family: the citation with what it also teaches,
 * then what the prompted form means besides this card ([TurnState.alsoMeans]).
 * A bound stem (sw `-ake`) stands alone, since what it teaches is itself with a prefix, no further meaning.
 */
private val TurnState.meaningSide: Question.Side
    get() {
        val meaning = sourceForm
        val listsFamily = shape.asks == PromptSide.Target && meaning.text == card.source.text &&
            !meaning.text.startsWith(MultipleChoice.BOUND_STEM)
        val synonyms = if (listsFamily) card.source.teaches else emptyList()
        return Question.Side(
            text = (listOf(meaning.text) + synonyms + alsoMeans).distinct().joinToString(FORM_JOIN),
            lang = card.source.lang, form = Question.Form.Word,
            marker = meaning.marker,
        )
    }

/** The article [form] is shown with: the card's own on its citation, a tagged form's own, none on a synonym. */
internal fun TurnState.formArticle(form: String): String? =
    shownArticle(card.target.article, form, card.target.text)
        ?: card.target.forms.firstOrNull { it.text == form }?.article

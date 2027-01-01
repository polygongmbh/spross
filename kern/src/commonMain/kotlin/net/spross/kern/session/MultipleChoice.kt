package net.spross.kern.session

import kotlin.math.abs
import net.spross.kern.model.CardKind
import net.spross.kern.model.caseFolded

/**
 * Distractor selection for multiple-choice presentation — OS-independent, so
 * the watch, the phone and Android all offer the same tiles.
 *
 * Callers pass the option-side form of the answer and of every candidate: a
 * question asks for ONE side (recognition asks for the source meaning,
 * production for the target word), and reading a candidate on its own side
 * instead of the prompt's would mix the two languages on screen.
 *
 * Nothing but MEANING may separate the answer from the options standing next to
 * it. Four things otherwise do: a word class the other options don't share —
 * every Swahili verb wears `ku`, every German noun a capital — the sentence a
 * text closes itself as, a fresh answer among words the learner has long known
 * (the one tile not yet recognized is the right one), and the shape of the
 * string. [Option] carries what the first and third need; [optionForm] takes the
 * marker off the writing where the class can't be matched, [sentenceShape] keeps
 * a question among questions, and [shapeDistance] settles the rest.
 */
object MultipleChoice {

    /**
     * Ranked distractors kept per question, so the tiles vary between rounds:
     * the caller picks three of these, and a snapshot that ships the shortlist
     * offers the same handful until the next push.
     *
     * Sized for variety, not for the wire — trim it first if the watch snapshot
     * ever crowds its size cap (`docs/snapshots.md`).
     */
    const val SHORTLIST: Int = 10

    /** Distractors one question shows — four tiles, one of them the answer. */
    const val PER_QUESTION: Int = 3

    /** How much a differing part count outweighs a differing length. */
    private const val PART_PENALTY: Int = 6

    /** A catalog text that is a bound stem — Swahili `-zuri` takes a class prefix. */
    internal const val BOUND_STEM: String = "-"

    /**
     * One word as it can be offered: the [text] a learner reads on the asked
     * side, plus the facts that decide whether it can stand beside the answer
     * without being told apart from it by anything but meaning.
     *
     * [fresh] is whether the word is still new to the learner — not yet
     * growing, in the box's own sense — and null where nobody knows.
     * [formMatched] is whether this tile inflects for the asked form rather than
     * falling back to its citation, so a plural answer sits beside plurals.
     */
    data class Option(
        val text: String,
        val kind: CardKind,
        val area: String,
        val fresh: Boolean? = null,
        val formMatched: Boolean = true,
    )

    /**
     * How a text closes itself — the one thing besides word class that a tile
     * wears in its WRITING rather than in its meaning. A lone question mark
     * among full stops answers the question before anyone has read it.
     */
    enum class SentenceShape { Question, Exclamation, Statement, Bare }

    /**
     * [text]'s shape, read off its last non-blank character.
     *
     * The closing mark is enough in every catalog language: Spanish writes an
     * opening `¿`/`¡` too, but never without the closing one, so a tile that
     * ends like the answer also begins like it. Every single word is [Bare],
     * which is why this rule reaches phrases only.
     */
    fun sentenceShape(text: String): SentenceShape =
        when (text.trimEnd().lastOrNull()) {
            '?' -> SentenceShape.Question
            '!' -> SentenceShape.Exclamation
            '.', '…' -> SentenceShape.Statement
            else -> SentenceShape.Bare
        }

    /**
     * The forms a word may stand on a tile in: [text] and every one of its [teaches] —
     * but never a bound stem while a real form can stand for it:
     * Swahili `-ako` stands as `yako` or `lako`, not as a stem nobody writes.
     */
    fun offeredForms(text: String, teaches: List<String>): List<String> {
        val forms = listOf(text) + teaches
        return forms.filterNot { it.startsWith(BOUND_STEM) }.ifEmpty { forms }
    }

    /**
     * The form [text] is OFFERED in, which is not always the form it is taught
     * in: a bound stem loses its dash, and a verb its citation prefix (sw `ku`,
     * en `to `). Both mark a word class in the writing itself, so a lone `-zuri`
     * among plain words — or a lone `kupika` among nouns — is pickable by anyone,
     * in any language. Applied to every option in a question, so it can never
     * single one out; the taught form is what the reveal shows.
     *
     * [citationPrefixes] are the option-side language's `optionalVerbPrefixes`
     * and reach verbs only, exactly as grading leniency does: a noun that merely
     * starts like a stem keeps its first syllable.
     */
    fun optionForm(text: String, kind: CardKind, citationPrefixes: List<String>): String {
        val free = text.removePrefix(BOUND_STEM)
        if (kind != CardKind.Verb) return free
        val prefix = citationPrefixes.firstOrNull { free.length > it.length && free.startsWith(it) }
        return prefix?.let { free.substring(it.length) } ?: free
    }

    /**
     * Up to [limit] distractors for [answer], best company first: unique
     * up to case and stress marks ([caseFolded]), distinct from the answer, and ranked by word class,
     * then [sentenceShape], then freshness, then area, then [shapeDistance]. Same
     * class first is what keeps the question about meaning; closing the same way
     * keeps a statement from being ruled out beside a question without being read;
     * same area makes it a question worth asking, since telling four kitchen words
     * apart tests the kitchen. Empty when every candidate repeats the answer.
     *
     * A [Option.fresh] answer puts fresh company first, and whenever any exists
     * the list is cut to it plus [PER_QUESTION] − 1 others: whichever
     * [PER_QUESTION] tiles a caller draws, one of them is as new as the answer,
     * so elimination by familiarity leaves two candidates, not one. A settled
     * answer, or one without recency data, ranks as if freshness did not exist.
     *
     * Every key RANKS, none filters — a box with nothing well-matched left still
     * fills four tiles rather than offering three.
     */
    fun distractors(answer: Option, candidates: List<Option>, limit: Int = SHORTLIST): List<String> {
        val seen = mutableSetOf(caseFolded(answer.text))
        val shape = sentenceShape(answer.text)
        // Every key is decided once per candidate rather than inside the comparator,
        // which asks for each of them O(log n) times over: `offer` ranks the whole
        // scheduled pool once per entry, and a snapshot holds sixty entries.
        val ranked = candidates
            .filter { seen.add(caseFolded(it.text)) }
            .map {
                Ranked(
                    text = it.text,
                    otherKind = it.kind != answer.kind,
                    otherShape = sentenceShape(it.text) != shape,
                    otherForm = it.formMatched != answer.formMatched,
                    staler = answer.fresh == true && it.fresh != true,
                    otherArea = it.area != answer.area,
                    distance = shapeDistance(it.text, answer.text),
                )
            }
            .sortedWith(
                compareBy({ it.otherKind }, { it.otherShape }, { it.otherForm }, { it.staler }, { it.otherArea }, { it.distance }),
            )
            .take(limit)
        if (answer.fresh != true) return ranked.map { it.text }
        // Only fresh company of the same class, shape and form counts:
        // a fresh verb beside a fresh noun is ruled out by its class first.
        val peers = ranked.count { !it.otherKind && !it.otherShape && !it.otherForm && !it.staler }
        val kept = if (peers == 0) ranked else ranked.take(peers + PER_QUESTION - 1)
        return kept.map { it.text }
    }

    /** One candidate with its ranking keys already settled. */
    private data class Ranked(
        val text: String,
        val otherKind: Boolean,
        val otherShape: Boolean,
        val otherForm: Boolean,
        val staler: Boolean,
        val otherArea: Boolean,
        val distance: Int,
    )

    /**
     * Character-length gap plus a heavy penalty when the number of
     * space/hyphen-separated parts differs, keeping compounds and phrases
     * together rather than standing out among single words.
     */
    fun shapeDistance(a: String, b: String): Int =
        abs(a.length - b.length) + abs(partCount(a) - partCount(b)) * PART_PENALTY

    private fun partCount(s: String): Int =
        s.split(' ', '-').count { it.isNotEmpty() }
}

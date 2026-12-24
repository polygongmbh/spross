package net.spross.kern.session

import net.spross.kern.model.PresentationRole
import net.spross.kern.model.PromptSide
import net.spross.kern.model.shape

/**
 * The lines the FIRST round teaches itself with, one per moment the learner meets:
 * give the word a moment, write the one you missed —
 * and, as an aside, that a plural or a noun class opens the rules behind it.
 *
 * The first two are what the onboarding page said in advance — said again where each applies,
 * because a page read once before any card is not where a rule lands. They are copy and
 * nothing else: no step is added, no button waits on them, and a learner who ignores them
 * gets exactly the round everyone else does. The words are each app's string table's.
 */
enum class CoachLine {
    /** Give the word a moment — over a recognition prompt. */
    Recognize,

    /** Type the word, or tap "I don't know" — over a typed produce prompt. */
    Produce,

    /** Write the one you missed — under the write-out field. */
    Write,

    /** The plural or noun class opens the rules behind it — over the first revealed card whose plural line links the rules sheet. */
    Rules,
}

/** Which [CoachLine] stands where, while the round still owes its coaching ([coaching]). */
object Coaching {

    /**
     * The line the prompt owes — over a word written in the target, the recognition it asks for;
     * over a prompt in the source, that the answer is typed or skipped with "I don't know",
     * both only while the answer is still hidden.
     * Once revealed, the slot points at the rules sheet where the card's plural line [linksRules]
     * and the round still owes that aside ([rulesOwed]) —
     * once, so a learner meets the sheet without anything asking them to read it.
     * A platform holds [rulesOwed] true from the moment coaching arms until a card has carried the line,
     * and keeps it true for that card while it stays on screen.
     */
    fun promptLine(coaching: Boolean, role: PresentationRole?, revealed: Boolean, linksRules: Boolean, rulesOwed: Boolean): CoachLine? {
        val shape = role?.shape ?: return null
        return when {
            !coaching -> null
            revealed -> CoachLine.Rules.takeIf { linksRules && rulesOwed }
            shape.asks == PromptSide.Target && !shape.byEar -> CoachLine.Recognize
            shape.asks == PromptSide.Source && !shape.byEar -> CoachLine.Produce
            else -> null
        }
    }

    /** The line under the answer controls: the write-out's while one stands, else none. */
    fun controlsLine(coaching: Boolean, writing: Boolean): CoachLine? = CoachLine.Write.takeIf { coaching && writing }
}

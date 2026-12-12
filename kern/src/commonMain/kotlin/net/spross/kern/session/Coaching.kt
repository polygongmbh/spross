package net.spross.kern.session

import net.spross.kern.model.PresentationRole
import net.spross.kern.model.PromptSide
import net.spross.kern.model.shape

/**
 * The lines the FIRST round teaches itself with, one per moment the learner meets:
 * give the word a moment, answer honestly, write the one you missed —
 * and, as an aside, that a plural opens the rules behind it.
 *
 * The first three are what the onboarding page said in advance — said again where each applies,
 * because a page read once before any card is not where a rule lands. They are copy and
 * nothing else: no step is added, no button waits on them, and a learner who ignores them
 * gets exactly the round everyone else does. The words are each app's string table's.
 */
enum class CoachLine {
    /** Give the word a moment — over a recognition prompt. */
    Recognize,

    /** Answer honestly — under the self-grade row, in place of its standing question. */
    Grade,

    /** Write the one you missed — under the write-out field. */
    Write,

    /** The plural opens the rules behind it — over the first revealed card whose plural line links the rules sheet. */
    Rules,
}

/** Which [CoachLine] stands where, while the round still owes its coaching ([coaching]). */
object Coaching {

    /**
     * The line the prompt owes — over a word written in the target, the recognition it asks for,
     * and only while the answer is still hidden: a prompt in the source says what it
     * wants with a field and a keyboard, and a revealed card is past the moment this describes.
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
            else -> null
        }
    }

    /**
     * The line under the answer controls: the write-out's while one stands, else the grade's,
     * which REPLACES the self-grade row's standing question rather than joining it —
     * two quiet lines in one slot is one more than anybody reads.
     * Null where the controls keep their own caption.
     */
    fun controlsLine(coaching: Boolean, writing: Boolean): CoachLine? = when {
        !coaching -> null
        writing -> CoachLine.Write
        else -> CoachLine.Grade
    }
}

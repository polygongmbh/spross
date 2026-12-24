package net.spross.kern.design

/**
 * One tile of a multiple-choice grid (the letters ladder, the calendar's warm-up), drawn by its [look].
 * Every tile but an [Open] one is dead: one pick per question.
 */
enum class ChoiceTile {
    /** The question is still owed: the tile takes a pick. */
    Open,
    /** The right option, once a pick has landed — whoever picked it. */
    Answer,
    /** The learner's pick, and it was not the answer. */
    WrongPick,
    /** Neither picked nor right, on an answered question. */
    Dead;

    /** How the tile is drawn and what it says. */
    val look: TileLook
        get() = when (this) {
            Answer -> TileLook.Right
            WrongPick -> TileLook.Wrong
            Open, Dead -> TileLook.Resting
        }

    /** How the tile moves as the pick lands: the answer springs, a wrong pick shakes. */
    val motion: VerdictMotion
        get() = when (this) {
            Answer -> VerdictMotion.Pop
            WrongPick -> VerdictMotion.Shake
            Open, Dead -> VerdictMotion.None
        }

    companion object {
        fun of(option: String, answer: String, chosen: String?): ChoiceTile = when {
            chosen == null -> Open
            option == answer -> Answer
            option == chosen -> WrongPick
            else -> Dead
        }
    }
}

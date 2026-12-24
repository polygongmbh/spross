package net.spross.kern.design

/**
 * How a tile that answers a question looks, on every surface alike: a choice, a face of a pairs board, a memory card.
 * Each platform draws it in one component (`AnswerTile`): the plain tile fill at rest, an accent outline while [Selected],
 * the success or wrong [Palette.TILE_WASH] closed by a [Palette.EDGE] outline of the same ink, with its [mark], once judged — correctness is never color alone.
 */
enum class TileLook {
    Resting, Selected, Right, Wrong;

    /** What a screen reader hears after the tile's name; null for a tile with nothing to report. */
    val verdict: ChoiceVerdict?
        get() = when (this) {
            Right -> ChoiceVerdict.Correct
            Wrong -> ChoiceVerdict.Wrong
            Resting, Selected -> null
        }

    /** The mark the tile wears in its corner; null for a tile with nothing to report. */
    val mark: Mark?
        get() = when (this) {
            Right -> Mark.Right
            Wrong -> Mark.Wrong
            Resting, Selected -> null
        }
}

/** A tile's spoken verdict; the words are each platform's string table's. */
enum class ChoiceVerdict { Correct, Wrong }

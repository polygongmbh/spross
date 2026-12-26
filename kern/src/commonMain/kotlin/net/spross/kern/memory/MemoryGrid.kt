package net.spross.kern.memory

import kotlin.math.max
import kotlin.math.min
import net.spross.kern.design.TypeScale

/**
 * How a board of [MemoryGame.cards] lies in the space a window gives it:
 * the squarest grid of full rows, standing upright on a tall space and lying wide on a wide one.
 * A wide window shows the upright grid turned a quarter counterclockwise, so turning the device keeps every card among its neighbors
 * and the wide board's top left stands at the upright top right.
 * Cards take the space whole, from upright [CARD_ASPECT] to wide [WIDEST_ASPECT], so a board fills its window either way.
 * Units are the platform's (points, dp); [card] is a card's width.
 */
data class MemoryGrid(
    val columns: Int,
    val card: Double,
    val cardHeight: Double,
    /** The card index in each place of the grid, row by row. */
    val slots: List<Int>,
) {
    /** The row and column of [slot] as a screen reader names a card's place, both counted from 1. */
    fun row(slot: Int): Int = slot / columns + 1
    fun column(slot: Int): Int = slot % columns + 1

    /** The width of the largest upright card inside a card's space: how much a face can show, whichever way the card stretched. */
    val upright: Double get() = min(card, cardHeight * CARD_ASPECT)

    /**
     * How much larger a card's word and picture stand than a phone's: on a [TypeScale.tablet] they grow with the card,
     * so the board reads from across the table.
     */
    fun faceScale(type: TypeScale): Double =
        if (!type.tablet) TypeScale.NORMAL else min(card / FACE_WIDTH, cardHeight / FACE_HEIGHT).coerceIn(TypeScale.NORMAL, MAX_FACE_SCALE)

    companion object {
        /** A card's width over its height at its most upright and at its widest: a written face reads best wide. */
        const val CARD_ASPECT: Double = 0.75
        const val WIDEST_ASPECT: Double = 1.5

        /** The narrowest card a 16-letter face still reads on; a window too small for it scrolls. */
        const val MINIMUM_CARD: Double = 64.0

        /** The [upright] card a [MemorySize.roomy] board needs to be offered: one that reads at a glance. */
        const val ROOMY_CARD: Double = 72.0

        /** The card a face fills at a session's own type: a picture over two lines. */
        private const val FACE_WIDTH: Double = 104.0
        private const val FACE_HEIGHT: Double = 84.0

        private const val MAX_FACE_SCALE: Double = 2.0

        /** The grid for [cards] cards in [width] × [height] with [gap] between cards. */
        fun of(cards: Int, width: Double, height: Double, gap: Double): MemoryGrid {
            val upright = (0 until cards).chunked((1..cards).filter { cards % it == 0 }.last { it * it <= cards })
            val grid = if (width > height) counterclockwise(upright) else upright
            val columns = grid.first().size
            val rows = grid.size
            val column = (width - gap * (columns - 1)) / columns
            val row = (height - gap * (rows - 1)) / rows
            val card = max(min(column, row * WIDEST_ASPECT), MINIMUM_CARD)
            val cardHeight = max(min(row, card / CARD_ASPECT), card / WIDEST_ASPECT)
            return MemoryGrid(columns, card, cardHeight, grid.flatten())
        }

        /** [grid] turned a quarter counterclockwise: its last column, read downward, becomes the first row. */
        private fun counterclockwise(grid: List<List<Int>>): List<List<Int>> =
            grid.first().indices.reversed().map { column -> grid.map { it[column] } }
    }
}

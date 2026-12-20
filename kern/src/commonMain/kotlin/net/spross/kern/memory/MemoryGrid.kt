package net.spross.kern.memory

import kotlin.math.max
import kotlin.math.min

/**
 * How a board of [MemoryGame.cards] lies in the space a window gives it:
 * the squarest grid of full rows, standing upright on a tall space and lying wide on a wide one.
 * A wide window shows the upright grid turned a quarter, so turning the device keeps every card among its neighbors
 * (12 cards: 3 × 4 upright, 4 × 3 turned); which way it turned is left out, as a board read upside down plays the same.
 * Units are the platform's (points, dp); [card] is a card's width.
 */
data class MemoryGrid(
    val columns: Int,
    val card: Double,
    /** The card index in each place of the grid, row by row. */
    val slots: List<Int>,
) {
    /** The row and column of [slot] as a screen reader names a card's place, both counted from 1. */
    fun row(slot: Int): Int = slot / columns + 1
    fun column(slot: Int): Int = slot % columns + 1

    companion object {
        /** A card's width over its height. */
        const val CARD_ASPECT: Double = 0.75

        /** The narrowest card a 16-letter face still reads on; a window too small for it scrolls. */
        const val MINIMUM_CARD: Double = 64.0

        /** The card a [MemorySize.roomy] board needs to be offered: one that reads at a glance. */
        const val ROOMY_CARD: Double = 72.0

        /** The grid for [cards] cards in [width] × [height] with [gap] between cards. */
        fun of(cards: Int, width: Double, height: Double, gap: Double): MemoryGrid {
            val upright = (0 until cards).chunked((1..cards).filter { cards % it == 0 }.last { it * it <= cards })
            val grid = if (width > height) clockwise(upright) else upright
            val columns = grid.first().size
            val rows = grid.size
            val byWidth = (width - gap * (columns - 1)) / columns
            val byHeight = (height - gap * (rows - 1)) / rows * CARD_ASPECT
            return MemoryGrid(columns, max(min(byWidth, byHeight), MINIMUM_CARD), grid.flatten())
        }

        /** [grid] turned a quarter clockwise: its first column, read upward, becomes the first row. */
        private fun clockwise(grid: List<List<Int>>): List<List<Int>> =
            grid.first().indices.map { column -> grid.reversed().map { it[column] } }
    }
}

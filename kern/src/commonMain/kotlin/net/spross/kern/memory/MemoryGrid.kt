package net.spross.kern.memory

import kotlin.math.max
import kotlin.math.min

/**
 * How a board of [MemoryGame.cards] lies in the space a window gives it:
 * the column count of full rows that makes the biggest card, so a board stands upright on a tall window and lies wide on a wide one.
 * Units are the platform's (points, dp); [card] is a card's width.
 */
data class MemoryGrid(val columns: Int, val card: Double) {
    companion object {
        /** A card's width over its height. */
        const val CARD_ASPECT: Double = 0.75

        /** The narrowest card a 16-letter face still reads on; a window too small for it scrolls. */
        const val MINIMUM_CARD: Double = 64.0

        /** The card a [MemorySize.roomy] board needs to be offered: one that reads at a glance. */
        const val ROOMY_CARD: Double = 80.0

        /** The grid for [cards] cards in [width] × [height] with [gap] between cards. */
        fun of(cards: Int, width: Double, height: Double, gap: Double): MemoryGrid =
            (2..cards).filter { cards % it == 0 }
                .map { columns ->
                    val rows = cards / columns
                    val byWidth = (width - gap * (columns - 1)) / columns
                    val byHeight = (height - gap * (rows - 1)) / rows * CARD_ASPECT
                    MemoryGrid(columns, min(byWidth, byHeight))
                }
                .maxBy { it.card }
                .let { it.copy(card = max(it.card, MINIMUM_CARD)) }
    }
}

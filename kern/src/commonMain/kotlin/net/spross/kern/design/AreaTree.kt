package net.spross.kern.design

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import net.spross.kern.box.AreaGrowth
import net.spross.kern.model.Language
import net.spross.kern.model.fnv1a64

/**
 * One length of wood: a bowed center line (a quadratic from start through control to end)
 * tapering from [startWidth] to [endWidth]; [parent] is the limb it grows from, -1 for the trunk.
 */
data class TreeLimb(
    val startX: Double,
    val startY: Double,
    val controlX: Double,
    val controlY: Double,
    val endX: Double,
    val endY: Double,
    val startWidth: Double,
    val endWidth: Double,
    val depth: Int,
    val parent: Int,
)

/** Somewhere a mark hangs, facing [angle] (radians) outward from its twig, the [limb]-th. */
data class TreeSlot(val x: Double, val y: Double, val angle: Double, val limb: Int)

/** Where a unit-space point lands: `x + unitX * scale`, `y + unitY * scale`; widths scale alike. */
data class TreeFit(val x: Double, val y: Double, val scale: Double)

/** A tree standing on its own: its foot and its height, foot to crown. */
data class TreeStand(val footX: Double, val footY: Double, val height: Double)

/** One tree in unit space: foot at the origin, growing toward negative y. */
class GrownTree internal constructor(
    val limbs: List<TreeLimb>,
    /** One slot per mark, in rank order: fruit hangs on the first, then blossom, leaf, bud. */
    val slots: List<TreeSlot>,
    /** The side of the square each mark would get if the crown were shared out evenly. */
    val pitch: Double,
    private val left: Double,
    private val right: Double,
    private val rise: Double,
) {
    /**
     * Fitted flush into a box [AreaTree.CROWN_BOX] heights wide, foot on its bottom edge at
     * ([footX], [footY]). The marks hang past it wherever the twigs reach its edge.
     */
    fun fit(footX: Double, footY: Double, height: Double): TreeFit {
        // why: the tighter of the two constraints wins, so a wide crown is narrowed rather than clipped.
        val scale = min(max(height, 1.0) / rise, max(height * AreaTree.CROWN_BOX, 1.0) / (right - left))
        return TreeFit(footX - (left + right) / 2 * scale, footY, scale)
    }
}

/**
 * One tree: its size from what has grown, and its wood and the slots its marks hang on.
 * Lengths are in points (dp); [TreesLayout] stands many of them in rows.
 */
object AreaTree {
    /** Tree heights, foot to crown: the floor is a seedling, the ceiling keeps the tallest area inside its row. */
    const val MIN_HEIGHT = 9.0
    const val MAX_HEIGHT = 42.0

    /**
     * The words met at which a tree reaches full height:
     * past the largest catalog area, so only an area grown with own words reaches it.
     */
    const val FULL_COUNT = 48.0

    /** The summary's tree: a seedling's box and a grown tree's, before a screen lifts them. */
    const val HERO_MIN = 78.0
    const val HERO_MAX = 190.0

    /**
     * The share of a summary screen's height its hero may grow to — the [heroHeight] ceiling —
     * so a grown tree fills a tall phone rather than leaving two-thirds of it empty.
     */
    const val HERO_SHARE = 0.45

    /** The box a tree's wood is fitted into, in heights wide. */
    const val CROWN_BOX = 1.44

    /**
     * How far along the area stands, 0…1 — the one curve every height is cut from:
     * the words it has met, a lapsed one still counted, so a lapse never shrinks the tree.
     * Square-rooted, so the first words met lift a tree most.
     */
    fun standing(tree: AreaGrowth): Double =
        if (tree.isBare) 0.0 else min(1.0, sqrt(tree.stages.active / FULL_COUNT))

    /** How tall the area stands among the others; 0 for an area nothing has happened in. */
    fun height(tree: AreaGrowth): Double =
        if (tree.isBare) 0.0 else MIN_HEIGHT + (MAX_HEIGHT - MIN_HEIGHT) * standing(tree)

    /**
     * The height of the summary's box for [tree]: [ceiling] lifts a grown tree's box on a
     * screen with room to give, and a seedling's floor rises in proportion, so standing still reads as height.
     */
    fun heroHeight(tree: AreaGrowth, ceiling: Double): Double {
        val top = max(ceiling, HERO_MAX)
        val floor = top * HERO_MIN / HERO_MAX
        return floor + (top - floor) * standing(tree)
    }

    /**
     * One tree alone, filling a [width] × [height] box: the ground a little clear of the
     * bottom edge, so what a tree puts below it is not shaved off.
     */
    fun solitary(width: Double, height: Double): TreeStand {
        val baseline = height - 7
        return TreeStand(width / 2, baseline, min(baseline, width * 0.8))
    }

    /**
     * Whose garden the trees grow in: the learner's name and the language they learn,
     * so one learner's trees stand the same on every device and each language grows its own.
     * Case and surrounding spaces in the name make no difference.
     */
    fun garden(learnerName: String?, target: Language): String =
        "${learnerName?.trim()?.lowercase().orEmpty()}|$target"

    /** What one area's tree is grown and drawn from within its [garden]. */
    fun seed(garden: String, area: String): String = "$garden|$area"

    /**
     * Grows one tree carrying [marks] marks, the last [buds] of them buds, from its [seed].
     * The tree forks further the more marks it carries, and hangs slots for at least eight,
     * so a handful of words stay small.
     * The count is the FINISHED tree's, never the drawn height's,
     * so a tree rising through a transition keeps every mark where it hangs.
     */
    fun grow(seed: String, marks: Int, buds: Int): GrownTree {
        if (marks <= 0) return GrownTree(emptyList(), emptyList(), 0.05, -0.5, 0.5, 1.0)
        // why: wood grows to carry leaf (Shinozaki's pipe model), and a breaking bud counts for half a sprig's leaf:
        // its leaf area alone is about a quarter, but a crown of buds also needs twigs enough to hang them at a readable
        // spacing, or they pile at the tips. The crown grows its wood further as its words leaf out.
        val foliage = min(1.0, (marks - buds + buds * BUD_FOLIAGE) / 30.0)
        // How far the tree has forked, in generations: 1.3 a trunk just forking, 5 a crown forked all the way out.
        val vigor = 1.3 + 3.7 * sqrt(foliage)
        val growth = TreeGrowth(fnv1a64(seed).toLong(), vigor)
        // Da Vinci's rule carried down to the ground: the trunk's section is the sum of its twigs', so it widens with the root of the foliage.
        growth.branch(1L, 0.0, 0.0, -PI / 2, 0.16, 0.069 * sqrt(foliage), 0, -1, 1.0)
        val hung = growth.hang(max(8, marks), marks, buds)
        var left = 0.0; var right = 0.0; var top = 0.0
        fun take(x: Double, y: Double) { left = min(left, x); right = max(right, x); top = min(top, y) }
        for (limb in growth.limbs) {
            take(limb.startX, limb.startY); take(limb.controlX, limb.controlY); take(limb.endX, limb.endY)
        }
        for (slot in hung) take(slot.x, slot.y)
        return GrownTree(growth.limbs, hung.take(marks), pitch(hung), left, max(right, left + 0.001), max(-top, 0.001))
    }

    /** How much leaf a bud carries against a leafed-out mark when sizing the wood under it: its leaf area (about 0.28) raised so its twigs stay clear of each other. */
    private const val BUD_FOLIAGE = 0.5

    private fun pitch(slots: List<TreeSlot>): Double {
        val spread = slots.maxOf { it.x } - slots.minOf { it.x }
        val tall = slots.maxOf { it.y } - slots.minOf { it.y }
        return sqrt(max(spread, 0.02) * max(tall, 0.02) / slots.size)
    }
}

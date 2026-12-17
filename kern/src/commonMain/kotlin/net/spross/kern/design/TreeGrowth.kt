package net.spross.kern.design

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

// The wood of one tree and the slots its marks hang on, grown in unit space:
// foot at the origin, growing toward negative y.
//
// The rules are the standard ones for procedural trees at icon size
// (Weber & Penn 1995 §5: at 5–20% of screen height the BRANCH STRUCTURE has to be right):
//
//   · Monopodial branching — one child continues the parent's line and keeps most
//     of its length, the others depart sharply and are shorter.
//   · Da Vinci's rule for taper: r_parent² ≈ Σ r_child², so 0.80² + 0.60² = 1.
//   · Every segment bows slightly; a straight line never occurs in a tree.
//   · A bare trunk before the first fork.
//
// How far the tree has forked is its vigor, in generations: the youngest wood is short,
// and a twig forks once it is full length. Marks hang along every limb but the trunk.

/** The fewest twigs the first marks open, buds or not, and the marks each of them may hold before a bud opens another. */
private const val SPREAD = 3

/** A limb marks hang on; [tip] if it forks no further. */
private class Carrier(val limb: Int, val tip: Boolean)

internal class TreeGrowth(private val seed: Long, private val vigor: Double) {
    val limbs = mutableListOf<TreeLimb>()
    private val carriers = mutableListOf<Carrier>()
    /** How young the tree is, 1 a trunk just forking … 0 a crown forked all the way out. */
    private val youth = ((5 - vigor) / 3.7).coerceIn(0.0, 1.0)

    /** One branch and everything above it, seeded by [path], its name from the trunk up. */
    fun branch(path: Long, x: Double, y: Double, heading: Double, length: Double, width: Double,
               depth: Int, parent: Int, side: Double) {
        val grown = (vigor - depth).coerceIn(0.0, 1.0)
        if (grown <= 0) return
        val angle = level(heading)
        val rng = Stream(seed xor Stream.hash(path))
        // why: a branch dipping below level is a weak one: the further it dips, the shorter it and all beyond it.
        val length = length * (1 - 2 * max(0.0, sin(angle)))
        val reach = length * grown
        val endX = x + cos(angle) * reach
        val endY = y + sin(angle) * reach
        val bow = reach * rng.range(0.04, 0.10) * (if (rng.next() < 0.5) -1 else 1)
        // A branch whose children have not started is a tip, full length or not.
        // why: a twig sprouts at half length, never as a stub — a stub's marks would all sit on its fork.
        val forks = grown >= 1 && vigor >= depth + 1.5
        limbs += TreeLimb(
            x, y,
            (x + endX) / 2 + cos(angle + PI / 2) * bow, (y + endY) / 2 + sin(angle + PI / 2) * bow,
            endX, endY,
            // The trunk flares where it meets the ground; a growing tip narrows to a point.
            if (depth == 0) width * 1.3 else width, width * if (grown < 1) 0.45 + 0.35 * grown else 0.8,
            depth, parent,
        )
        val index = limbs.size - 1
        if (depth >= 1) carriers += Carrier(index, !forks)
        if (!forks) return

        // why: the lead bends little and the others turn well away, so no two siblings
        // part at less than about 30° and run side by side.
        val leadTurn = rng.range(0.05, 0.20) * (if (rng.next() < 0.5) -1 else 1)
        val leadLength = rng.range(0.86, 0.95)
        val sideTurn = offshoot(rng)
        // why: apical dominance — a sapling's leader outgrows its side shoots, which catch up as the crown fills.
        val dominance = 1 - 0.45 * youth
        val sideLength = rng.range(0.76, 0.90) * dominance
        // why: the trunk always forks three ways, so the crown has low limbs on both sides.
        val third = rng.next() < 0.5 || depth == 0
        val thirdTurn = rng.range(0.80, 1.10)
        // why: a short trunk under long first limbs — a low, bushy crown that fits a row.
        val next = if (depth == 0) length * 1.2 else length
        // why: limbs sag under their weight, the more level and the later-born the further.
        val sagged = angle + 0.02 * (depth + 1) * cos(angle)
        branch(path * 4 + 1, endX, endY, sagged + leadTurn, next * leadLength, width * 0.8, depth + 1, index, -side)
        // why: a side branch that would dip past level turns to the other side instead of being clamped
        // flat — two clamped siblings lie on top of each other and stack their leaves.
        val flipped = dips(sagged + side * sideTurn)
        branch(path * 4 + 2, endX, endY, sagged + (if (flipped) -side else side) * sideTurn, next * sideLength,
            width * 0.6, depth + 1, index, -side)
        if (third && !flipped && !dips(sagged - side * thirdTurn)) {
            branch(path * 4 + 3, endX, endY, sagged - side * thirdTurn, next * 0.7 * dominance, width * 0.45, depth + 1, index, side)
        }
    }

    /**
     * [count] slots on the wood in rank order. The first round gives each carrier one mark at
     * its outer end, the levelest and inner wood first so fruit and blossom hang as spur fruit
     * does — but never within reach of a mark already dealt while wood further off is free,
     * the reach shrinking as the crown fills, so they spread over the whole crown.
     * The rest go to whichever carrier holds the fewest for its weighted length, and so do the
     * last [buds] of the first [marks]: a bud is too small to show a twig of its own,
     * and hangs outermost on the twig it shares — once [SPREAD] twigs show, and one for every [SPREAD] marks,
     * so a crown still mostly in bud stands as a tree rather than one stick.
     * The first limbs carry nothing once the tree has finer wood, and until then their share of the marks fades with the crown's [youth].
     */
    fun hang(count: Int, marks: Int, buds: Int): List<TreeSlot> {
        val finest = carriers.filter { limbs[it.limb].depth >= 2 }.ifEmpty { carriers }
        // why: while the crown is young its twigs are short stubs, so the first limbs carry marks too, in proportion to their youth;
        // as the tree forks out, the marks move over to the finer wood.
        val coarse = if (youth > 0) carriers - finest.toSet() else emptyList()
        val carriers = finest
        if (count <= 0 || carriers.isEmpty()) return emptyList()
        fun chord(c: Carrier) = limbs[c.limb].let { hypot(it.endX - it.startX, it.endY - it.startY) }.coerceAtLeast(1e-6)
        fun rank(c: Carrier) = abs(limbs[c.limb].endX - limbs[c.limb].startX) / chord(c) + if (c.tip) 0 else 1
        val pending = carriers.sortedByDescending(::rank).toMutableList()
        var reach = 2 * carriers.sumOf(::chord) / carriers.size
        val outer = carriers.associateWith { at(it, 0.95) }
        val spaced = mutableListOf<Carrier>()
        while (pending.isNotEmpty()) {
            val free = pending.indexOfFirst { c -> spaced.all { distance(outer.getValue(it), outer.getValue(c)) >= reach } }
            if (free < 0 && reach > 1e-6) { reach *= 0.8; continue }
            spaced += pending.removeAt(free.coerceAtLeast(0))
        }
        val dealt = spaced + coarse
        // why: inner wood counts half its length, so the twigs carry most of the foliage.
        val weights = dealt.mapIndexed { i, c -> chord(c) * (if (c.tip) 1.0 else 0.5) * (if (i < spaced.size) 1.0 else youth) }
        val held = IntArray(dealt.size)
        var used = 0
        fun open() = (0 until used) + (spaced.size until dealt.size)
        val order = List(count) { n ->
            val fresh = used < spaced.size && (n < max(max(SPREAD, marks / SPREAD), marks - buds) || n >= marks)
            val i = if (fresh) used++ else open().minBy { held[it] / weights[it] }
            i to held[i]++
        }
        // why: a twig grows from its tip — its buds hang outermost, the marks that leafed out further in.
        val bud = marks - buds until marks
        val place = IntArray(count)
        for (i in open()) {
            val on = order.indices.filter { order[it].first == i }
            on.sortedBy { if (it in bud) 0 else 1 }.forEachIndexed { k, n -> place[n] = k }
        }
        // why: each mark faces whichever side of its wood the marks before it left emptier,
        // so neighbors never turn into one gap and leave another bare.
        val leaf = sqrt(spread(order.indices.map { n -> at(dealt[order[n].first], along(place[n], held[order[n].first])) }) / count) * 0.6
        val reached = mutableListOf<Pair<Double, Double>>()
        return order.mapIndexed { n, (i, _) ->
            val k = place[n]
            val alternate = if ((k % 2 == 1) != (i % 2 == 0)) 1 else -1
            val options = listOf(alternate, -alternate).map { slot(dealt[i], k, held[i], it) }
                .filter { !dips(it.angle) }
                .ifEmpty { listOf(slot(dealt[i], k, held[i], alternate)) }
            fun tip(o: TreeSlot) = o.x + cos(o.angle) * leaf to o.y + sin(o.angle) * leaf
            fun room(o: TreeSlot) = reached.minOfOrNull { distance(it, tip(o)) } ?: 0.0
            // A tie, the first mark among them, keeps the alternation: max picks the first of equals.
            val chosen = options.maxBy(::room).let { it.copy(angle = level(it.angle)) }
            reached += tip(chosen)
            chosen
        }
    }

    /** The area the bounding box of [points] covers. */
    private fun spread(points: List<Pair<Double, Double>>): Double =
        max(points.maxOf { it.first } - points.minOf { it.first }, 0.02) *
            max(points.maxOf { it.second } - points.minOf { it.second }, 0.02)

    /** How far along its carrier the [k]-th of [of] marks sits: from 0.95 down to 0.15. */
    private fun along(k: Int, of: Int) = 0.95 - 0.8 * k / of

    /**
     * The [k]-th of a carrier's [of] marks, spread evenly [along] it on the bark's [side] (±1),
     * turned off the wood as a side branch is; [hang] levels its angle,
     * and as a side branch does, takes the other side where this one would dip past level.
     */
    private fun slot(c: Carrier, k: Int, of: Int, side: Int): TreeSlot {
        val limb = limbs[c.limb]
        val t = along(k, of)
        val (x, y) = at(c, t)
        val heading = heading(limb, t)
        val turn = offshoot(Stream(seed xor Stream.hash(c.limb * 1024L + k)))
        val bark = (limb.startWidth * (1 - t) + limb.endWidth * t) / 2 * side
        return TreeSlot(x + cos(heading + PI / 2) * bark, y + sin(heading + PI / 2) * bark,
            heading + side * turn, c.limb)
    }

    /** How far a side branch, or a leaf, turns off the wood it grows from. */
    private fun offshoot(rng: Stream) = rng.range(0.75, 1.10)

    /** The point [t] of the way along [c]'s center line. */
    private fun at(c: Carrier, t: Double): Pair<Double, Double> {
        val l = limbs[c.limb]
        val u = 1 - t
        return (u * u * l.startX + 2 * u * t * l.controlX + t * t * l.endX) to
            (u * u * l.startY + 2 * u * t * l.controlY + t * t * l.endY)
    }

    private fun distance(a: Pair<Double, Double>, b: Pair<Double, Double>) = hypot(a.first - b.first, a.second - b.second)

    /** The direction [limb]'s center line runs [t] of the way along. */
    private fun heading(limb: TreeLimb, t: Double): Double {
        val u = 1 - t
        return atan2(u * (limb.controlY - limb.startY) + t * (limb.endY - limb.controlY),
            u * (limb.controlX - limb.startX) + t * (limb.endX - limb.controlX))
    }
}

/** SplitMix64: a stable stream per seed. */
internal class Stream(private var state: Long) {
    fun next(): Double = (hash(state.also { state += GOLDEN }) ushr 11).toDouble() / (1L shl 53)
    fun range(low: Double, high: Double) = low + (high - low) * next()

    companion object {
        private const val GOLDEN = -0x61c8864680b583ebL

        fun hash(value: Long): Long {
            var x = value + GOLDEN
            x = (x xor (x ushr 30)) * -0x40a7b892e31b1a47L
            x = (x xor (x ushr 27)) * -0x6b2fb644ecceee15L
            return x xor (x ushr 31)
        }
    }
}

/** [angle] measured from straight up: a heading to the left stays on the left, in −3π/2 … π/2. */
private fun upright(angle: Double): Double = (angle + 1.5 * PI).mod(2 * PI) - 1.5 * PI

/**
 * [angle] dipping a little below horizontal at most — branch, leaf and leaflet alike;
 * any further and it hangs under the crown.
 */
internal fun level(angle: Double): Double = upright(angle).coerceIn(-PI - DIP, DIP)

/** Whether [angle] dips further below horizontal than [level] lets it. */
internal fun dips(angle: Double): Boolean = upright(angle).let { it < -PI - DIP || it > DIP }

/** How far below horizontal wood and leaves may dip. */
private const val DIP = 0.25

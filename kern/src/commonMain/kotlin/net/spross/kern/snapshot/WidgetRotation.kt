package net.spross.kern.snapshot

/**
 * Which of a widget's exposure rows stand on the tile at a moment.
 *
 * The head walks kern's attention ranking one row per step, and its position is read off the
 * clock itself, epoch-aligned — so a tile that reloads, or a host that rebuilds its timeline,
 * picks the rotation up where it stands instead of starting it over at the first row.
 * How many rows a tile shows is the platform's: each tile family holds its own count.
 */
object WidgetRotation {

    /**
     * How long one window stands before the head moves on, on every platform.
     * A Glance tile has no timeline to hand its host and is redrawn at most every thirty minutes,
     * so the half hour is the shortest step both phones can keep.
     */
    const val STEP_MILLIS: Long = 30 * 60 * 1000

    /**
     * Indices into [rowCount] rows, head first, in ranking order from the head on:
     * at most [count] of them and never one twice, so a short box does not repeat a word in one tile.
     */
    fun window(rowCount: Int, nowEpochMillis: Long, count: Int, stepMillis: Long): List<Int> {
        if (rowCount <= 0 || count <= 0) return emptyList()
        val head = nowEpochMillis.floorDiv(stepMillis).mod(rowCount.toLong()).toInt()
        return (0 until minOf(count, rowCount)).map { (head + it) % rowCount }
    }
}

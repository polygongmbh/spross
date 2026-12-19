package net.spross.kern.catalog

/**
 * The one-page tour of what Spross offers: the full list on first arrival at Home,
 * and after an update only the highlights that shipped since the version last shown.
 * Each platform words each highlight; a major feature earns one with its version in [since] (`docs/release.md`).
 */
enum class FeatureHighlight(
    /** The glyph leading the highlight's line. */
    val emoji: String,
    /** The version it shipped in: an update past it shows it as new. */
    val since: String,
) {
    /** Mini-games on the Meadow (numbers, letters, dates, sentences). */
    Meadow("🌼", "11.0"),

    /** Memory game: match vocabulary pairs solo or taking turns with friends. */
    Memory("🃏", "11.0"),

    /** Listening: relaxed hands-free exposure by ear. */
    Listening("🎧", "11.0"),

    /** Orchard (Box): pick areas to focus on or add your own words. */
    Box("🌳", "11.0"),
}

/** What to show now: the full tour on first arrival, or only what's new since the last version shown. */
data class FeatureTourPage(
    val isUpdate: Boolean,
    val highlights: List<FeatureHighlight>,
)

object FeatureTour {
    /** The whole tour, also for opening it again from Settings. */
    val all: FeatureTourPage = FeatureTourPage(isUpdate = false, highlights = FeatureHighlight.entries)

    /**
     * The whole tour when none was shown yet ([seen] null), the highlights newer than [seen]
     * after an update, or null when nothing is new.
     */
    fun page(seen: String?, current: String): FeatureTourPage? {
        if (seen == null) return all
        if (!isVersion(current, newerThan = seen)) return null
        val fresh = FeatureHighlight.entries.filter {
            isVersion(it.since, newerThan = seen) && !isVersion(it.since, newerThan = current)
        }
        return fresh.takeIf { it.isNotEmpty() }?.let { FeatureTourPage(isUpdate = true, highlights = it) }
    }

    /** Compares dotted versions by number, so 11.10 is newer than 11.2; a missing part counts as 0. */
    fun isVersion(a: String, newerThan: String): Boolean {
        val lhs = a.split('.').map { it.toIntOrNull() ?: 0 }
        val rhs = newerThan.split('.').map { it.toIntOrNull() ?: 0 }
        val count = maxOf(lhs.size, rhs.size)
        for (i in 0 until count) {
            val l = lhs.getOrElse(i) { 0 }
            val r = rhs.getOrElse(i) { 0 }
            if (l != r) return l > r
        }
        return false
    }
}

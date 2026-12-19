package net.spross.app

import net.spross.kern.catalog.FeatureTour

private const val KEY_TOUR_SEEN_VERSION = "tour.seenVersion"

/**
 * Opens the welcome tour on first arrival at Home, or the what's-new highlights after an update,
 * and records [currentVersion] so the same version is shown at most once.
 */
fun AppModel.showTourIfDue(currentVersion: String) {
    if (screen != Screen.Home || box == null || tourPage != null) return
    val seen = prefs.getString(KEY_TOUR_SEEN_VERSION, null)
    val page = FeatureTour.page(seen, currentVersion)
    if (seen != currentVersion) {
        prefs.edit().putString(KEY_TOUR_SEEN_VERSION, currentVersion).apply()
    }
    tourPage = page
}

/** Reopens the full tour over Home, where every highlight link lands cleanly. */
fun AppModel.showTour() {
    tourPage = FeatureTour.all
    navigate(Screen.Home)
}

fun AppModel.dismissTour() {
    tourPage = null
}

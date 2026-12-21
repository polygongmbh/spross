package net.spross.kern.catalog

/**
 * The first run's pages, in the order they are walked: the name and pair ([LanguageChoices]),
 * how much of the learning language the learner already knows, then the areas to start with
 * ([net.spross.kern.box.PlacementFlow] says whether the level's check and the areas are asked).
 * Only the end of the flow commits, so the box is joined once.
 */
enum class OnboardingPage {
    Languages, Level, Areas;

    /** The page the forward button turns to; null on the last, whose button joins the box. */
    val next: OnboardingPage?
        get() = when (this) {
            Languages -> Level
            Level -> Areas
            Areas -> null
        }

    /** The page the way back turns to; null on the first. */
    val back: OnboardingPage?
        get() = when (this) {
            Languages -> null
            Level -> Languages
            Areas -> Level
        }

    /** The glyph heading the page. */
    val emoji: String
        get() = when (this) {
            Languages -> "👋"
            Level -> "🪴"
            Areas -> "🧺"
        }
}

/**
 * The tour's stops, in the order the page lists them:
 * the day's round on Home, the box where the learner picks what comes next,
 * then the meadow's drills for one element at a time.
 */
enum class OnboardingTourStop {
    Home, Box, Meadow;

    /** The glyph beside the stop's name. */
    val emoji: String
        get() = when (this) {
            Home -> "🏡"
            Box -> "🌳"
            Meadow -> "🌼"
        }
}

object Onboarding {
    /** Long enough to read as a page turn, short enough that the tap still feels answered. */
    const val PAGE_FADE_MS: Int = 200
}

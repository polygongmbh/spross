package net.spross.kern.catalog

/**
 * The first run's pages, in the order they are walked: the pair ([LanguageChoices]),
 * then the one tour that says where things are, how a round is answered and that the
 * difficulty follows the learner ([OnboardingTourStop]).
 * Only the last one commits, so the box is joined once, behind something worth reading.
 */
enum class OnboardingPage {
    Languages, Tour;

    /** The page the forward button turns to; null on the last, whose button joins the box. */
    val next: OnboardingPage?
        get() = when (this) {
            Languages -> Tour
            Tour -> null
        }

    /** The page the way back turns to; null on the first. */
    val back: OnboardingPage?
        get() = when (this) {
            Languages -> null
            Tour -> Languages
        }

    /** The glyph heading the page. */
    val emoji: String
        get() = when (this) {
            Languages -> "👋"
            Tour -> "🌱"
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

    /** Where the pages open: a restart of a pair already made has nothing left to ask on the pair's own page. */
    fun openingPage(restart: Boolean): OnboardingPage = if (restart) OnboardingPage.Tour else OnboardingPage.Languages
}

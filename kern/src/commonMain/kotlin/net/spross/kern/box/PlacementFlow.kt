package net.spross.kern.box

/** A step committing a level runs, after the level is chosen. */
enum class PlacementStep {
    /** The check refines the level ([PlacementCheckRun]). */
    Check,

    /** The areas to start with, any or none ([BoxEngine.start]). */
    Areas,
}

/**
 * The one order a level commits in, wherever it is asked — setup, a language with no box yet, the Box's level row:
 * the level, then the check where the level has a floor to refine, then the areas to start with where any are left;
 * then the pick is placed ([BoxEngine.start]). [box] is the box the pick lands in, null for one not opened yet.
 */
class PlacementFlow(private val ladder: PlacementLadder, private val box: BoxState? = null) {

    /** The first step once [level] is committed; null where nothing is left to ask. */
    fun afterLevel(level: PlacementLevel): PlacementStep? {
        val floor = ladder.floor(level)
        return if (floor != null) PlacementStep.Check else afterCheck(floor)
    }

    /** The step after a placement through [throughArea] is settled; null where nothing is left to ask. */
    fun afterCheck(throughArea: String?): PlacementStep? = PlacementStep.Areas.takeIf { startAreas(throughArea).isNotEmpty() }

    /**
     * The areas a placement through [throughArea] leaves to start with ([PlacementLadder.areasAfter]);
     * in a box already learning, only those with a card still to queue.
     */
    fun startAreas(throughArea: String?): List<String> {
        val areas = ladder.areasAfter(throughArea)
        val box = box ?: return areas
        return areas.filter { BoxBrowser.queueableCardIds(box, it).isNotEmpty() }
    }

    companion object {
        /**
         * Whether onboarding should open a first review round after placing:
         * a completed check's answers already count as that first round,
         * while starting fresh or skipping the check still opens one.
         */
        fun opensFirstRound(checkAnswers: List<PlacementAnswer>): Boolean = checkAnswers.isEmpty()
    }
}

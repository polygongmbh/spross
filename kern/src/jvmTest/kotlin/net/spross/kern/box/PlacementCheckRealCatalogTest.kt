package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.model.articledForm

/**
 * The real ladder against [PlacementCheck.MAX_WORDS]: a bisection closes within it from every level, every shelf split,
 * on the learner's frontier, or on the next level's baseline where the frontier lies above it.
 */
class PlacementCheckRealCatalogTest {

    @Test
    fun aBisectionOfTheRealLadderClosesWithinTheCap() {
        val catalog = RealCatalog.catalog
        // why: each target's ladder once, from the first source that offers it, keeps the gate fast.
        val pairs = catalog.languages.keys.flatMap { source -> catalog.availableTargets(source).map { source to it.code } }
            .distinctBy { it.second }
        for ((source, target) in pairs) {
            val cards = catalog.join(source, target)
            val byId = cards.associateBy { it.id }
            val ladder = PlacementLadder(cards)
            val check = PlacementCheck(cards, catalog.languages.getValue(target), catalog.languages.getValue(source))
            for (frontier in -1 until ladder.shelves.size - 1) {
                // why: one of each on every shelf asks the third word everywhere, the longest a check can run.
                val learner = { s: PlacementCheckState ->
                    val card = byId.getValue(s.probe!!.cardId)
                    val knows = s.asked == 0 || (s.asked == 2 && ladder.shelfIndex(card.area) <= frontier)
                    if (knows) articledForm(card.target.grammar["article"], card.target.text) else ""
                }
                for (level in PlacementLevel.entries) {
                    val floor = ladder.floor(level)
                    var s = check.open(floor, seed = 1)
                    while (!s.finished) s = check.answer(s, learner(s))
                    assertFalse(s.capped, "$source→$target from $level, knowing through shelf $frontier")
                    val placed = minOf(frontier, ladder.ceiling(floor))
                    assertEquals(ladder.shelves.getOrNull(placed)?.area, s.throughArea, "$source→$target from $level")
                }
            }
        }
    }
}

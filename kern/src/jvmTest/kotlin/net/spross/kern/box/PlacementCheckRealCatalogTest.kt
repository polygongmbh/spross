package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.model.articledForm

/** The real ladder against [PlacementCheck.MAX_WORDS]: a search closes within it from every level's baseline, every shelf split. */
class PlacementCheckRealCatalogTest {

    @Test
    fun aSearchOfTheRealLadderClosesWithinTheCap() {
        val catalog = RealCatalog.catalog
        // why: each target's ladder once, from the first source that offers it, keeps the gate fast.
        val pairs = catalog.languages.keys.flatMap { source -> catalog.availableTargets(source).map { source to it.code } }
            .distinctBy { it.second }
        for ((source, target) in pairs) {
            val cards = catalog.join(source, target)
            val byId = cards.associateBy { it.id }
            val ladder = PlacementLadder(cards, catalog.groups)
            val check = PlacementCheck(cards, catalog.languages.getValue(target), catalog.languages.getValue(source))
            for (frontier in -1 until ladder.shelves.size - 1) {
                // why: one of each on every shelf asks the third word everywhere, the longest a check can run.
                val learner = { s: PlacementCheckState ->
                    val card = byId.getValue(s.probe!!.cardId)
                    val knows = s.asked == 0 || (s.asked == 2 && ladder.shelfIndex(card.area) <= frontier)
                    if (knows) articledForm(card.target.grammar["article"], card.target.text) else ""
                }
                // why: "just starting" has no baseline and asks no check.
                for (floor in PlacementLevel.entries.drop(1).map { assertNotNull(ladder.floor(it), "$source→$target $it") }) {
                    var s = check.open(floor, seed = 1)
                    while (!s.finished) s = check.answer(s, learner(s), Box.day1)
                    assertFalse(s.capped, "$source→$target from $floor, knowing through shelf $frontier")
                    assertEquals(ladder.shelves.getOrNull(frontier)?.area, s.throughArea, "$source→$target from $floor")
                }
            }
        }
    }
}

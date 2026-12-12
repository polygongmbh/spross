package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.Rating
import net.spross.kern.store.BoxMerge
import net.spross.kern.store.StoreCodec
import net.spross.kern.store.StoredBox

/** Starting a box grown: where each level's floor falls, what a placement seeds, and how it is adjusted and travels. */
class PlacementTests {

    /** Four shelves of ten words (w01…w40), a phrase on the first and an own word. */
    private val words = (1..40).map { Box.word(it, area = "area" + ((it - 1) / 10 + 1)) }
    private val phrase = Box.phrase("p1", components = listOf("w01", "w02"), seedIndex = 5)
    private val own = Box.word(99, area = OwnWords.AREA)
    private val fresh = Box.state(words + phrase + own)
    private val ladder = PlacementLadder(fresh.cards.values)

    private val day2 = Box.plusDays(Box.day1, 1.0)

    private fun placed(level: PlacementLevel, state: BoxState = fresh, now: Long = Box.day1) =
        BoxEngine.place(state, ladder.floor(level), now)

    private fun seeded(state: BoxState) = state.scheduling.values.filter { it.seed != null }.map { it.cardId }.toSet()

    @Test
    fun eachLevelsFloorIsTheWholeShelvesNearestItsShare() {
        assertEquals(
            listOf(null, "area1", "area2", "area3"),
            PlacementLevel.entries.map { ladder.floor(it) },
        )
        assertEquals(30, ladder.wordsThrough("area3"))
    }

    @Test
    fun onlySingleCatalogWordsArePlaced() {
        assertEquals(40, ladder.wordCount)
        val box = placed(PlacementLevel.Comfortable)
        assertEquals((1..30).map { Box.id(it) }.toSet(), seeded(box))
    }

    @Test
    fun theAreasLeftToStartWithFollowTheFrontier() {
        assertEquals(listOf("area3", "area4"), ladder.areasAfter("area2"))
        assertEquals(listOf("area1", "area2", "area3", "area4"), ladder.areasAfter(null))
    }

    @Test
    fun startingPlacesNothing() {
        assertEquals(fresh.scheduling, placed(PlacementLevel.Starting).scheduling)
    }

    /** A check that passed a shelf beyond a floor stands at that floor's level until the next floor. */
    @Test
    fun aPlacementStandsAtTheHighestLevelItReaches() {
        assertEquals(PlacementLevel.Basics, ladder.level("area1"))
        assertEquals(PlacementLevel.Comfortable, ladder.level("area4"))
        assertEquals(PlacementLevel.Starting, ladder.level(null))
    }

    /** Fruit at the back of the orchard, settled at the frontier, falling in word order, due as its stability passes. */
    @Test
    fun theSeedsFallFromFruitToSettledInWordOrder() {
        val box = placed(PlacementLevel.Comfortable)
        val stabilities = (1..30).map { box.scheduling.getValue(Box.id(it)).memory!!.stability }
        assertTrue(stabilities.first() >= MATURED_STABILITY)
        assertTrue(stabilities.last() >= SETTLED_STABILITY && stabilities.last() < MATURED_STABILITY)
        assertEquals(stabilities.sortedDescending(), stabilities)
        assertEquals(0, BoxEngine.dueCount(box, Box.plusDays(Box.day1, 30.0)))
    }

    @Test
    fun aPlacementGivesNoAnswers() {
        val box = placed(PlacementLevel.Comfortable)
        assertEquals(0, BoxEngine.today(box, Box.day1, Box.TZ).answers)
    }

    @Test
    fun theNextNewWordIsTheFirstOfTheEntryShelf() {
        val box = placed(PlacementLevel.GettingBy)
        val next = Growth.newCandidates(box, budget = 2, capacity = 2).newCards
        assertEquals(listOf("w21"), next)
    }

    /** Lowering takes back the placed words past the new floor nobody answered; a word answered since stays. */
    @Test
    fun loweringKeepsWhatWasAnswered() {
        val answered = Box.answered(placed(PlacementLevel.Comfortable), "w25", Rating.Good, day2)
        val lowered = placed(PlacementLevel.Basics, answered, day2)
        assertEquals((1..10).map { Box.id(it) }.toSet() + "w25", seeded(lowered))
    }

    @Test
    fun raisingLeavesQueuedAndSuspendedWordsAlone() {
        val curated = BoxEngine.setSuspended(BoxEngine.queue(fresh, listOf("w03")), "w04", true, Box.day1)
        val box = placed(PlacementLevel.Basics, curated)
        assertTrue("w03" in box.queued)
        assertNull(box.scheduling.getValue("w04").seed)
    }

    @Test
    fun thePlacementRoundTrips() {
        val box = placed(PlacementLevel.GettingBy)
        val back = StoreCodec.decode(StoreCodec.encode(StoredBox.of(box)))
        assertEquals(box.placement, back.placement)
        assertEquals(box.scheduling, back.scheduling)
    }

    /** A level lowered on one device is not raised back by the other device's older copy. */
    @Test
    fun aLoweredLevelTravels() {
        val tablet = placed(PlacementLevel.Comfortable)
        val phone = placed(PlacementLevel.Basics, tablet, day2)
        val merged = BoxMerge.merge(StoredBox.of(tablet), StoredBox.of(phone))
        assertEquals(seeded(phone), merged.scheduling.values.filter { it.seed != null }.map { it.cardId }.toSet())
        assertEquals(phone.placement, merged.placement)
    }

    @Test
    fun aResetClearsThePlacement() {
        val reset = BoxEngine.reset(placed(PlacementLevel.Comfortable), day2)
        assertNull(reset.placement)
        val merged = BoxMerge.merge(StoredBox.of(placed(PlacementLevel.Comfortable)), StoredBox.of(reset))
        assertNull(merged.placement)
        assertTrue(merged.scheduling.isEmpty())
    }
}

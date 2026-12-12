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

    /**
     * Four shelves of ten words (w01…w40), an own word, and three phrases:
     * p1 built from w01 and w02, p2 from w05 and w25 in an area of phrases alone, p3 naming no words on the second shelf.
     */
    private val words = (1..40).map { Box.word(it, area = "area" + ((it - 1) / 10 + 1)) }
    private val phrases = listOf(
        Box.phrase("p1", components = listOf("w01", "w02"), seedIndex = 5),
        Box.phrase("p2", components = listOf("w05", "w25"), area = "area5", seedIndex = 41),
        Box.phrase("p3", components = emptyList(), area = "area2", seedIndex = 15),
    )
    private val own = Box.word(99, area = OwnWords.AREA)
    private val fresh = Box.state(words + phrases + own)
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
    fun theWordsAndThePhrasesBuiltFromThemArePlaced() {
        assertEquals(40, ladder.wordCount)
        val box = placed(PlacementLevel.Comfortable)
        assertEquals((1..30).map { Box.id(it) }.toSet() + listOf("p1", "p2", "p3"), seeded(box))
    }

    /** A phrase follows its words: placed once they all are, below the weakest of them. */
    @Test
    fun aPhraseStartsPlacedBelowItsWordsOnceTheyAllAre() {
        val box = placed(PlacementLevel.Basics)
        assertEquals((1..10).map { Box.id(it) }.toSet() + "p1", seeded(box))
        val stability = { id: String -> box.scheduling.getValue(id).memory!!.stability }
        assertTrue(stability("p1") < minOf(stability("w01"), stability("w02")))
    }

    /** A placed area is placed whole, its phrases naming no words included; a phrase elsewhere follows its words. */
    @Test
    fun aPlacedAreaIsPlacedWhole() {
        assertTrue("p3" !in seeded(placed(PlacementLevel.Basics)))
        assertTrue("p3" in seeded(placed(PlacementLevel.GettingBy)))
        assertTrue("p2" !in seeded(placed(PlacementLevel.GettingBy)))
    }

    @Test
    fun theAreasLeftToStartWithFollowTheFrontier() {
        assertEquals(listOf("area3", "area4", "area5"), ladder.areasAfter("area2"))
        assertEquals(listOf("area1", "area2", "area3", "area4", "area5"), ladder.areasAfter(null))
    }

    /** The areas picked to start with lead the first rounds in the order picked; one the placement covers is passed over. */
    @Test
    fun thePickedAreasLeadInTheOrderPicked() {
        val box = BoxEngine.start(fresh, ladder.floor(PlacementLevel.Basics), listOf("area4", "area1", "area3"), Box.day1)
        val next = Growth.newCandidates(box, budget = 20, capacity = 20).newCards
        assertEquals((31..40).map { Box.id(it) } + (21..30).map { Box.id(it) }, next)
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
        assertEquals(0, BoxEngine.dueCount(box, Box.plusDays(Box.day1, 15.0)))
    }

    @Test
    fun aPlacementGivesNoAnswers() {
        val box = placed(PlacementLevel.Comfortable)
        assertEquals(0, BoxEngine.today(box, Box.day1, Box.TZ).answers)
    }

    @Test
    fun theNextNewWordIsTheFirstOfTheEntryShelf() {
        val box = placed(PlacementLevel.GettingBy)
        val next = Growth.newCandidates(box, budget = 1, capacity = 1)
        assertEquals(listOf("w21"), next.newCards + next.unlockedPhrases)
    }

    /** Lowering takes back the placed words and phrases past the new floor nobody answered; a word answered since stays. */
    @Test
    fun loweringKeepsWhatWasAnswered() {
        val answered = Box.answered(placed(PlacementLevel.Comfortable), "w25", Rating.Good, day2)
        val lowered = placed(PlacementLevel.Basics, answered, day2)
        assertEquals((1..10).map { Box.id(it) }.toSet() + "w25" + "p1", seeded(lowered))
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

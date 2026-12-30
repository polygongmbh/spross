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
    private val ladder = PlacementLadder(fresh.cards.values, Box.levelGroups(listOf("area1", "area2", "area3", "area4", "area5")))

    private val day2 = Box.plusDays(Box.day1, 1.0)

    private fun placed(level: PlacementLevel, state: BoxState = fresh, now: Long = Box.day1) =
        BoxEngine.place(state, ladder.floor(level), now)

    private fun seeded(state: BoxState) = state.scheduling.values.filter { it.seed != null }.map { it.cardId }.toSet()

    /** A level's floor is the last shelf of the group that ends it, and its choice names the groups it adds over the level below. */
    @Test
    fun aLevelEndsWithItsGroup() {
        val groups = listOf(
            Box.group("One", "area1"),
            Box.group("Two", "area2", "area3", level = PlacementLevel.Basics),
            Box.group("Three", "area4", "area5", level = PlacementLevel.GettingBy),
        )
        val byGroups = PlacementLadder(fresh.cards.values, groups)
        assertEquals("area3", byGroups.floor(PlacementLevel.Basics))
        assertEquals(listOf("One", "Two"), byGroups.addedGroups(PlacementLevel.Basics).map { it.id })
        assertEquals(listOf("Three"), byGroups.addedGroups(PlacementLevel.GettingBy).map { it.id })
    }

    @Test
    fun theWordsAndThePhrasesBuiltFromThemArePlaced() {
        assertEquals(40, ladder.wordCount)
        val box = placed(PlacementLevel.Comfortable)
        assertEquals((1..30).map { Box.id(it) }.toSet() + listOf("p1", "p2", "p3"), seeded(box))
    }

    /** A phrase follows its words: placed once they all are, and due after the last of them. */
    @Test
    fun aPhraseComesDueAfterItsWords() {
        val box = placed(PlacementLevel.Basics)
        assertEquals((1..10).map { Box.id(it) }.toSet() + "p1", seeded(box))
        val due = { id: String -> box.scheduling.getValue(id).due!! }
        assertTrue(due("p1") > maxOf(due("w01"), due("w02")))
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
        val box = BoxEngine.start(fresh, ladder.floor(PlacementLevel.Basics), listOf("area4", "area1", "area3"), emptyList(), Box.day1)
        val next = Growth.newCandidates(box, budget = 20, capacity = 20).newCards
        assertEquals((31..40).map { Box.id(it) } + (21..30).map { Box.id(it) }, next)
    }

    // The check's answers, booked by a placement through area1

    private fun checked(vararg answers: PlacementAnswer) =
        BoxEngine.start(fresh, ladder.floor(PlacementLevel.Basics), emptyList(), answers.toList(), Box.day1)

    /** A word the check missed inside the placement is not seeded but booked as the miss it was, so it comes back in the first rounds. */
    @Test
    fun aWordMissedInsideComesBackSoon() {
        val box = checked(PlacementAnswer("w03", known = false, Box.day1))
        assertNull(box.scheduling.getValue("w03").seed)
        assertEquals(listOf("w03"), Box.dueIds(box, day2))
    }

    /** A word the check knew past the placement is booked as the first Good a round would give it, a review of the day. */
    @Test
    fun aWordKnownPastThePlacementIsAFirstGood() {
        val box = checked(PlacementAnswer("w15", known = true, Box.day1))
        assertEquals(Box.answered(fresh, "w15", Rating.Good, Box.day1).scheduling["w15"], box.scheduling["w15"])
        assertEquals(1, BoxEngine.today(box, Box.day1, Box.TZ).answers)
    }

    @Test
    fun aWordKnownInsideKeepsItsSeed() {
        val box = checked(PlacementAnswer("w03", known = true, Box.day1))
        assertEquals(placed(PlacementLevel.Basics).scheduling["w03"], box.scheduling["w03"])
    }

    /** A word the learner answered before is booked as any review of it is, a miss as the lapse it was. */
    @Test
    fun aMissOnAnAnsweredWordIsALapse() {
        val answered = Box.answered(fresh, "w15", Rating.Good, Box.day1)
        val box = BoxEngine.start(answered, ladder.floor(PlacementLevel.Basics), emptyList(), listOf(PlacementAnswer("w15", known = false, day2)), day2)
        assertEquals(Box.answered(answered, "w15", Rating.Again, day2).scheduling["w15"], box.scheduling["w15"])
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

    /** Each area falls in word order, and an earlier area seeds stronger than the frontier's, where the check is least sure. */
    @Test
    fun theFrontierSeedsWeakerThanTheCore() {
        val box = placed(PlacementLevel.Comfortable)
        val stability = { n: Int -> box.scheduling.getValue(Box.id(n)).memory!!.stability }
        val first = (1..10).map(stability)
        val frontier = (21..30).map(stability)
        assertEquals(first.sortedDescending(), first)
        assertTrue(first.zip(frontier).all { (core, edge) -> core > edge })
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
        val curated = BoxEngine.setSuspended(BoxEngine.queue(fresh, listOf("w03"), Box.day1), "w04", true, Box.day1)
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

    /** Learning raises the level the box stands at as a placement does. */
    @Test
    fun theLevelReachedFollowsWhatWasLearned() {
        assertEquals(PlacementLevel.Starting, ladder.reached(fresh))
        assertEquals(PlacementLevel.Basics, ladder.reached(placed(PlacementLevel.Basics)))
        val learned = (1..20).fold(fresh) { box, n -> BoxEngine.answer(box, Box.id(n), Rating.Good, Box.day1) }
        assertEquals(PlacementLevel.GettingBy, ladder.reached(learned))
    }

    /** Days of reviews settle a learner in, however many a single day holds; placed words are no reviews. */
    @Test
    fun aLearnerSettlesInOverDaysOfReviews() {
        fun settlingIn(box: BoxState) = BoxEngine.statistics(box, Box.day1, Box.TZ).settlingIn
        val start = placed(PlacementLevel.Comfortable)
        val oneDay = (1..20).fold(start) { box, n -> BoxEngine.answer(box, Box.id(n), Rating.Good, Box.day1) }
        val week = (1..7).fold(start) { box, n -> BoxEngine.answer(box, Box.id(n), Rating.Good, Box.plusDays(Box.day1, n.toDouble())) }
        assertTrue(settlingIn(oneDay))
        assertEquals(false, settlingIn(week))
    }
}

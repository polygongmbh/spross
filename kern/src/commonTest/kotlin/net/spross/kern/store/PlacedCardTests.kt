package net.spross.kern.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.box.TallyPartKind
import net.spross.kern.box.origin
import net.spross.kern.box.tallyKind
import net.spross.kern.model.CardSeed
import net.spross.kern.model.MemoryState
import net.spross.kern.model.Rating

/** A card a placement seeded: what an answer does to it, and how the store and a merge carry it. */
class PlacedCardTests {

    private val seed = CardSeed(Box.instant(Box.day1), MemoryState(stability = 60.0, difficulty = 5.1))

    /** w01 and w02 placed, w03 unseen. */
    private val placed: BoxState = Box.state((1..3).map { Box.word(it) }).let { state ->
        state.copy(scheduling = listOf("w01", "w02").associateWith { origin(it, seed) })
    }

    private val later = Box.plusDays(Box.day1, 50.0)

    private fun roundTrip(state: BoxState): BoxState =
        StoreCodec.decode(StoreCodec.encode(StoredBox.of(state))).join(state.cards.values.toList(), state.joinStamp)

    @Test
    fun aPlacedCardIsDueOnceItsStabilityHasPassed() {
        assertEquals(Box.instant(Box.plusDays(Box.day1, 60.0)), placed.scheduling.getValue("w01").due)
    }

    /** The first review credits the time since the placement, so a word known after fifty days grows past its seed. */
    @Test
    fun anAnswerCreditsTheTimeSinceThePlacement() {
        val answered = Box.answered(placed, "w01", Rating.Good, later).scheduling.getValue("w01")
        assertTrue(answered.memory!!.stability > seed.memory.stability)
    }

    @Test
    fun aPlacedCardsFirstAnswerIsNoIntroduction() {
        val before = placed.scheduling.getValue("w01")
        val after = Box.answered(placed, "w01", Rating.Good, later).scheduling.getValue("w01")
        assertEquals(TallyPartKind.Reviewed, tallyKind(before, after))
        assertEquals(0, BoxEngine.today(Box.answered(placed, "w01", Rating.Good, later), later, Box.TZ).introduced)
    }

    @Test
    fun aPlacedCardNobodyAnsweredRoundTrips() {
        assertEquals(placed, roundTrip(placed))
    }

    @Test
    fun aPlacedCardAnsweredAndReloadedIsTheScheduleItHad() {
        val answered = Box.answered(placed, "w01", Rating.Again, later)
        assertEquals(answered, roundTrip(answered))
    }

    /** An app older than placement reads past the seeds rather than refusing the box. */
    @Test
    fun aFileWithoutItsSeedsStillOpens() {
        val answered = Box.answered(placed, "w01", Rating.Good, later)
        val json = StoreJson.json.parseToJsonElement(StoreCodec.encode(StoredBox.of(answered))) as JsonObject
        val back = StoreCodec.decode(JsonObject(json - "placed").toString())
        assertEquals(setOf("w01"), back.scheduling.keys)
    }

    @Test
    fun aPlacementOnOneDeviceReachesTheOther() {
        val elsewhere = StoredBox.of(Box.state(placed.cards.values.toList()))
        val merged = BoxMerge.merge(elsewhere, StoredBox.of(placed))
        assertEquals(placed.scheduling, merged.scheduling)
    }

    @Test
    fun answersOnOneDeviceStartFromThePlacementTheOtherMade() {
        val answered = Box.answered(placed, "w01", Rating.Good, later)
        val merged = BoxMerge.merge(StoredBox.of(placed), StoredBox.of(answered))
        assertEquals(answered.scheduling.getValue("w01"), merged.scheduling.getValue("w01"))
    }

    /** A placement taken back on one device stays taken back, rather than the other device's copy restoring it. */
    @Test
    fun aPlacementForgottenAfterwardsIsGoneFromTheMerge() {
        val forgotten = BoxEngine.forget(placed, "w02", Box.plusDays(Box.day1, 1.0))
        val merged = BoxMerge.merge(StoredBox.of(placed), StoredBox.of(forgotten))
        assertNull(merged.scheduling["w02"])
        assertEquals(placed.scheduling["w01"], merged.scheduling["w01"])
    }

    /** A word answered on one device before the other placed it keeps its own history. */
    @Test
    fun anAnswerOlderThanThePlacementOutranksIt() {
        val answeredFirst = Box.answered(
            Box.state(placed.cards.values.toList()), "w01", Rating.Good, Box.plusDays(Box.day1, -3.0),
        )
        val merged = BoxMerge.merge(StoredBox.of(placed), StoredBox.of(answeredFirst))
        assertEquals(answeredFirst.scheduling.getValue("w01"), merged.scheduling.getValue("w01"))
    }
}

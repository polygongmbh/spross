package net.spross.kern.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine

/** One language's stored file: what it carries and what it refuses. */
class StoreCodecTests {

    private val state = StoreFixture.state()

    /** Hand-built file, so a refusal test says which one thing is wrong. */
    private fun doc(
        cards: String = """"w1":[100,[[50,3]]]""",
        schemaVersion: Int = StoreCodec.SCHEMA_VERSION,
        extra: String = "",
    ): String = """{"cards":{$cards},"schemaVersion":$schemaVersion$extra}"""

    @Test
    fun aBoxRoundTripsBackToTheStateItHeld() {
        val back = StoreCodec.decode(StoreCodec.encode(StoredBox.of(state)))
        assertEquals(state, back.join(StoreFixture.cards, StoreFixture.stamp))
    }

    @Test
    fun theDrillTallyRoundTrips() {
        val drilled = BoxEngine.bookDrillAnswers(state, 4, Box.day1, Box.TZ)
        val back = StoreCodec.decode(StoreCodec.encode(StoredBox.of(drilled)))
        assertEquals(drilled.drillDays, back.drillDays)
    }

    /** A word set aside stays set aside, whether or not it was ever answered. */
    @Test
    fun aSuspensionRoundTripsWithOrWithoutAnswers() {
        var suspended = BoxEngine.setSuspended(state, "fixture-phrase", true, Box.day1)
        suspended = BoxEngine.setSuspended(suspended, "fixture-verb", true, Box.day1)
        val back = StoreCodec.decode(StoreCodec.encode(StoredBox.of(suspended))).scheduling

        assertTrue(back.getValue("fixture-phrase").suspended)
        assertTrue(back.getValue("fixture-verb").suspended)
        assertEquals(1, back.getValue("fixture-verb").log.size)
    }

    /** A key this build no longer writes is read past, so an older file still opens. */
    @Test
    fun aKeyTheBuildNoLongerWritesIsIgnored() {
        val sched = StoreCodec.decode(doc(extra = ""","today":{"2026-07-01":2}""")).scheduling
        assertEquals(setOf("w1"), sched.keys)
    }

    @Test
    fun aDocumentFromAnotherSchemaIsRefused() {
        assertFailsWith<StoreFormatException> { StoreCodec.decode(doc(schemaVersion = 3)) }
    }

    @Test
    fun aCardTheBuildCannotReadRefusesTheWholeFile() {
        // a rating outside the four
        assertFailsWith<StoreFormatException> { StoreCodec.decode(doc(cards = """"w1":[100,[[50,9]]]""")) }
    }
}

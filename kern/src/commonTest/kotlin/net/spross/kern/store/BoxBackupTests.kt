package net.spross.kern.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.model.JoinStamp
import net.spross.kern.model.Rating

/** The export file: the languages worth carrying in one document, and what it refuses. */
class BoxBackupTests {

    private val state = StoreFixture.state()
    private val boxes = StoredBoxes.EMPTY.with(state)

    /** A second language with something in it — one word answered once. */
    private fun swahili(): BoxState {
        val word = Box.word(1)
        val opened = Box.state(listOf(word)).copy(joinStamp = JoinStamp("de", "sw", "fixture"))
        return Box.answered(opened, word.id, Rating.Good, Box.day1)
    }

    @Test
    fun anExportReadsBackAsTheBoxItCarried() {
        val back = BoxBackup.decode(BoxBackup.encode(boxes))
        assertEquals(state, back.boxes.getValue("uk").join(StoreFixture.cards, StoreFixture.stamp))
    }

    /** The phone it lands on re-opens the pair the progress was made in. */
    @Test
    fun anExportNamesTheKnownLanguageEachBoxWasStudiedUnder() {
        val back = BoxBackup.decode(BoxBackup.encode(boxes.with(swahili())))
        assertEquals("de", back.boxes.getValue("sw").source)
    }

    /** A file written before the store recorded it restores exactly as it always did. */
    @Test
    fun aFileNamingNoKnownLanguageRestoresAsItAlwaysDid() {
        val json = BoxBackup.encode(boxes).replace(""","source":"de"""", "")
        assertEquals(null, BoxBackup.decode(json).boxes.getValue("uk").source)
    }

    /** A language only ever opened would land as an emptiness over a real box. */
    @Test
    fun anUntouchedBoxIsNotCarried() {
        val held = StoredBoxes(boxes.boxes + ("sw" to StoredBox()))

        assertEquals(setOf("uk"), BoxBackup.decode(BoxBackup.encode(held)).boxes.keys)
    }

    /** Emptied by a reset, the box still travels: the reset is what the other copy has to hear. */
    @Test
    fun aResetBoxIsCarriedWithItsReset() {
        val reset = StoredBox.of(BoxEngine.reset(swahili(), Box.day1))

        assertEquals(reset, BoxBackup.decode(BoxBackup.encode(StoredBoxes(mapOf("sw" to reset)))).boxes["sw"])
    }

    @Test
    fun anExportOfOneLanguageCarriesOnlyThatOne() {
        val held = boxes.with(swahili())

        assertEquals(setOf("sw"), BoxBackup.decode(BoxBackup.encode(held, only = "sw")).boxes.keys)
    }

    @Test
    fun oneUnreadableBoxRefusesTheWholeFile() {
        // one box reads, the other carries a rating outside the four
        val broken = """{"boxes":{"uk":{"cards":{"w1":[100,[[50,3]]]}},""" +
            """"sw":{"cards":{"w2":[100,[[50,9]]]}}},"schemaVersion":2}"""
        assertFailsWith<StoreFormatException> { BoxBackup.decode(broken) }
    }
}

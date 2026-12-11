package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.Realization

/** Reading a conversation's answer back into the box — what survives an assistant. */
class HarvestTests {

    private fun state() = Box.state((1..3).map { Box.word(it, area = "alpha") })

    /** A card written in the words a real conversation would hand back. */
    private fun card(target: String, source: String): Card =
        Box.word(1, area = "alpha").copy(
            source = Realization(lang = "de", text = source),
            target = Realization(lang = "sw", text = target),
        )

    private fun pairs(text: String): List<BriefWord> = Harvest.read(text, state()).map { it.word }

    private fun one(text: String, state: BoxState): HarvestWord = Harvest.read(text, state).single()

    /** The fence is where the answer is; the prose around it is conversation. */
    @Test
    fun readsTheFencedBlockAndNotTheChatAroundIt() {
        val paste = """
            Nice work! Here is what you picked up. Ratiba = timetable was the hard one.

            ```spross
            mgeni = Gast
            ratiba = Fahrplan
            ```

            Sleep well — kwaheri = Tschüss!
        """.trimIndent()

        assertEquals(listOf(BriefWord("mgeni", "Gast"), BriefWord("ratiba", "Fahrplan")), pairs(paste))
    }

    /** An assistant that dropped the fence still answered the question. */
    @Test
    fun readsAnUnfencedListToo() {
        val paste = """
            Words you met:
            - mgeni = Gast
            2. `ratiba` = Fahrplan
        """.trimIndent()

        assertEquals(listOf(BriefWord("mgeni", "Gast"), BriefWord("ratiba", "Fahrplan")), pairs(paste))
    }

    /** A word the box already teaches comes home named, not dropped. */
    @Test
    fun marksWordsTheBoxAlreadyHolds() {
        val found = one("```spross\nT1 = g1\n```", state())

        assertEquals(HarvestKind.Held, found.kind)
        assertEquals("t1", found.match)
    }

    /** One letter apart is a second card teaching the same word. */
    @Test
    fun findsASpellingASlipOff() {
        val box = Box.state(listOf(card(target = "ratiba", source = "Fahrplan")))

        assertEquals(HarvestKind.Near, one("```spross\nratibu = Fahrplan\n```", box).kind)
    }

    /** A word that shares nothing with the box is what the learner asked the chat for. */
    @Test
    fun leavesAnUnrelatedWordNew() {
        val box = Box.state(listOf(card(target = "penda", source = "mögen")))

        assertEquals(HarvestKind.New, one("```spross\nkiatu = Schuh\n```", box).kind)
    }

    /** Which side is which language is the join's answer, read back off the same brief. */
    @Test
    fun landsBothHalvesInTheRightLanguages() {
        val word = Harvest.ownWord(state(), BriefWord("mgeni", "Gast"))

        assertEquals("Gast", word.texts["de"])
        assertEquals("mgeni", word.texts["sw"])
        assertTrue(OwnWords.owns(word.id))
    }
}

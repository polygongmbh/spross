package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Reading another app's word list, or a saved chat answer, into own words. */
class WordListFileTests {

    /** A box teaching sw `t1`…`t3` from de `g1`…`g3`. */
    private val box = Box.state((1..3).map { Box.word(it) })

    private fun pairs(text: String): List<BriefWord> = WordListFile.read(text, box).map { it.word }

    /** Quizlet's default export: a tab between the sides, extra columns dropped. */
    @Test
    fun readsTabSeparatedRows() {
        assertEquals(
            listOf(BriefWord("mgeni", "Gast"), BriefWord("ratiba", "Fahrplan")),
            pairs("mgeni\tGast\tlesson 2\nratiba\tFahrplan\n"),
        )
    }

    /** Anki's plain-text export: header lines skipped, HTML read as text. */
    @Test
    fun readsAnAnkiExport() {
        val anki = "#separator:tab\n#html:true\n<b>mgeni</b>\tder&nbsp;Gast<br>\n"
        assertEquals(listOf(BriefWord("mgeni", "der Gast")), pairs(anki))
    }

    /** A spreadsheet's CSV: a quoted field keeps its comma. */
    @Test
    fun readsQuotedCsv() {
        assertEquals(
            listOf(BriefWord("kwenda", "gehen, laufen"), BriefWord("mgeni", "Gast")),
            pairs("kwenda,\"gehen, laufen\"\nmgeni,Gast\n"),
        )
    }

    /** Many kept at once land queued, each under its own id. */
    @Test
    fun keepsAListInOneWrite() {
        val kept = Harvest.keep(box, listOf(BriefWord("mgeni", "Gast"), BriefWord("Mgeni", "Besuch")), Box.day1)
        assertEquals(2, kept.ownWords.map { it.id }.toSet().size)
        assertTrue(kept.queued.containsAll(kept.ownWords.map { it.id }))
    }
}

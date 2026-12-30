package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.Rating

class FeedbackTests {

    private fun box(): BoxState = Box.state(listOf(Box.word(1), Box.word(2)))

    private fun ownWord(id: String, texts: Map<String, String>) = OwnWord(
        id = OwnWords.ID_PREFIX + id,
        kind = OwnWords.DEFAULT_KIND,
        emoji = null,
        texts = texts,
    )

    /** The word as the box holds it once taken in — the engine stamps its age. */
    private fun added(state: BoxState, word: OwnWord, at: Long): Pair<BoxState, OwnWord> {
        val next = BoxEngine.addOwnWord(state, word, at)
        return next to next.ownWords.first { it.id == word.id }
    }

    /** A suggestion, a studiable own word and a filed report — one of each. */
    private fun outbox(): BoxState {
        var state = BoxEngine.addOwnWord(box(), ownWord("sonne", mapOf("de" to "Sonne")), Box.day1)
        state = BoxEngine.addOwnWord(
            state, ownWord("mwavuli", mapOf("de" to "Regenschirm", "sw" to "mwavuli")), Box.day1,
        )
        return BoxEngine.reportIssue(state, "w01", "wrong", null, Box.day1)
    }

    // Filing a report

    @Test
    fun aReportNeedsNoScheduleAndNoAnswer() {
        // why: reveal comes BEFORE the first answer, so a card reported on sight has
        // no scheduling entry at all — the report must not be dropped for it.
        val state = BoxEngine.reportIssue(box(), "w01", "wrong", null, Box.day1)
        assertNull(state.scheduling["w01"])
        assertTrue("w01" in state.reportedIssues)
    }

    /**
     * RULE: a one-tap recording report joins what the card's report already says, the same
     * recording once, and keeps the answer it rode in with.
     * WHY: it is filed mid-run without reading the report on file, and must not wipe a comment
     * the learner wrote or file one take twice.
     */
    @Test
    fun aFlaggedRecordingJoinsTheReportOnFile() {
        var state = BoxEngine.reportIssue(box(), "w01", "reads wrong", "t2", Box.day1)
        repeat(2) { state = BoxEngine.flagRecording(state, "w01", "sw", "t1", "audio/sw/t1.mp3", Box.day1) }

        val issue = state.reportedIssues.getValue("w01")
        val note = Feedback.recordingNote("sw", "t1", "audio/sw/t1.mp3")
        assertEquals(listOf("reads wrong", note), issue.comment?.split(Feedback.NOTE_SEPARATOR))
        assertEquals("t2", issue.learnerInput)
    }

    @Test
    fun filingAgainReplacesTheEarlierReport() {
        var state = BoxEngine.reportIssue(box(), "w01", "first", null, Box.day1)
        state = BoxEngine.reportIssue(state, "w01", "second", null, Box.day1)
        assertEquals("second", state.reportedIssues.getValue("w01").comment)
    }

    @Test
    fun dismissingWithdrawsTheReport() {
        val state = BoxEngine.reportIssue(box(), "w01", "wrong", null, Box.day1)
        assertTrue(BoxEngine.dismissReportedIssue(state, "w01", Box.day1).reportedIssues.isEmpty())
    }

    @Test
    fun resetKeepsWhatTheLearnerWroteAndDropsWhatTheBoxComputed() {
        var state = BoxEngine.reportIssue(box(), "w01", "wrong", null, Box.day1)
        state = BoxEngine.answer(state, "w01", Rating.Good, Box.day1)
        val fresh = BoxEngine.reset(state, Box.day1)
        assertEquals(state.reportedIssues, fresh.reportedIssues)
        assertTrue(fresh.scheduling.isEmpty())
    }

    // What goes out

    @Test
    fun theOwnWordsSplitIntoPairsAndSuggestions() {
        val state = outbox()
        assertEquals(listOf("own:sonne"), Feedback.suggestions(state).map { it.id })
        assertEquals(listOf("own:mwavuli"), Feedback.wordPairs(state).map { it.id })
    }

    @Test
    fun onlyWhatIsNewSinceTheLastExportGoesOut() {
        val (afterOld, old) = added(box(), ownWord("alt", mapOf("de" to "alt", "sw" to "kuukuu")), Box.day1)
        val (withBoth, fresh) = added(
            afterOld, ownWord("neu", mapOf("de" to "neu")), Box.plusDays(Box.day1, 2.0),
        )
        val whole = FeedbackScope.Everything
        val state = BoxEngine.markExported(withBoth, Box.plusDays(Box.day1, 1.0), whole)

        assertEquals(listOf(old, fresh), Feedback.exportedWords(state, null, whole))
        assertEquals(listOf(fresh), Feedback.exportedWords(state, state.lastExportAt, whole))
    }

    @Test
    fun theOutboxScopeLeavesTheFinishedPairsBehind() {
        val state = outbox()
        val outbox = Feedback.reportText(state, null, FeedbackScope.Outbox)
        assertTrue("Sonne" in outbox)
        assertFalse("mwavuli" in outbox)
        assertTrue("w01" in outbox)
        assertTrue("mwavuli" in Feedback.reportText(state, null, FeedbackScope.Everything))
    }

    /** A remark is about no word, so nothing but the report would carry it. */
    @Test
    fun aBareRemarkTravelsInTheReport() {
        val remark = ownWord("remark", emptyMap()).copy(comment = "the box scrolls back to the top")
        val state = BoxEngine.addOwnWord(box(), remark, Box.day1)
        assertTrue("the box scrolls back to the top" in Feedback.reportText(state, null, FeedbackScope.Outbox))
    }

    @Test
    fun aWordsCommentTravelsInTheReport() {
        val word = ownWord("mwavuli", mapOf("de" to "Regenschirm", "sw" to "mwavuli"))
            .copy(comment = "heard it as mwamvuli too")
        val state = BoxEngine.addOwnWord(box(), word, Box.day1)
        assertTrue("heard it as mwamvuli too" in Feedback.reportText(state, null, FeedbackScope.Everything))
    }

    /** It went out without the finished pairs, so "only what is new" measured from it would carry them never. */
    @Test
    fun anOutboxExportDoesNotMoveTheStamp() {
        val state = outbox()
        assertEquals(state, BoxEngine.markExported(state, Box.day1, FeedbackScope.Outbox))
    }

    // Emptying the outbox

    @Test
    fun clearingTheOutboxTakesSuggestionsNotesAndReports() {
        val remark = ownWord("remark", emptyMap()).copy(comment = "the box scrolls back to the top")
        val state = BoxEngine.addOwnWord(outbox(), remark, Box.day1)
        val cleared = BoxEngine.clearFeedback(state, Box.day1)
        assertEquals(listOf("own:mwavuli"), cleared.ownWords.map { it.id })
        assertTrue(cleared.reportedIssues.isEmpty())
        assertEquals(0, Feedback.clearableCount(cleared))
    }

    @Test
    fun clearingKeepsAStudiedWordWithItsSchedule() {
        var state = outbox()
        state = BoxEngine.answer(state, "own:mwavuli", Rating.Good, Box.day1)
        val cleared = BoxEngine.clearFeedback(state, Box.day1)

        assertEquals(state.scheduling, cleared.scheduling)
    }

    /** A pair written under another known language is still the learner's word, though this profile cannot study it. */
    @Test
    fun clearingTheOutboxNeverTakesAPairThisProfileCannotStudy() {
        val word = ownWord("mwavuli", mapOf("de" to "Regenschirm", "sw" to "mwavuli"))
        val held = BoxEngine.addOwnWord(box(), word, Box.day1)
        val state = BoxEngine.rejoin(held, emptyList(), Box.stamp.copy(source = "en"))
        assertEquals(listOf("own:mwavuli"), BoxEngine.clearFeedback(state, Box.day1).ownWords.map { it.id })
    }
}

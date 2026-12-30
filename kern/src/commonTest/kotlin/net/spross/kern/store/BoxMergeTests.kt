package net.spross.kern.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.box.OwnWord
import net.spross.kern.box.OwnWords
import net.spross.kern.model.Rating

/** Two copies of one box, each changed on its own, made one again. */
class BoxMergeTests {

    private val cards = (1..4).map { Box.word(it) }

    /** Where both copies started: two words answered, two queued. */
    private val origin: BoxState = Box.state(cards)
        .let { Box.answered(it, "w01", Rating.Good, Box.day1) }
        .let { Box.answered(it, "w02", Rating.Good, Box.day1) }
        .let { BoxEngine.queue(it, listOf("w03", "w04"), Box.day1) }

    private val day3 = Box.plusDays(Box.day1, 2.0)
    private val day4 = Box.plusDays(Box.day1, 3.0)

    /** The phone: reviews w01, brings in w03. */
    private val phone = origin
        .let { Box.answered(it, "w01", Rating.Good, day3) }
        .let { Box.answered(it, "w03", Rating.Good, day3) }

    /** The tablet, a day later and without the phone's answers: reviews w01 and w02. */
    private val tablet = origin
        .let { Box.answered(it, "w01", Rating.Again, day4) }
        .let { Box.answered(it, "w02", Rating.Good, day4) }

    private fun stored(state: BoxState) = StoredBox.of(state)

    @Test
    fun twoCopiesAnsweredApartMergeToOneBoxWhicheverWayRound() {
        assertEquals(
            BoxMerge.merge(stored(phone), stored(tablet)),
            BoxMerge.merge(stored(tablet), stored(phone)),
        )
    }

    @Test
    fun mergingTheResultAgainChangesNothing() {
        val merged = BoxMerge.merge(stored(phone), stored(tablet))
        assertEquals(merged, BoxMerge.merge(merged, stored(tablet)))
        assertEquals(merged, BoxMerge.merge(merged, merged))
    }

    /** The merged card is the card one device would hold had it given every answer itself, in date order. */
    @Test
    fun aCardAnsweredOnBothSidesIsItsAnswersReplayedInDateOrder() {
        val oneDevice = origin
            .let { Box.answered(it, "w01", Rating.Good, day3) }
            .let { Box.answered(it, "w01", Rating.Again, day4) }

        val merged = BoxMerge.merge(stored(phone), stored(tablet)).scheduling.getValue("w01")
        assertEquals(oneDevice.scheduling.getValue("w01"), merged)
    }

    /** What each copy answered is in the box, and the word one of them brought in left the queue. */
    @Test
    fun aWordBroughtInOnOneSideLeavesTheQueue() {
        val merged = BoxMerge.merge(stored(tablet), stored(phone))
        assertEquals(setOf("w01", "w02", "w03"), merged.scheduling.keys)
        assertEquals(listOf("w04"), merged.queued)
    }

    /** A word revived after it was set aside elsewhere stays revived. */
    @Test
    fun theLaterSuspensionChangeWins() {
        val setAside = BoxEngine.setSuspended(origin, "w02", true, Box.day1)
        val revived = BoxEngine.setSuspended(setAside, "w02", false, day3)

        assertFalse(BoxMerge.merge(stored(setAside), stored(revived)).scheduling.getValue("w02").suspended)
        assertFalse(BoxMerge.merge(stored(revived), stored(setAside)).scheduling.getValue("w02").suspended)
    }

    /** Both copies carry the morning's drills: the day keeps them once. */
    @Test
    fun aDrillDayKeepsTheLargerCountRatherThanTheSum() {
        val morning = BoxEngine.bookDrillAnswers(origin, 5, Box.day1, Box.TZ)
        val evening = BoxEngine.bookDrillAnswers(morning, 3, Box.day1, Box.TZ)

        val merged = BoxMerge.merge(stored(morning), stored(evening))
        assertEquals(evening.drillDays, merged.drillDays)
    }

    /** Forgotten on the phone, still answered on the tablet's older copy: forgotten either way round. */
    @Test
    fun aForgottenCardStaysForgottenButAnAnswerAfterItStands() {
        val forgotten = BoxEngine.forget(phone, "w01", day4)
        assertNull(BoxMerge.merge(stored(forgotten), stored(origin)).scheduling["w01"])
        assertNull(BoxMerge.merge(stored(origin), stored(forgotten)).scheduling["w01"])

        val answeredAfter = Box.answered(origin, "w01", Rating.Good, Box.plusDays(day4, 1.0))
        val merged = BoxMerge.merge(stored(forgotten), stored(answeredAfter)).scheduling.getValue("w01")
        assertEquals(1, merged.log.size)
    }

    @Test
    fun anOwnWordRemovedOnOneSideStaysRemoved() {
        val umbrella = OwnWord(
            id = "own:regenschirm", kind = OwnWords.DEFAULT_KIND, emoji = null,
            texts = mapOf("de" to "Regenschirm", "sw" to "mwavuli"),
        )
        val written = BoxEngine.addOwnWord(origin, umbrella, Box.day1)
        val removed = BoxEngine.removeOwnWord(written, umbrella.id, day3)

        val merged = BoxMerge.merge(stored(written), stored(removed))
        assertTrue(merged.ownWords.none { it.id == umbrella.id })
        assertFalse(umbrella.id in merged.queued)
    }

    /** The tablet resets; the phone's older copy gives up its progress, and what the phone answers afterwards stays. */
    @Test
    fun aResetBeatsOlderProgressAndKeepsWhatCameAfter() {
        val reset = BoxEngine.reset(tablet, day4)
        val later = Box.answered(phone, "w04", Rating.Good, Box.plusDays(day4, 1.0))

        val merged = BoxMerge.merge(stored(later), stored(reset))
        assertEquals(setOf("w04"), merged.scheduling.keys)
        assertEquals(emptyList(), merged.queued)
        assertEquals(merged, BoxMerge.merge(stored(reset), stored(later)))
    }

    /** Unqueued on one side stays gone both ways round; queuing it again later wins. */
    @Test
    fun anUnqueuedCardStaysOutUnlessRequeuedLater() {
        val unqueued = BoxEngine.unqueue(origin, "w04", day3)
        assertFalse("w04" in BoxMerge.merge(stored(unqueued), stored(origin)).queued)
        assertFalse("w04" in BoxMerge.merge(stored(origin), stored(unqueued)).queued)

        val requeued = BoxEngine.queue(unqueued, listOf("w04"), day4)
        assertTrue("w04" in BoxMerge.merge(stored(unqueued), stored(requeued)).queued)
        assertTrue("w04" in BoxMerge.merge(stored(requeued), stored(unqueued)).queued)
    }

    /** A dismissed or cleared report stays gone both ways round; filing it again later wins. */
    @Test
    fun aDismissedOrClearedReportStaysGoneUnlessRefiledLater() {
        val reported = BoxEngine.reportIssue(origin, "w01", "wrong", null, Box.day1)
        val dismissed = BoxEngine.dismissReportedIssue(reported, "w01", day3)
        assertTrue(BoxMerge.merge(stored(reported), stored(dismissed)).reportedIssues.isEmpty())
        assertTrue(BoxMerge.merge(stored(dismissed), stored(reported)).reportedIssues.isEmpty())

        val cleared = BoxEngine.clearFeedback(reported, day3)
        assertTrue(BoxMerge.merge(stored(reported), stored(cleared)).reportedIssues.isEmpty())
        assertTrue(BoxMerge.merge(stored(cleared), stored(reported)).reportedIssues.isEmpty())

        val refiled = BoxEngine.reportIssue(dismissed, "w01", "still wrong", null, day4)
        assertEquals("still wrong", BoxMerge.merge(stored(dismissed), stored(refiled)).reportedIssues["w01"]?.comment)
        assertEquals("still wrong", BoxMerge.merge(stored(refiled), stored(dismissed)).reportedIssues["w01"]?.comment)
    }
}

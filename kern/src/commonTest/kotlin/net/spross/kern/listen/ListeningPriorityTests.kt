package net.spross.kern.listen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.box.Box

/** Where a held word stands on the listening ladder, and how long it is given to be recalled. */
class ListeningPriorityTests {

    private fun candidate(
        arrived: Boolean,
        suspended: Boolean,
        scheduled: Boolean,
        n: Int = 1,
    ): ListeningCandidate = ListeningCandidate(
        card = Box.word(n),
        arrived = arrived,
        suspended = suspended,
        scheduled = scheduled,
        queued = false,
        queuedRank = 0,
    )

    /**
     * RULE: a suspended shaky word comes in, but only after the shaky words still in rotation.
     * WHY: the pool holds leeches precisely because they are what an hour of listening is for;
     * suspension takes a word out of the box's rotation and this is the surface that can
     * still reach it. But a word the box gave up on does not lead the ones it is still working on.
     */
    @Test
    fun aSuspendedShakyWordPlaysAfterTheShakyOnesStillInRotation() {
        val shaky = (1..5).map { candidate(arrived = false, suspended = false, scheduled = true, n = it) }
        val leech = candidate(arrived = false, suspended = true, scheduled = true, n = 6)

        val played = listeningOrder(shaky + leech, Box.day1).map { it.card.id }

        assertTrue(leech.card.id in played, "the suspended word was left out")
        assertTrue(
            played.indexOf(leech.card.id) > shaky.maxOf { played.indexOf(it.card.id) },
            "the suspended word led a shaky one: $played",
        )
    }

    /**
     * RULE: the recall gap is the long one for a word already answered, the short one for an
     * unseen word.
     * WHY: it is the only beat that teaches — a held word needs room to be remembered before
     * its meaning arrives, and an unseen word has nothing to remember, so a pause there would
     * only feel like a test the learner is failing.
     */
    @Test
    fun theRecallGapIsLongForAHeldWordAndShortForAnUnseenOne() {
        assertEquals(RECALL_GAP_HELD_MS, recallGap(candidate(arrived = false, suspended = false, scheduled = true)))
        assertEquals(RECALL_GAP_NEW_MS, recallGap(candidate(arrived = false, suspended = false, scheduled = false)))
        // Suspended is still a word the learner has answered — the gap follows the history,
        // not the box's decision about it.
        assertEquals(RECALL_GAP_HELD_MS, recallGap(candidate(arrived = true, suspended = true, scheduled = true)))
    }
}

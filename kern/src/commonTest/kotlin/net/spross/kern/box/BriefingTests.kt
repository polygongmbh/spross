package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.catalog.Fixture
import net.spross.kern.model.Card
import net.spross.kern.model.CardPhase
import net.spross.kern.model.CardScheduling

/** Which words a brief may name, and what the conversation may hand back ([Harvest]). */
class BriefingTests {

    private val catalog = Fixture.catalog()

    private fun state(cards: List<Card>): BoxState = Box.state(cards)

    private fun settled(cardId: String): CardScheduling =
        Box.sched(
            cardId,
            stability = SETTLED_STABILITY * 2,
            dueMillis = Box.plusDays(Box.day1, 30.0),
            lastReviewMillis = Box.day1,
        )

    private fun learning(cardId: String): CardScheduling =
        Box.sched(
            cardId,
            phase = CardPhase.Learning,
            stability = 1.0,
            dueMillis = Box.day1,
            lastReviewMillis = Box.day1,
        )

    private fun brief(state: BoxState): Briefing = Briefings.of(state, catalog, "Ada")

    /** What a partner is told to go gently on, versus what they may build a sentence out of. */
    @Test
    fun settledIsWhatIsKnownAndTheRestIsStillInProgress() {
        var box = state(listOf(Box.word(1), Box.word(2)))
        box = Box.inject(box, settled("w01"))
        box = Box.inject(box, learning("w02"))

        val brief = brief(box)
        assertEquals(listOf("t1"), brief.settled.flatMap { it.words })
        assertEquals(listOf("t2"), brief.allGrowing.map { it.target })
    }

    /** The box's most personal content stays on the device, on every list. */
    @Test
    fun ownWordsLeaveTheDeviceNowhere() {
        val own = (1..3).map { Box.word(it, area = OwnWords.AREA) }
        var box = BoxEngine.queue(state(own), listOf("w03"), Box.day1)
        box = Box.inject(box, settled("w01"))
        box = Box.inject(box, learning("w02"))

        val brief = brief(box)
        assertEquals(emptyList(), brief.settled.flatMap { it.words })
        assertEquals(emptyList(), brief.allGrowing.map { it.target })
        assertEquals(emptyList(), brief.queued.map { it.target })
    }

    /** The loop closes: the fence the brief prints is one [Harvest] reads back. */
    @Test
    fun theHarvestFenceRoundTrips() {
        val started = Box.inject(state(listOf(Box.word(1), Box.word(2))), learning("w01"))
        val box = BoxEngine.queue(started, listOf("w02"), Box.day1)
        val brief = brief(box)
        val example = brief.queued.first()

        val read = Harvest.read(brief.text, box)
        assertTrue(read.any { it.word == example }, "no $example in ${read.map { it.word }}")
    }
}

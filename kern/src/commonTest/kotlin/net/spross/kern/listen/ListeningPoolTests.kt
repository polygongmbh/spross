package net.spross.kern.listen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState
import net.spross.kern.catalog.AudioFixture
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.Fixture
import net.spross.kern.catalog.MapCatalogSource
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Realization

/**
 * Which of the learner's words a listening run may say: the sayable join short of the settled words.
 * Most cases run with both voices installed;
 * the Swahili shape — recordings but no synthesizer — runs over the shipped audio fixtures.
 */
class ListeningPoolTests {

    private val catalog: Catalog = Catalog.load(MapCatalogSource(Fixture.files + AudioFixture.files))

    private fun report(
        box: BoxState,
        hasTargetVoice: Boolean,
        hasSourceVoice: Boolean,
        seed: Long = Box.day1,
    ): ListeningPool.Report =
        ListeningPool.report(catalog, box, "de", "sw", hasTargetVoice, hasSourceVoice, seed)

    private fun spoken(box: BoxState): ListeningPool.Report = report(box, true, true)

    private fun ids(report: ListeningPool.Report): List<String> = report.candidates.map { it.card.id }

    private fun id(n: Int): String = "w" + n.toString().padStart(2, '0')

    /** A box whose first [scheduled] words carry a schedule, out of [total] joined. */
    private fun box(total: Int, scheduled: Int): BoxState {
        var state = Box.state((1..total).map { Box.word(it) })
        for (n in 1..scheduled) {
            state = Box.inject(
                state,
                Box.sched("w" + n.toString().padStart(2, '0'), dueMillis = Box.day1, lastReviewMillis = Box.day1),
            )
        }
        return state
    }

    /**
     * RULE: a suspended card is in the pool.
     * WHY: a suspended word is exactly the kind `Inventory.active` drops — and those are
     * the words the hour is for.
     * Suspension takes a word out of the box's queue; it never said stop meeting the word.
     */
    @Test
    fun aSuspendedLeechIsStillInThePool() {
        var state = box(total = 20, scheduled = 20)
        state = Box.inject(
            state,
            Box.sched("w03", dueMillis = Box.day1, lastReviewMillis = Box.day1, suspended = true),
        )

        val leech = spoken(state).candidates.single { it.card.id == "w03" }

        assertTrue(leech.suspended)
    }

    /**
     * RULE: a candidate needs audio on the target side AND the source side.
     * WHY: a turn plays the word, then its meaning, then the word again. One of those beats
     * arriving as silence teaches nothing, so half-sayable is not sayable.
     */
    @Test
    fun bothHalvesOfATurnMustBeAudible() {
        // The shipped audio fixture: de has "Tür"/"kochen", sw has "mlango". Nothing else can
        // be said on a device with neither voice.
        val cards = listOf(
            recorded(1, source = "Tür", target = "mlango"),
            recorded(2, source = "kochen", target = "mlango"),
            recorded(3, source = "unaufsagbar", target = "mlango"),
            recorded(4, source = "Tür", target = "haisemeki"),
        )
        var state = Box.state(cards)
        for (card in cards) {
            state = Box.inject(state, Box.sched(card.id, dueMillis = Box.day1, lastReviewMillis = Box.day1))
        }

        // By SET: which words survive is this rule's business, where each lands is the deal's.
        assertEquals(setOf("r1", "r2"), ids(report(state, false, hasSourceVoice = false)).toSet())
        // A voice on one side alone is not enough — the other beat is still silent.
        assertEquals(setOf("r1", "r2", "r4"), ids(report(state, true, hasSourceVoice = false)).toSet())
    }

    /**
     * RULE: the pool is the sayable join short of the settled words — every scheduled word still
     * growing AND every unseen one, thin box or settled box alike.
     * WHY: this is the endless mode. A learner a few words in hears a stream of new words
     * rather than lapping the handful they hold, and a learner with a full vocabulary hears
     * their own words in it — the deal does the steering.
     */
    @Test
    fun thePoolIsTheSayableJoinShortOfTheSettledWords() {
        val thin = spoken(box(total = 30, scheduled = 3)).candidates.distinct()
        assertEquals((1..30).map(::id).toSet(), thin.map { it.card.id }.toSet())
        assertEquals(3, thin.count { it.scheduled })
    }

    /**
     * RULE: a settled word is not in the pool.
     * WHY: it is what the box already calls done (`Statistics.hasSettled`), and an hour of
     * listening is for what is not. Left in, a well-used box — where the settled words outnumber
     * everything else — would spend its evening on the words it trusts most.
     */
    @Test
    fun aSettledWordIsNotInThePool() {
        var state = box(total = 20, scheduled = 0)
        state = Box.inject(state, Box.sched("w01", stability = 18.0, dueMillis = Box.day1, lastReviewMillis = Box.day1))
        state = Box.inject(state, Box.sched("w02", stability = 40.0, dueMillis = Box.day1, lastReviewMillis = Box.day1))

        val played = ids(spoken(state))

        assertTrue("w01" in played, "a growing word is still heard")
        assertFalse("w02" in played, "a settled word was dealt")
    }

    /**
     * RULE: a locked phrase is never in the pool.
     * WHY: the pool reuses `Growth.isIntroducible`, so a phrase waits for its components
     * here exactly as it waits everywhere else — hearing it before they have landed is the
     * wall of unparsed sound the unlock gate exists to prevent.
     */
    @Test
    fun aLockedPhraseIsNotInThePool() {
        val cards = (1..3).map { Box.word(it) } + Box.phrase("p01", components = listOf("w01", "w02"))
        var state = Box.state(cards)
        state = Box.inject(state, Box.sched("w01", dueMillis = Box.day1, lastReviewMillis = Box.day1))

        assertFalse("p01" in ids(spoken(state)))
    }

    /**
     * RULE: queued words are the first new words heard, ahead of the other new ones.
     * WHY: queuing is the learner saying *these words next*; the study round honors it and the
     * widget honors it, so the mode with the least friction cannot be the one that ignores it.
     */
    @Test
    fun queuedWordsAreTheFirstNewWordsHeard() {
        val queued = listOf("w50", "w60", "w70")
        val state = box(total = 100, scheduled = 10).copy(queued = queued)

        val firstNew = spoken(state).candidates.filter { !it.scheduled }.take(queued.size)

        assertEquals(queued.toSet(), firstNew.map { it.card.id }.toSet())
    }

    /** The turns between one hearing of [wordId] and the next, over the whole deal. */
    private fun returnGaps(played: List<String>, wordId: String): List<Int> =
        played.withIndex().filter { it.value == wordId }.map { it.index }.zipWithNext { a, b -> b - a }

    /**
     * RULE: no word is said again within `LISTENING_RETURN_FLOOR_TURNS` turns.
     * WHY: a lane of one or two words would otherwise be every other turn all evening; the
     * turns it cannot fill go to the next lane instead, which is the new words here.
     */
    @Test
    fun noWordComesBackInsideTheFloor() {
        var state = box(total = 100, scheduled = 0)
        state = Box.inject(state, Box.sched("w01", stability = 0.0, dueMillis = Box.day1, lastReviewMillis = Box.day1))
        state = Box.inject(state, Box.sched("w02", stability = 0.0, dueMillis = Box.day1, lastReviewMillis = Box.day1))

        val played = ids(spoken(state))

        for (wordId in listOf("w01", "w02")) {
            val gaps = returnGaps(played, wordId)
            assertTrue(gaps.size > 1, "$wordId never came back")
            assertTrue(gaps.all { it >= LISTENING_RETURN_FLOOR_TURNS }, "$wordId echoed: $gaps")
        }
    }

    /** A card whose two forms are ones the shipped audio fixture really has recordings for. */
    private fun recorded(n: Int, source: String, target: String): Card = Card(
        id = "r$n",
        kind = CardKind.Noun,
        area = "area1",
        emoji = null,
        seedIndex = n,
        components = emptyList(),
        source = Realization(lang = "de", text = source),
        target = Realization(lang = "sw", text = target),
    )
}

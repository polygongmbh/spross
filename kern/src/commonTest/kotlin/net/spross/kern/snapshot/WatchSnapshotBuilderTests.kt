package net.spross.kern.snapshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import net.spross.kern.box.Box
import net.spross.kern.model.CardPhase

class WatchSnapshotBuilderTests {

    // fnv1a64("wf") is EVEN: recognize at count 0 and odd counts ≥ 3; produce at 1 and even.
    private val fem = Snap.card(
        "wf", 1, emoji = "👩", sourceText = "Kellner", targetText = "Kellnerin",
        teaches = listOf("Serviererin"), accepts = listOf("Bedienung"),
        article = "die",
    )

    @Test
    fun snapshotNamesTheLanguagePairItIsWrittenFor() {
        assertEquals("de-sw", WatchSnapshotBuilder.doc(Snap.state(listOf(fem)), Box.day1).pair)
    }

    @Test
    fun capNeverEvictsDueCardsForNonDueOnes() {
        val cap = WatchSnapshotBuilder.ENTRY_CAP
        val cards = (1..cap + 5).map { Box.word(it) }
        var state = Snap.state(cards)
        for (n in 1..3) { // non-due learning cards — weaker, must not crowd due out
            state = Box.inject(
                state,
                Box.sched(
                    cards[n - 1].id, phase = CardPhase.Learning, stability = 0.5,
                    dueMillis = Box.plusSeconds(Box.day1, 600), lastReviewMillis = Box.day1,
                ),
            )
        }
        for (n in 4..cap + 5) { // cap + 2 due review cards
            state = Box.inject(
                state,
                Box.sched(cards[n - 1].id, stability = n.toDouble(), dueMillis = Box.day1, lastReviewMillis = Box.day1),
            )
        }
        val doc = WatchSnapshotBuilder.doc(state, Box.day1)

        assertEquals(cap, doc.entries.size)
        // Every slot goes to a due card (weakest first); none to w01–w03.
        assertTrue(doc.entries.none { it.cardId in setOf(cards[0].id, cards[1].id, cards[2].id) })
    }

    @Test
    fun suspendedAndNonJoiningCardsAreExcluded() {
        var state = Snap.state(listOf(fem))
        state = Box.inject(
            state,
            Box.sched("wf", suspended = true, dueMillis = Box.day1, lastReviewMillis = Box.day1),
        )
        state = Box.inject(state, Box.sched("zz", dueMillis = Box.day1, lastReviewMillis = Box.day1))
        assertTrue(WatchSnapshotBuilder.doc(state, Box.day1).entries.isEmpty())
    }

    // The watch shuffles what it is given, so a distractor read on the
    // CANDIDATE's role instead of the entry's would put source meanings and
    // target words in the same question.
    @Test
    fun distractorsSitOnTheEntrysOwnOptionSide() {
        val cards = (1..6).map { Snap.card("w0$it", it, sourceText = "de-$it", targetText = "sw-$it") }
        var state = Snap.state(cards)
        for ((index, card) in cards.withIndex()) {
            state = Box.inject(
                state,
                Box.sched(
                    card.id, stability = (index + 1).toDouble(),
                    dueMillis = Box.day1, lastReviewMillis = Box.day1,
                    // Alternating log counts → a mix of produce and recognize entries.
                    logCount = index,
                ),
            )
        }
        val entries = WatchSnapshotBuilder.doc(state, Box.day1).entries
        assertTrue(entries.any { it.nextRole == "produce" } && entries.any { it.nextRole == "recognize" })

        for (entry in entries) {
            val prefix = if (entry.nextRole == "recognize") "de-" else "sw-"
            assertTrue(
                entry.distractors.isNotEmpty() && entry.distractors.all { it.startsWith(prefix) },
                "${entry.nextRole} entry ${entry.cardId} got ${entry.distractors}",
            )
            assertFalse(entry.distractors.contains(if (prefix == "de-") entry.sourceText else entry.targetText))
        }
    }

    // A merged target word means what BOTH its concepts mean, so the other one is a right
    // answer — as a tile it would mark the learner wrong for knowing the word.
    @Test
    fun aMergedWordsOtherMeaningIsNeverOfferedAsTheWrongTile() {
        val bird = Snap.card("bird", 0, targetText = "ndege")
        val plane = Snap.card("plane", 1, targetText = "ndege")
        val filler = (2..6).map { Snap.card("f$it", it, targetText = "t-f$it") }
        var state = Snap.state(listOf(bird, plane) + filler)
        for ((index, card) in (listOf(bird, plane) + filler).withIndex()) {
            state = Box.inject(
                state,
                Box.sched(
                    card.id, stability = (index + 1).toDouble(),
                    dueMillis = Box.day1, lastReviewMillis = Box.day1,
                    // Even counts recognize, so both halves of the merge are asked that way.
                    logCount = 0,
                ),
            )
        }
        val entries = WatchSnapshotBuilder.doc(state, Box.day1).entries
            .filter { it.cardId == "bird" || it.cardId == "plane" }
        assertEquals(2, entries.size)
        for (entry in entries) {
            assertEquals("recognize", entry.nextRole)
            assertTrue(entry.distractors.isNotEmpty(), "${entry.cardId} kept no tiles at all")
            assertFalse(
                entry.distractors.any { it == "s-bird" || it == "s-plane" },
                "${entry.cardId} was offered the merge's other meaning: ${entry.distractors}",
            )
        }
    }

    @Test
    fun aMeaningTwoConceptsShareNeverOffersTheOthersWordAsWrong() {
        val go = Snap.card("go", 0, sourceText = "gehen", targetText = "kwenda")
        val walk = Snap.card("walk", 1, sourceText = "gehen", targetText = "kutembea")
        val filler = (2..6).map { Snap.card("f$it", it, targetText = "t-f$it") }
        var state = Snap.state(listOf(go, walk) + filler)
        for ((index, card) in (listOf(go, walk) + filler).withIndex()) {
            state = Box.inject(
                state,
                Box.sched(
                    card.id, stability = (index + 1).toDouble(),
                    dueMillis = Box.day1, lastReviewMillis = Box.day1,
                    // The second review always produces.
                    logCount = 1,
                ),
            )
        }
        val entries = WatchSnapshotBuilder.doc(state, Box.day1).entries
            .filter { it.cardId == "go" || it.cardId == "walk" }
        assertEquals(2, entries.size)
        for (entry in entries) {
            assertEquals("produce", entry.nextRole)
            assertTrue(entry.distractors.isNotEmpty(), "${entry.cardId} kept no tiles at all")
            assertFalse(
                entry.distractors.any { it == "kwenda" || it == "kutembea" },
                "${entry.cardId} was offered the other word for its meaning: ${entry.distractors}",
            )
        }
    }

    // why: the JSON flavor omits defaults, so an empty shortlist drops out of
    // the wire (the watch reads it as absent) but a real one must be there.
    @Test
    fun distractorsReachTheWire() {
        var state = Snap.state(listOf(Snap.card("w01", 1), Snap.card("w02", 2)))
        for (id in listOf("w01", "w02")) {
            state = Box.inject(state, Box.sched(id, dueMillis = Box.day1, lastReviewMillis = Box.day1))
        }
        assertTrue(WatchSnapshotBuilder.build(state, Box.day1).contains("\"distractors\":["))
    }
}

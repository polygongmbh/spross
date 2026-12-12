package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import net.spross.kern.model.JoinStamp
import net.spross.kern.model.Rating

class OwnWordsTests {

    private val umbrella = OwnWord(
        id = "own:regenschirm",
        kind = OwnWords.DEFAULT_KIND,
        emoji = "☂️",
        texts = mapOf("de" to "Regenschirm", "sw" to "mwavuli"),
    )

    /** de → sw, matching [Box.stamp]. */
    private fun box(): BoxState = Box.state(listOf(Box.word(1), Box.word(2)))

    // Taking a word in

    @Test
    fun anAddedWordJoinsAsAQueuedCardInItsOwnArea() {
        val state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        val card = state.cards.getValue(umbrella.id)
        assertEquals(OwnWords.AREA, card.area)
        assertEquals("mwavuli", card.target.text)
        assertEquals(listOf(umbrella.id), state.queued)
    }

    // Coverage — the catalog's rule, applied to the learner's own words

    @Test
    fun aWordTheProfileCannotJoinIsKeptButNotStudied() {
        val halfWritten = umbrella.copy(texts = mapOf("de" to "Regenschirm"))
        val state = BoxEngine.addOwnWord(box(), halfWritten, Box.day1)
        assertNull(state.cards[halfWritten.id])
        assertTrue(state.queued.isEmpty())
        // why: not studiable is not the same as lost — the sw side can still be written.
        assertEquals(listOf(halfWritten.id), state.ownWords.map { it.id })
    }

    @Test
    fun aSourceSwitchDropsAnUncoveredWordAndRevivesItOnTheWayBack() {
        val state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        val english = JoinStamp("en", "sw", "fixture")
        val switched = BoxEngine.rejoin(state, emptyList(), english)
        assertNull(switched.cards[umbrella.id])

        val back = BoxEngine.rejoin(switched, emptyList(), Box.stamp)
        assertEquals("mwavuli", back.cards.getValue(umbrella.id).target.text)
    }

    // Taking a word back out

    @Test
    fun removingAWordTakesItsCardScheduleAndQueuePlaceWithIt() {
        var state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        state = Box.answered(state, umbrella.id, Rating.Good, Box.day1)
        assertTrue(state.scheduling.containsKey(umbrella.id))

        val removed = BoxEngine.removeOwnWord(state, umbrella.id, Box.day1)
        assertNull(removed.cards[umbrella.id])
        assertNull(removed.scheduling[umbrella.id])
        assertTrue(removed.ownWords.isEmpty())
        assertTrue(umbrella.id !in removed.queued)
    }

    // A fresh start is about progress, never about content

    @Test
    fun resetClearsTheProgressAndKeepsTheWords() {
        var state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        state = Box.answered(state, umbrella.id, Rating.Good, Box.day1)

        val fresh = BoxEngine.reset(state, Box.day1)
        assertTrue(fresh.scheduling.isEmpty())
        assertTrue(fresh.queued.isEmpty())
        assertEquals(listOf(umbrella.id), fresh.ownWords.map { it.id })
        assertEquals("mwavuli", fresh.cards.getValue(umbrella.id).target.text)
    }

    // Minting ids

    @Test
    fun aMintedIdCarriesNoSeparatorAnIdMayNotHold() {
        val id = OwnWords.mint("Guten Tag / Hallo | Servus", emptySet())
        assertTrue('|' !in id && '/' !in id, id)
        assertTrue(OwnWords.owns(id), id)
    }

    @Test
    fun aMintedIdIsNeverOneAlreadyTaken() {
        val taken = setOf("own:regenschirm", "own:regenschirm-2")
        val id = OwnWords.mint("Regenschirm", taken)
        assertTrue(id !in taken && OwnWords.owns(id), id)
    }

    // Writing a word's text

    @Test
    fun aSlashJoinedAlternativeIsAcceptedBesideTheFirstForm() {
        val word = OwnWords.write(
            id = "own:gari-yangu",
            kind = OwnWords.DEFAULT_KIND,
            emoji = null,
            texts = mapOf("de" to "mein Auto", "sw" to "gari yangu / gari langu"),
            comment = null,
        )
        assertEquals("gari yangu / gari langu", word.texts.getValue("sw"), "stored whole")
        val card = OwnWords.cards(listOf(word), source = "de", target = "sw").single()
        assertEquals("gari yangu", card.target.text)
        assertEquals(listOf("gari langu"), card.target.accepts)
    }

    // Rewriting a word without losing the progress made on it

    @Test
    fun editingAWordKeepsItsScheduleAndItsPlaceInTheQueue() {
        var state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        state = Box.answered(state, umbrella.id, Rating.Good, Box.day1)
        val before = state.scheduling.getValue(umbrella.id)

        val fixed = umbrella.copy(texts = mapOf("de" to "Regenschirm", "sw" to "mwamvuli"))
        val edited = BoxEngine.updateOwnWord(state, fixed)

        assertEquals(before, edited.scheduling.getValue(umbrella.id))
        assertEquals("mwamvuli", edited.cards.getValue(umbrella.id).target.text)
        assertEquals(1, edited.ownWords.size)
    }

    @Test
    fun fillingInTheMissingHalfTurnsASuggestionIntoAQueuedCard() {
        val half = umbrella.copy(texts = mapOf("de" to "Regenschirm"))
        val state = BoxEngine.addOwnWord(box(), half, Box.day1)
        assertNull(state.cards[half.id])

        val completed = BoxEngine.updateOwnWord(state, umbrella)
        assertEquals("mwavuli", completed.cards.getValue(umbrella.id).target.text)
        assertEquals(listOf(umbrella.id), completed.queued)
    }

    @Test
    fun emptyingAHalfTurnsTheCardBackIntoASuggestionAndParksItsSchedule() {
        var state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        state = Box.answered(state, umbrella.id, Rating.Good, Box.day1)

        val half = BoxEngine.updateOwnWord(state, umbrella.copy(texts = mapOf("de" to "Regenschirm")))
        assertNull(half.cards[umbrella.id])
        // why: inert, not lost — writing the sw side back brings the schedule with it.
        assertTrue(umbrella.id in half.scheduling)
    }

    // Forgetting one card's progress

    @Test
    fun forgettingDropsTheScheduleAndKeepsTheCard() {
        var state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        state = Box.answered(state, umbrella.id, Rating.Good, Box.day1)

        val forgotten = BoxEngine.forget(state, umbrella.id, Box.day1)
        assertNull(forgotten.scheduling[umbrella.id])
        assertEquals("mwavuli", forgotten.cards.getValue(umbrella.id).target.text)
        assertEquals(1, forgotten.ownWords.size)
    }

    // Suspending a word the box has never asked

    @Test
    fun aNeverAskedWordCanBeSetAsideAndIsNotActive() {
        val state = BoxEngine.setSuspended(box(), "w01", true, Box.day1)
        assertEquals(CardRowState.Suspended, BoxBrowser.cardRowState(state, "w01", queueOffered = true))
        assertTrue(Inventory.active(state).none { it.cardId == "w01" })
    }

    @Test
    fun wakingOneThatWasNeverAnsweredGivesItBackToGrowth() {
        // why: growth only ever reaches a card with NO schedule, so clearing the flag
        // and leaving the husk would make waking a word the one way to lose it.
        val suspended = BoxEngine.setSuspended(box(), "w01", true, Box.day1)
        val woken = BoxEngine.setSuspended(suspended, "w01", false, Box.day1)
        assertNull(woken.scheduling["w01"])
        assertEquals(box(), woken.copy(suspensionChangedAt = emptyMap()))
    }

    @Test
    fun wakingOneThatWasAnsweredKeepsItsSchedule() {
        var state = Box.answered(box(), "w01", Rating.Good, Box.day1)
        state = BoxEngine.setSuspended(state, "w01", true, Box.day1)
        val woken = BoxEngine.setSuspended(state, "w01", false, Box.day1)
        assertFalse(woken.scheduling.getValue("w01").suspended)
        assertEquals(1, woken.scheduling.getValue("w01").reviewCount)
    }

    // Moving one onto the catalog word that caught up with it

    /** The word written by hand, answered [answers] times, beside a catalog word. */
    private fun written(answers: Int): BoxState {
        var state = BoxEngine.addOwnWord(box(), umbrella, Box.day1)
        repeat(answers) { state = Box.answered(state, umbrella.id, Rating.Good, Box.plusDays(Box.day1, it + 1.0)) }
        return state
    }

    @Test
    fun mergingMovesTheWordsProgressOntoTheCatalogCardAndTakesTheWordOut() {
        val merged = BoxEngine.mergeOwnWord(written(answers = 2), umbrella.id, "w01", Box.day1)
        assertEquals(2, merged.scheduling.getValue("w01").reviewCount)
        assertEquals("w01", merged.scheduling.getValue("w01").cardId)
        assertNull(merged.scheduling[umbrella.id])
        assertTrue(merged.ownWords.isEmpty())
        assertNull(merged.cards[umbrella.id])
    }

    /**
     * Two records of learning ONE word. Folding them together would read as twice the
     * exposure the word has had and overshoot its stability, so the longer one stands whole.
     */
    @Test
    fun theLongerHistoryWinsWhicheverSideItIsOn() {
        var state = written(answers = 3)
        state = Box.answered(state, "w01", Rating.Good, Box.day1)
        assertEquals(3, BoxEngine.mergeOwnWord(state, umbrella.id, "w01", Box.day1).scheduling.getValue("w01").reviewCount)

        var other = written(answers = 1)
        repeat(4) { other = Box.answered(other, "w01", Rating.Good, Box.plusDays(Box.day1, it + 1.0)) }
        assertEquals(4, BoxEngine.mergeOwnWord(other, umbrella.id, "w01", Box.day1).scheduling.getValue("w01").reviewCount)
    }

    /** Merging a suggestion is the catalog answering what it was written for. */
    @Test
    fun mergingASuggestionQueuesTheCatalogWordInItsPlace() {
        val half = OwnWord(id = "own:sonne", kind = OwnWords.DEFAULT_KIND, emoji = null,
                           texts = mapOf("de" to "Sonne"))
        val state = BoxEngine.addOwnWord(box(), half, Box.day1)
        val merged = BoxEngine.mergeOwnWord(state, half.id, "w01", Box.day1)
        assertEquals(listOf("w01"), merged.queued)
        assertTrue(merged.ownWords.isEmpty())
    }
}

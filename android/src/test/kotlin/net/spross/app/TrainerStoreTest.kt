package net.spross.app

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.trainer.DrillBookings
import net.spross.kern.trainer.NumbersExercise
import net.spross.kern.trainer.NumbersMode

/**
 * What the drill store owes: a booking only ever climbs, and what one store wrote the next
 * one reads back — which is the whole of "a Sprosse survives a relaunch" from the store's side.
 */
class TrainerStoreTest {

    private val language = "es"

    /** A lower booking never overwrites a higher one. */
    @Test
    fun aBookedFigureOnlyEverClimbs() {
        val store = TrainerStore(FakePrefs())
        store.bookRecord("numbers.es", 7)
        store.bookRecord("numbers.es", 4)
        assertEquals(7, store.record("numbers.es"))
    }

    /** A Sprosse answered out stays answered out: the mask grows, never shrinks or resets. */
    @Test
    fun theAnsweredOutSprossenAccumulateAcrossRuns() {
        val store = TrainerStore(FakePrefs())
        store.bookCleared("countries.de-sw", setOf(1, 2))
        store.bookCleared("countries.de-sw", setOf(3))
        store.bookCleared("countries.de-sw", emptySet())
        assertEquals(setOf(1, 2, 3), store.cleared("countries.de-sw"))
    }

    /** A closed run's bookings reach the ladder of the next launch. */
    @Test
    fun aSecondStoreReadsWhatTheFirstBooked() {
        val file = mutableMapOf<String, Any?>()
        val numbers = NumbersMode.progressKey(NumbersExercise.Counting, language)
        TrainerStore(FakePrefs(file)).book(progress(mapOf(numbers to 6)), nowEpochMillis = 0)
        val relaunched = TrainerStore(FakePrefs(file))
        assertEquals(6, relaunched.ladder(language)[NumbersExercise.Counting])
    }

    private fun progress(sprossen: Map<String, Int>) =
        DrillBookings(sprossen, emptyMap(), emptyMap(), emptyMap(), lastRun = null, dayAnswers = 0)
}

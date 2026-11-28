package net.spross.app

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.trainer.DrillBookings
import net.spross.kern.trainer.NumbersExercise
import net.spross.kern.trainer.NumbersMode

/**
 * What the drill store owes: an unrun drill stands at zero, a booking only ever climbs,
 * and what one store wrote the next one reads back — which is the whole of "a Sprosse
 * survives a relaunch" from the store's side, the file itself being the framework's.
 *
 * Most key spellings are kern's ([NumbersMode.progressKey]) and tested there; these read
 * back through the same call that wrote, never through a string of their own. The scrambles
 * are the exception — kern spells no identity for them, so the string itself is the contract
 * with the iOS twin and is asserted whole.
 */
class TrainerStoreTest {

    private val language = "es"

    @Test
    fun anUnrunDrillStandsAtZero() {
        val store = TrainerStore(FakePrefs())
        assertEquals(0, store.record("numbers.es"))
        assertEquals(0, store.best("numbers.es"))
        assertEquals(
            NumbersExercise.entries.associateWith { 0 },
            store.ladder(language),
        )
    }

    /** A lower booking never overwrites a higher one, whichever figure it books. */
    @Test
    fun aBookedFigureOnlyEverClimbs() {
        val store = TrainerStore(FakePrefs())
        store.bookRecord("numbers.es", 7)
        store.bookRecord("numbers.es", 4)
        store.bookSprosse("numbers.es", 3)
        store.bookSprosse("numbers.es", 2)
        store.bookAnswers("numbers.es", 30)
        store.bookAnswers("numbers.es", 12)
        assertEquals(7, store.record("numbers.es"))
        assertEquals(3, store.best("numbers.es"))
        assertEquals(30, store.answers("numbers.es"))

        store.bookRecord("numbers.es", 9)
        assertEquals(9, store.record("numbers.es"))
    }

    @Test
    fun aRecordASprosseAndAnAnswerCountAreFiledApart() {
        val store = TrainerStore(FakePrefs())
        store.bookRecord("numbers.es", 12)
        assertEquals(0, store.best("numbers.es"))
        assertEquals(0, store.answers("numbers.es"))
        store.bookSprosse("numbers.es", 2)
        store.bookAnswers("numbers.es", 30)
        assertEquals(12, store.record("numbers.es"))
        assertEquals(2, store.best("numbers.es"))
    }

    /** A Sprosse answered out stays answered out: the mask grows, never shrinks or resets. */
    @Test
    fun theAnsweredOutSprossenAccumulateAcrossRuns() {
        val store = TrainerStore(FakePrefs())
        assertEquals(emptySet(), store.cleared("countries.de-sw"))
        store.bookCleared("countries.de-sw", setOf(1, 2))
        store.bookCleared("countries.de-sw", setOf(3))
        store.bookCleared("countries.de-sw", emptySet())
        assertEquals(setOf(1, 2, 3), store.cleared("countries.de-sw"))
    }

    /**
     * One mask per learned language and no direction to split it by — neither scramble asks a
     * different question round the other way, so no key of theirs wears [NumbersMode.REVERSED_SUFFIX].
     */
    @Test
    fun eachScrambleFilesOneMaskPerLearnedLanguage() {
        assertEquals("wordscramble.es", TrainerStore.wordScrambleKey(language))
        assertEquals("sentencescramble.es", TrainerStore.sentenceScrambleKey(language))

        val store = TrainerStore(FakePrefs())
        store.bookCleared(TrainerStore.wordScrambleKey(language), setOf(1, 2))
        assertEquals(setOf(1, 2), store.cleared(TrainerStore.wordScrambleKey(language)))
        assertEquals(emptySet(), store.cleared(TrainerStore.sentenceScrambleKey(language)))
    }

    /** One read hands the page everything, each direction's mask under its own key. */
    @Test
    fun aTypedDrillsStandingReadsBothDirections() {
        val store = TrainerStore(FakePrefs())
        store.bookSprosse("dates.de-en", 4)
        store.bookRecord("dates.de-en", 9)
        store.bookAnswers("dates.de-en", 21)
        store.bookCleared(NumbersMode.clearedKey("dates.de-en", reverse = false), setOf(1, 2))
        store.bookCleared(NumbersMode.clearedKey("dates.de-en", reverse = true), setOf(1))
        val standing = store.typedStanding("dates.de-en")
        assertEquals(4, standing.bestSprosse)
        assertEquals(9, standing.record)
        assertEquals(21, standing.answers)
        assertEquals(setOf(1, 2), standing.cleared(reverse = false))
        assertEquals(setOf(1), standing.cleared(reverse = true))
    }

    /** A closed run's bookings reach the ladder of the next launch, under the exercise it climbed alone. */
    @Test
    fun aSecondStoreReadsWhatTheFirstBooked() {
        val file = mutableMapOf<String, Any?>()
        val numbers = NumbersMode.progressKey(NumbersExercise.Counting, language)
        TrainerStore(FakePrefs(file)).book(progress(mapOf(numbers to 6)), nowEpochMillis = 0)
        val relaunched = TrainerStore(FakePrefs(file))
        assertEquals(6, relaunched.ladder(language)[NumbersExercise.Counting])
        assertEquals(6, relaunched.standing(language)[numbers])
        assertEquals(0, relaunched.ladder(language)[NumbersExercise.Clock])
    }

    private fun progress(sprossen: Map<String, Int>) =
        DrillBookings(sprossen, emptyMap(), emptyMap(), emptyMap(), lastRun = null, dayAnswers = 0)
}

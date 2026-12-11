package net.spross.kern.trainer

import kotlin.random.Random
import net.spross.kern.catalog.DatePattern
import net.spross.kern.catalog.DatePatterns
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The ladder and the task shapes, on [DateDrillFixture]'s hand-built pairs: the full
 * en→de ladder and the year-less de→uk one. The run that steps through them is
 * [DateDrillRunTest]'s.
 */
class DateDrillTests {

    private val german = DateDrillFixture.germanContent
    private val ukrainian = DateDrillFixture.ukrainianContent

    /** The ladder above the warm-up: everything a Sprosse still carries once it is left behind. */
    private val written = DateTaskKind.entries.drop(1)

    // MARK: - The ladder

    /**
     * The year Sprosse exists only where the answer side reads a year; the full date is the
     * one Sprosse with no way round, so a reversed ladder is exactly one shorter.
     */
    @Test
    fun aYearLessPairAndAReversedRunAreEachOneSprosseShorter() {
        val full = DateDrill.maxSprosse(german, reverse = false)
        assertEquals(full - 1, DateDrill.maxSprosse(ukrainian, reverse = false), "year-less")
        assertEquals(full - 1, DateDrill.maxSprosse(german, reverse = true), "reversed")
    }

    /** A Sprosse carries what it introduces and everything below it, all but the warm-up. */
    @Test
    fun eachSprosseAddsItsKindToTheOnesBelow() {
        assertEquals(listOf(DateTaskKind.NameChoice), DateDrill.kinds(german, 1, reverse = false))
        for ((index, kind) in written.withIndex()) {
            val kinds = DateDrill.kinds(german, index + 2, reverse = false)
            assertEquals(written.take(index + 1), kinds, "a written Sprosse carries no tiles")
            assertEquals(kind, kinds.last(), "the Sprosse introduces its own kind")
        }
    }

    /** The NUMBER climbs past the short ladder's last named Sprosse, and asks the top Sprosse's questions up there. */
    @Test
    fun aSprossePastTheTopAsksTheTopSprossesQuestions() {
        assertEquals(DateDrill.kinds(ukrainian, 5, reverse = false), DateDrill.kinds(ukrainian, 7, reverse = false))
    }

    // MARK: - Task shapes

    /** Reverse is a direction, not another ladder: the same names, asked the other way. */
    @Test
    fun aBareNameTaskCarriesEveryAcceptedFormEitherWayRound() {
        val saturday = DateDrillTasks.pool(german, DateTaskKind.Weekday, reverse = false)[5]
        assertEquals("Saturday", saturday.promptText)
        assertEquals("Samstag", saturday.display)
        assertContains(saturday.accepted, "Sonnabend")
        val back = DateDrillTasks.pool(german, DateTaskKind.Weekday, reverse = true)[5]
        assertEquals("Samstag", back.promptText)
        assertEquals(listOf("Saturday"), back.accepted)
    }

    /** Pattern `accepts` cross-multiply with the day's readings — the accusative rides along. */
    @Test
    fun anAssembledDayAndMonthCrossMultipliesItsParts() {
        val task = DateDrillTasks.dayMonth(german, 3, 5)
        assertEquals("der dritte Juni", task.display)
        assertContains(task.accepted, "den dritten Juni")
        assertEquals("6/3", task.promptText, "the prompt wears the SOURCE's numeric format")
    }

    /** Ukrainian's `dateForm` replaces the citation form inside a date — and only it grades. */
    @Test
    fun aDateFormDeclinesTheMonthInsideADate() {
        assertEquals(listOf("третього березня"), DateDrillTasks.dayMonth(ukrainian, 3, 2).accepted)
    }

    @Test
    fun aFullDateAsksWithTheSourceAbbreviationAndAcceptsTheSynonymWeekday() {
        val task = DateDrillTasks.fullDate(german, 5, 3, 5)
        assertEquals("Sat, 6/3", task.promptText)
        assertEquals("Samstag, der dritte Juni", task.display)
        assertContains(task.accepted, "Sonnabend, der dritte Juni")
    }

    /** Once a year fixes the date the weekday is a fact: computed, never drawn. */
    @Test
    fun aDatedCardComputesItsWeekday() {
        assertEquals(1, DateDrillTasks.weekdayIndex(2026, 3, 3), "2026-03-03 is a Tuesday")
        assertEquals(3, DateDrillTasks.weekdayIndex(2024, 2, 29), "the leap day exists and is a Thursday")
        val task = DateDrillTasks.fullDateWithYear(german, 3, 2, 2026, weekdayFree = false)
        assertEquals("Tue, 3/3/2026", task.promptText)
        assertTrue(task.display.startsWith("Dienstag, der dritte März "))
    }

    // MARK: - Sampling

    @Test
    fun aSolvedQuestionIsNeverAskedAgain() {
        val solved = (0..5).map { "${DateTaskKind.Weekday}:$it" }.toSet()
        repeat(20) {
            val task = assertNotNull(DateDrill.sample(german, 2, false, null, solved, Random(it.toLong())))
            assertEquals("6", task.id)
        }
    }

    /** A Sprosse with something left keeps it: the months answered out still leave the week. */
    @Test
    fun aSprosseKeepsWhatTheSprossenBelowItStillHold() {
        val monthsOut = (0..11).map { "${DateTaskKind.Month}:$it" }.toSet()
        val draw = DateDrill.draw(german, 3, false, null, monthsOut, Random(7))
        assertEquals(3, draw.sprosse)
        assertEquals(DateTaskKind.Weekday, assertNotNull(draw.task).kind)
    }

    /** A generated Sprosse is spent when a whole run of draws lands on solved questions. */
    @Test
    fun aSpentGeneratedSprosseIsClimbedPast() {
        val oneMonth = german.copy(months = german.months.take(1))
        val below = (0..6).map { "${DateTaskKind.Weekday}:$it" } +
            listOf("${DateTaskKind.Month}:0")
        val solved = (below + (1..31).map { "${DateTaskKind.DayAndMonth}:$it.1" }).toSet()
        val draw = DateDrill.draw(oneMonth, 4, false, null, solved, Random(7))
        assertEquals(5, draw.sprosse)
        assertEquals(DateTaskKind.FullDate, assertNotNull(draw.task).kind)
    }

    /** The whole ladder answered out is the null draw that ends a run on its summary. */
    @Test
    fun aLadderAnsweredOutDrawsNothing() {
        val names = ((0..6).map { "${DateTaskKind.Weekday}:$it" } +
            (0..11).map { "${DateTaskKind.Month}:$it" } +
            (0..6).map { "${DateTaskKind.NameChoice}:w$it" } +
            (0..11).map { "${DateTaskKind.NameChoice}:m$it" }).toSet()
        assertNull(DateDrill.draw(german, 1, false, null, names + everyDate(), Random(7)).task)
    }

    /** Every drawn-Sprosse key the german fixture can produce, so a ladder can be emptied. */
    private fun everyDate(): Set<String> {
        val keys = mutableSetOf<String>()
        for (day in 1..31) {
            for (month in 1..12) {
                keys += "${DateTaskKind.DayAndMonth}:$day.$month"
                for (weekday in 0..6) keys += "${DateTaskKind.FullDate}:$weekday:$day.$month"
                for (year in DateDrillTasks.YEARS) keys += "${DateTaskKind.FullDateWithYear}:$day.$month.$year"
            }
        }
        return keys
    }

    // MARK: - The word a pattern adds

    /**
     * The pattern minus its slots is what a learner has to type and no name on the card can
     * teach them. A kind that adds only what the kind below it already added says nothing
     * new — sw repeats `tarehe` in its dated line and owes only `mwaka wa`.
     */
    @Test
    fun aPatternWordIsWhatTheKindAddsAndNothingItRepeats() {
        val swahili = DateDrillFixture.swahiliContent
        assertEquals("tarehe", DateDrill.patternWord(swahili, DateTaskKind.DayAndMonth))
        assertNull(DateDrill.patternWord(swahili, DateTaskKind.FullDate))
        assertEquals("mwaka wa", DateDrill.patternWord(swahili, DateTaskKind.FullDateWithYear))
    }

    // MARK: - Parsing, the reversed direction

    /**
     * Turned round, a numeric Sprosse hands over the reading and wants the date written:
     * the same draw with its two sides swapped, and an answer in digits.
     */
    @Test
    fun aReversedNumericSprosseAsksForTheDateInDigits() {
        val forward = assertNotNull(DateDrill.sample(german, 5, false, null, emptySet(), Random(4)))
        val back = assertNotNull(DateDrill.sample(german, 5, true, null, emptySet(), Random(4)))
        assertEquals(forward.display, back.promptText, "the reading became the question")
        assertEquals(forward.promptText, back.display, "the date became the answer")
        assertTrue(back.digits)
    }

    /**
     * What a written date is allowed to look like: the card's own printing, without the
     * weekday the prompt already gave away, zero-padded, and without the trailing dot.
     */
    @Test
    fun aParsedDateForgivesThePaddingAndTheWeekdayAndTheTrailingDot() {
        assertContains(DateDrillParsing.parsed(DateDrillTasks.dayMonth(german, 3, 5)).accepted, "06/03")
        assertContains(DateDrillParsing.parsed(DateDrillTasks.dayMonth(ukrainian, 3, 5)).accepted, "3.6")
        val dated = DateDrillParsing.parsed(
            DateDrillTasks.fullDateWithYear(german, 3, 2, 2026, weekdayFree = true),
        )
        assertEquals("3/3/2026", dated.display)
        assertFalse(dated.accepted.any { it.contains("Tue") })
    }

    /**
     * A card must not name a weekday the answer then throws away, so the dated Sprosse reads
     * its date without one turned round.
     */
    @Test
    fun aReversedDatedCardReadsItsDateWithoutTheWeekday() {
        val forward = DateDrillTasks.fullDateWithYear(german, 3, 2, 2026, weekdayFree = false)
        val back = DateDrillTasks.fullDateWithYear(german, 3, 2, 2026, weekdayFree = true)
        assertEquals(forward.display.removePrefix("Dienstag, "), back.display, "the weekday is not read at all")
        assertEquals(forward.dateDigits, back.dateDigits, "and the date itself is the same date")
    }

    /**
     * Composed from the two authored patterns rather than cut out of `dateWithYear` —
     * es/fr/it give up their article once a weekday is there.
     */
    @Test
    fun theWeekdayFreeDatedPatternIsBuiltFromTheWeekdayFreeOne() {
        val spanish = DateDrillParsing.datedWithoutWeekday(
            DatePatterns(
                dayMonth = DatePattern("el {day} de {month}"),
                date = DatePattern("{weekday}, {day} de {month}"),
                dateWithYear = DatePattern("{weekday}, {day} de {month} de {year}"),
            ),
        )
        // The article `date` gives up in front of a weekday comes back when there is none.
        assertEquals("el {day} de {month} de {year}", assertNotNull(spanish).text)
        // A pair that reads no year has no such reading.
        assertNull(DateDrillParsing.datedWithoutWeekday(DatePatterns(DatePattern("a"), DatePattern("b"), null)))
    }

    // MARK: - The warm-up

    /** Four tiles, the answer among them, and the three others out of its own half. */
    @Test
    fun theWarmUpOffersFourTilesFromTheAnswersOwnGroup() {
        val weekdays = german.weekdays.map { it.target.text }.toSet()
        val months = german.months.map { it.target.text }.toSet()
        for (seed in 1..20) {
            val task = assertNotNull(DateDrill.sample(german, 1, false, null, emptySet(), Random(seed.toLong())))
            val tiles = assertNotNull(task.choices)
            assertEquals(DateDrillChoices.COUNT, tiles.toSet().size)
            assertContains(tiles, task.display)
            val group = if (task.display in weekdays) weekdays else months
            assertTrue(tiles.all { it in group }, "company from the other half: $tiles")
        }
    }

    /** Tapping a name and writing it are two questions, so neither answers the other out. */
    @Test
    fun theWarmUpKeepsSolvedKeysOfItsOwn() {
        val writtenOut = ((0..6).map { "${DateTaskKind.Weekday}:$it" } +
            (0..11).map { "${DateTaskKind.Month}:$it" }).toSet()
        assertNotNull(
            DateDrill.sample(german, 1, false, null, writtenOut, Random(7)),
            "the written names answered out took the tiles with them",
        )
    }

    /** Reversed, the tiles are the learner's own names — the direction reaches them too. */
    @Test
    fun aReversedWarmUpOffersTheLearnersOwnNames() {
        val own = (german.weekdays + german.months).map { it.source.text }.toSet()
        val task = assertNotNull(DateDrill.sample(german, 1, true, null, emptySet(), Random(3)))
        assertTrue(assertNotNull(task.choices).all { it in own })
    }

    // MARK: - Reference

    @Test
    fun theReferenceTableShowsBothSidesAndTheDateOnlyForms() {
        val march = DateDrill.reference(ukrainian)[1].rows[2]
        assertEquals("березень", march.target)
        assertEquals("березня", march.dateForm)
    }
}

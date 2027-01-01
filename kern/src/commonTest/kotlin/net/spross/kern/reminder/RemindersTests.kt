package net.spross.kern.reminder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState
import net.spross.kern.model.Rating
import net.spross.kern.model.ReviewLogEntry
import net.spross.kern.store.StoredBoxes

/** When a reminder goes out and what it says: at the learner's times, or at the times they habitually practice, and never once answered. */
class RemindersTests {

    private val tz = "UTC"

    private fun at(day: Int, hour: Int, minute: Int = 0): Instant =
        LocalDateTime(2026, 7, day, hour, minute).toInstant(TimeZone.UTC)

    /** A box with one word answered at each of [answers]. */
    private fun answeredAt(answers: List<Instant>): BoxState {
        val word = Box.word(1)
        val state = Box.state(listOf(word))
        if (answers.isEmpty()) return state
        val schedule = Box.sched(word.id, dueMillis = at(28, 12).toEpochMilliseconds(), lastReviewMillis = answers.last().toEpochMilliseconds())
        return Box.inject(state, schedule.copy(log = answers.map { ReviewLogEntry(it, Rating.Good) }))
    }

    private fun plan(mode: ReminderMode, setMinutes: List<Int>, answers: List<Instant>, now: Instant, enabled: Instant = at(1, 0)) =
        Reminders.plan(
            mode, setMinutes, enabled.toEpochMilliseconds(), answeredAt(answers), StoredBoxes(), now.toEpochMilliseconds(), tz,
        )

    private fun times(plan: ReminderPlan): List<Instant> = plan.fires.map { Instant.fromEpochMilliseconds(it.atEpochMillis) }

    @Test
    fun setTimesFireEachDay() {
        val fired = times(plan(ReminderMode.Fixed, listOf(8 * 60, 20 * 60), emptyList(), now = at(1, 6)))
        assertEquals(listOf(at(1, 8), at(1, 20), at(2, 8), at(2, 20)), fired.take(4))
    }

    @Test
    fun aOnceADayLearnerIsRemindedOnceSomeTimeBeforeTheirUsualTime() {
        val answers = (1..10).map { at(it, 19) }
        val tomorrow = times(plan(ReminderMode.Usual, listOf(8 * 60), answers, now = at(11, 6), enabled = at(10, 0)))
            .filter { it < at(12, 0) }
        assertEquals(1, tomorrow.size)
        assertTrue(tomorrow.single() in at(11, 17)..<at(11, 19))
    }


    @Test
    fun aSlotAlreadyPracticedIsDropped() {
        val fired = times(plan(ReminderMode.Fixed, listOf(8 * 60, 20 * 60), listOf(at(5, 7)), now = at(5, 7, 30), enabled = at(5, 0)))
        assertEquals(at(5, 20), fired.first())
    }

    @Test
    fun ignoredRemindersComeLessThanDaily() {
        val fired = times(plan(ReminderMode.Fixed, listOf(20 * 60), listOf(at(1, 8)), now = at(5, 6)))
        val days = fired.map { it.toLocalDateTime(TimeZone.UTC).date }
        assertTrue(days.isNotEmpty())
        assertTrue(days.zipWithNext().none { (a, b) -> a.toEpochDays() + 1 == b.toEpochDays() })
    }

    @Test
    fun aLongSilenceStopsThem() {
        val stopped = plan(ReminderMode.Fixed, listOf(20 * 60), listOf(at(1, 8)), now = at(28, 6))
        assertTrue(stopped.fires.isEmpty() && stopped.paused)
    }

    @Test
    fun dueCountOnlySpeaksOnceEnoughWordsAreDue() {
        fun withDue(count: Int): Int {
            val words = (1..count).map { Box.word(it) }
            val state = words.fold(Box.state(words)) { acc, w ->
                Box.inject(acc, Box.sched(w.id, dueMillis = at(1, 7).toEpochMilliseconds(), lastReviewMillis = at(1, 0).toEpochMilliseconds()))
            }
            return Reminders.plan(
                ReminderMode.Fixed, listOf(8 * 60), at(1, 0).toEpochMilliseconds(),
                state, StoredBoxes(), at(1, 6).toEpochMilliseconds(), tz,
            ).fires.first().dueCount
        }
        assertEquals(0, withDue(1))
        assertEquals(5, withDue(5))
    }

    @Test
    fun streakOnlySpeaksUpInTheEvening() {
        val runDays = mapOf("2026-07-04" to 10)
        assertEquals(ReminderTone.Practice, Reminders.tone(runDays, at(5, 1).toEpochMilliseconds(), tz))
        assertEquals(ReminderTone.Practice, Reminders.tone(runDays, at(5, 12).toEpochMilliseconds(), tz))
        assertEquals(ReminderTone.Streak, Reminders.tone(runDays, at(5, 19).toEpochMilliseconds(), tz))
    }
}

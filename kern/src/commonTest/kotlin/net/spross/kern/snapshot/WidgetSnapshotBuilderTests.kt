package net.spross.kern.snapshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import net.spross.kern.box.Box
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.StreakHealth
import net.spross.kern.model.CardKind

class WidgetSnapshotBuilderTests {

    private val fem = Snap.card(
        "wf", 1, emoji = "👩", sourceText = "Kellner", targetText = "ofisantka",
    )
    private val gendered = Snap.card(
        "wg", 2, emoji = "🧊", sourceText = "Kühlschrank", targetText = "friji", article = "der",
    )
    private val verb = Snap.card("wv", 3, kind = CardKind.Verb, targetText = "kupika")

    private fun scheduledState(lastReviewMillis: Long = Box.day1) =
        listOf(fem, gendered, verb).fold(Snap.state(listOf(fem, gendered, verb))) { s, card ->
            Box.inject(
                s,
                Box.sched(card.id, dueMillis = Box.plusDays(Box.day1, 1.0), lastReviewMillis = lastReviewMillis),
            )
        }

    @Test
    fun suspendedAndNonJoiningCardsAreExcluded() {
        var state = Snap.state(listOf(fem))
        state = Box.inject(
            state,
            Box.sched("wf", suspended = true, dueMillis = Box.day1, lastReviewMillis = Box.day1),
        )
        state = Box.inject(state, Box.sched("zz", dueMillis = Box.day1, lastReviewMillis = Box.day1))
        val doc = WidgetSnapshotBuilder.doc(state, Box.day1, Box.TZ, exposureLimit = 10)
        assertTrue(doc.cards.isEmpty())
    }

    @Test
    fun aStreakLongerThanTheDayTailReachesTheWidget() {
        val start = LocalDate(2026, 7, 1)
        val days = (0 until 100).associate { start.plus(-it, DateTimeUnit.DAY).toString() to 1 }
        val view = assertNotNull(
            WidgetSnapshotBuilder.decode(
                WidgetSnapshotBuilder.build(Snap.state(emptyList()), Box.day1, Box.TZ, otherLanguagesAnswerDays = days),
            ),
        )

        assertEquals(100, view.streak(Box.day1, Box.TZ))
        assertEquals(StreakHealth.Earned, view.streakHealth(Box.day1, Box.TZ))
    }

    @Test
    fun theStreakReadsTheRenderDayNotTheBuildDay() {
        val days = mapOf("2026-06-30" to 4, "2026-07-01" to 6)
        val view = assertNotNull(
            WidgetSnapshotBuilder.decode(
                WidgetSnapshotBuilder.build(Snap.state(emptyList()), Box.day1, Box.TZ, otherLanguagesAnswerDays = days),
            ),
        )
        assertEquals(0, view.streak(Box.plusDays(Box.day1, 7.0), Box.TZ))
    }

    @Test
    fun aDecodedSnapshotsDueCountAndStreakMatchTheEngines() {
        val otherDays = mapOf("2026-06-29" to 4, "2026-06-30" to 6)
        val state = scheduledState(lastReviewMillis = Box.plusDays(Box.day1, -5.0))
        val view = assertNotNull(
            WidgetSnapshotBuilder.decode(
                WidgetSnapshotBuilder.build(state, Box.day1, Box.TZ, otherLanguagesAnswerDays = otherDays),
            ),
        )
        val engine = BoxEngine.statistics(state, Box.day1, Box.TZ, otherLanguagesAnswerDays = otherDays)
        val tomorrow = Box.plusDays(Box.day1, 1.0)

        assertEquals(BoxEngine.dueCount(state, tomorrow), view.dueCount(tomorrow))
        assertEquals(engine.streak, view.streak(Box.day1, Box.TZ))
        assertEquals(engine.streakHealth, view.streakHealth(Box.day1, Box.TZ))
    }

    @Test
    fun decodeRejectsWhatItCannotDraw() {
        val current = WidgetSnapshotBuilder.build(scheduledState(), Box.day1, Box.TZ)
        assertNull(WidgetSnapshotBuilder.decode(current.replace("\"schemaVersion\":${WidgetSnapshotBuilder.SCHEMA_VERSION}", "\"schemaVersion\":0")))
        assertNotNull(WidgetSnapshotBuilder.decode(current))
    }
}

package net.spross.kern.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelDefaultsTest {
    @Test
    fun ratingValuesMatchFsrs() {
        assertEquals(listOf(1, 2, 3, 4), Rating.entries.map { it.value })
    }

    @Test
    fun schedulingRejectsInvalidCardIds() {
        assertFailsWith<IllegalArgumentException> { CardScheduling(cardId = "") }
        // Card ids never contain '|', the separator derived keys are built with.
        assertFailsWith<IllegalArgumentException> { CardScheduling(cardId = "a|produce") }
    }

    @Test
    fun aPlanHoldingAnyCardIsNotEmpty() {
        val none = SessionPlan(emptyList(), emptyList(), emptyList(), emptyList(), JoinStamp("de", "sw", "0"))
        assertTrue(none.isEmpty)
        assertFalse(none.copy(ahead = listOf("a/b")).isEmpty)
    }

    /** The queue IS the run: due work leads, warm-ups follow, unseen words land last. */
    @Test
    fun sessionPlanQueueOrder() {
        val plan = SessionPlan(
            reviews = listOf("r"),
            ahead = listOf("a"),
            unlockedPhrases = listOf("p"),
            newCards = listOf("n"),
            joinStamp = JoinStamp("de", "sw", "0"),
        )
        assertEquals(listOf("r", "a", "p", "n"), plan.queue)
        assertEquals(4, plan.cardCount)
        assertEquals(2, plan.newCount)
    }
}

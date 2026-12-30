package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import net.spross.kern.model.JoinStamp

/**
 * Join-filter inventory: schedules and queued entries of non-joining cards turn
 * inert on a source switch — never pruned — and revive on switch-back.
 */
class SourceSwitchTests {
    private val now = Box.day1

    // w02 has no source realization under "en": it joins only the de profile.
    private val deJoin = listOf(Box.word(1), Box.word(2))
    private val enJoin = listOf(Box.word(1))
    private val enStamp = JoinStamp("en", "sw", "fixture")

    @Test
    fun nonJoiningSchedulesTurnInertAndReviveOnSwitchBack() {
        var de = Box.state(deJoin)
        de = Box.inject(de, Box.sched("w01", dueMillis = now - 60_000, lastReviewMillis = Box.plusDays(now, -1.0)))
        de = Box.inject(de, Box.sched("w02", dueMillis = now - 30_000, lastReviewMillis = Box.plusDays(now, -1.0)))

        val en = BoxEngine.rejoin(de, enJoin, enStamp)
        assertEquals(listOf("w01"), Box.dueIds(en, now))

        val back = BoxEngine.rejoin(en, deJoin, Box.stamp)
        assertEquals(listOf("w01", "w02"), Box.dueIds(back, now))
    }

    @Test
    fun queuedEntriesSurviveInertAndRevive() {
        val de = BoxEngine.queue(Box.state(deJoin + Box.word(3)), listOf("w02"), Box.day1)

        val en = BoxEngine.rejoin(de, enJoin + Box.word(3), enStamp)
        assertFalse("w02" in Box.candidates(en).newCards)

        val back = BoxEngine.rejoin(en, deJoin + Box.word(3), Box.stamp)
        assertEquals("w02", Box.candidates(back).newCards.first())
    }
}

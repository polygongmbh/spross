package net.spross.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.app.ChromeEn
import net.spross.kern.trainer.Drill

/**
 * The hub card offers kern's roster and nothing else — every [Drill] reaches a chip of its
 * own that opens it. A drill the card forgot is what this catches (`docs/drills.md`).
 */
class HubRosterTest {

    @Test
    fun everyDrillOnTheRosterReachesAChipThatOpensIt() {
        val opened = mutableListOf<Drill>()
        hubChips(ChromeEn, offered = { true }, open = { opened += it }).forEach { it.open() }
        assertEquals(Drill.entries.toSet(), opened.toSet())
        assertEquals(Drill.entries.size, opened.size)
    }
}

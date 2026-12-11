package net.spross.kern.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import net.spross.kern.box.Box
import net.spross.kern.model.Rating
import net.spross.kern.store.StoredBoxes

/**
 * Two devices with diverging boxes converging through a deployed server — run after a deploy:
 * `SPROSS_SYNC_URL=https://spross-sync.polygon.gmbh ./gradlew :kern:jvmTest --tests '*LiveSyncTest'`.
 * Without the variable it passes without a request, so the gate never needs the network.
 */
class LiveSyncTest {

    @Test
    fun twoDevicesConvergeThroughTheDeployedServer() {
        val base = System.getenv("SPROSS_SYNC_URL") ?: return
        val pairing = SyncPairing.fresh(base)
        val http = UrlConnectionTransport()
        val origin = Box.state((1..3).map { Box.word(it) })
        val day2 = Box.plusDays(Box.day1, 1.0)
        val phoneBox = StoredBoxes.EMPTY.with(Box.answered(origin, "w01", Rating.Good, Box.day1))
        val tabletBox = StoredBoxes.EMPTY.with(Box.answered(origin, "w02", Rating.Again, day2))
        val phone = SyncClient(pairing, http)
        val tablet = SyncClient(SyncPairing.parse(pairing.link)!!, http)

        val started = assertIs<SyncOutcome.Synced>(phone.start(phoneBox))
        val joined = assertIs<SyncOutcome.Synced>(tablet.join(tabletBox))
        val back = assertIs<SyncOutcome.Synced>(phone.sync(phoneBox, started.mark))
        val quiet = assertIs<SyncOutcome.Synced>(tablet.sync(joined.merged!!, joined.mark))

        assertEquals(setOf("w01", "w02"), back.merged!!.boxes.getValue("sw").scheduling.keys)
        assertEquals(joined.merged, back.merged)
        assertNull(quiet.merged)
        assertNull(phone.delete())
    }
}

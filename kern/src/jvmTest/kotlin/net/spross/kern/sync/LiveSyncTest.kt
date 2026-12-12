package net.spross.kern.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import net.spross.kern.box.Box
import net.spross.kern.model.Rating
import net.spross.kern.store.StoredBoxes

/**
 * Two devices with diverging boxes converging through a deployed server — run after a deploy,
 * with the token of a throwaway account signed in by mail (the account is deleted at the end):
 * `SPROSS_SYNC_URL=https://spross-sync.polygon.gmbh SPROSS_SYNC_TOKEN=… ./gradlew :kern:jvmTest --tests '*LiveSyncTest'`.
 * Without the variables it passes without a request, so the gate never needs the network.
 */
class LiveSyncTest {

    @Test
    fun twoDevicesConvergeThroughTheDeployedServer() {
        val base = System.getenv("SPROSS_SYNC_URL") ?: return
        val token = System.getenv("SPROSS_SYNC_TOKEN") ?: return
        val http = UrlConnectionTransport()
        val phoneAccount = SyncAccount(base, "", token)
        val phone = SyncClient(phoneAccount, http)
        val linked = assertIs<LinkOutcome.Linked>(phone.linkCode())
        val tablet = SyncClient(assertIs<SignInOutcome.SignedIn>(SyncSignIn.redeem(SyncInput.link(linked.link)!!, http)).account, http)

        val origin = Box.state((1..3).map { Box.word(it) })
        val phoneBox = StoredBoxes.EMPTY.with(Box.answered(origin, "w01", Rating.Good, Box.day1))
        val tabletBox = StoredBoxes.EMPTY.with(Box.answered(origin, "w02", Rating.Again, Box.plusDays(Box.day1, 1.0)))
        val started = assertIs<SyncOutcome.Synced>(phone.sync(phoneBox, null))
        val joined = assertIs<SyncOutcome.Synced>(tablet.sync(tabletBox, null))
        val back = assertIs<SyncOutcome.Synced>(phone.sync(phoneBox, started.mark))
        val quiet = assertIs<SyncOutcome.Synced>(tablet.sync(joined.merged!!, joined.mark))

        assertEquals(setOf("w01", "w02"), back.merged!!.boxes.getValue("sw").scheduling.keys)
        assertEquals(joined.merged, back.merged)
        assertNull(quiet.merged)
        assertNull(phone.deleteAccount())
        assertEquals(SyncOutcome.Failed(SyncError.SignedOut), tablet.sync(tabletBox, joined.mark))
    }
}

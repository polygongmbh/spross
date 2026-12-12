package net.spross.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import net.spross.kern.store.StoredBoxes
import net.spross.kern.sync.SyncAccount
import net.spross.kern.sync.SyncError
import net.spross.kern.sync.SyncResponse
import net.spross.kern.sync.SyncTransport

/** What a sync's outcome leaves on the section: the account, the time of the last sync, the one error line. */
class SyncStandingTest {

    private val account = SyncAccount("https://sync.example", "learner@example.org", "account.token")

    private fun standing(transport: SyncTransport): Pair<SyncStanding, SyncStore> {
        val store = SyncStore(FakePrefs(), PlainVault)
        store.signIn(account)
        val host = object : SyncHost {
            override fun mayApply() = true
            override fun storedBoxes() = StoredBoxes.EMPTY
            override suspend fun apply(merged: StoredBoxes) = Unit
        }
        val unconfined = CoroutineScope(Dispatchers.Unconfined)
        // why: the launch's own sync is the one under test, so it meets the transport given.
        return SyncStanding(store, transport, host, unconfined, Dispatchers.Unconfined) { 1_000L } to store
    }

    @Test
    fun anAgreedSyncKeepsTheMarkAndTheTime() {
        val (sync, store) = standing { request ->
            if (request.method == "GET") SyncResponse(404, null, ByteArray(0)) else SyncResponse(201, "\"v1\"", ByteArray(0))
        }
        assertEquals("\"v1\"", store.mark?.etag)
        assertEquals(1_000L, sync.lastSynced)
        assertNull(sync.error)
    }

    @Test
    fun aTokenThatNoLongerCountsSignsThisDeviceOut() {
        val (sync, store) = standing { SyncResponse(401, null, ByteArray(0)) }
        assertNull(sync.account)
        assertNull(store.account())
        assertEquals(SyncError.SignedOut, sync.error)
    }

    @Test
    fun aBackgroundSyncOfflineShowsNothing() {
        val (sync, _) = standing { null }
        assertNotNull(sync.account)
        assertNull(sync.error)
    }

    @Test
    fun syncNowOfflineSaysSo() {
        val (sync, _) = standing { null }
        sync.trigger(manual = true)
        assertEquals(SyncError.Offline, sync.error)
    }

    private object PlainVault : TokenVault {
        override fun seal(token: String) = token
        override fun open(sealed: String) = sealed
    }
}

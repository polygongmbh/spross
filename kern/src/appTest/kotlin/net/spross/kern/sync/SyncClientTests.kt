package net.spross.kern.sync

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState
import net.spross.kern.model.Rating
import net.spross.kern.store.StoredBoxes

/** Two devices of one learner, syncing through a server that stores blobs and checks versions. */
class SyncClientTests {

    private val pairing = SyncPairing.fresh("https://sync.example.org")
    private val server = FakeServer()

    private val origin: BoxState = Box.state((1..3).map { Box.word(it) })
        .let { Box.answered(it, "w01", Rating.Good, Box.day1) }
    private val day3 = Box.plusDays(Box.day1, 2.0)

    private fun boxes(state: BoxState) = StoredBoxes.EMPTY.with(state)

    private fun synced(outcome: SyncOutcome): SyncOutcome.Synced = assertIs<SyncOutcome.Synced>(outcome)

    @Test
    fun twoDevicesAnsweringApartEndUpHoldingTheSameBox() {
        val phone = SyncClient(pairing, server)
        val tablet = SyncClient(pairing, server)
        val started = synced(phone.start(boxes(origin)))
        val joined = synced(tablet.join(StoredBoxes.EMPTY))
        assertEquals(boxes(origin), joined.merged)

        val phoneBox = boxes(Box.answered(origin, "w02", Rating.Good, day3))
        val tabletBox = boxes(Box.answered(origin, "w03", Rating.Good, day3))
        val first = synced(phone.sync(phoneBox, started.mark))
        val second = synced(tablet.sync(tabletBox, joined.mark))
        val third = synced(phone.sync(phoneBox, first.mark))

        assertEquals(setOf("w01", "w02", "w03"), second.merged!!.boxes.getValue("sw").scheduling.keys)
        assertEquals(second.merged, third.merged)
    }

    @Test
    fun aSyncWithNothingNewOnEitherSideIsOneSmallRequest() {
        val phone = SyncClient(pairing, server)
        val mark = synced(phone.start(boxes(origin))).mark
        server.requests = 0

        val again = synced(phone.sync(boxes(origin), mark))
        assertNull(again.merged)
        assertEquals(1, server.requests)
    }

    /** The tablet pushes between the phone's read and its write: the phone reads again and keeps both. */
    @Test
    fun aPushThatLostTheRaceIsMergedAndPushedAgain() {
        val phone = SyncClient(pairing, server)
        val mark = synced(phone.start(boxes(origin))).mark
        val tabletBox = boxes(Box.answered(origin, "w03", Rating.Good, day3))
        server.beforeNextPut = { synced(SyncClient(pairing, FakeServer(server.store)).join(tabletBox)) }

        val phoneBox = boxes(Box.answered(origin, "w02", Rating.Good, day3))
        val outcome = synced(phone.sync(phoneBox, mark))
        assertEquals(setOf("w01", "w02", "w03"), outcome.merged!!.boxes.getValue("sw").scheduling.keys)
    }

    @Test
    fun aCodeNobodyStartedIsNotFound() {
        val outcome = SyncClient(SyncPairing.fresh("https://sync.example.org"), server).join(StoredBoxes.EMPTY)
        assertEquals(SyncOutcome.Failed(SyncError.NotFound), outcome)
    }
}

/** What the server's contract promises, in memory: one blob per id, versioned, token-checked. */
private class FakeServer(val store: MutableMap<String, Triple<String, String, ByteArray>> = mutableMapOf()) :
    SyncTransport {
    var requests = 0
    var beforeNextPut: (() -> Unit)? = null

    override fun send(request: SyncRequest): SyncResponse {
        requests++
        val id = request.url.substringAfterLast('/')
        val token = request.headers.getValue("Authorization")
        val held = store[id]
        if (held != null && held.first != token) return SyncResponse(403, null, ByteArray(0))
        return when (request.method) {
            "GET" -> when {
                held == null -> SyncResponse(404, null, ByteArray(0))
                request.headers["If-None-Match"] == held.second -> SyncResponse(304, held.second, ByteArray(0))
                else -> SyncResponse(200, held.second, held.third)
            }
            "PUT" -> {
                beforeNextPut?.also { beforeNextPut = null }?.invoke()
                val now = store[id]
                val fresh = request.headers["If-None-Match"] == "*" && now == null
                val current = request.headers["If-Match"]?.let { it == now?.second } == true
                if (!fresh && !current) return SyncResponse(412, null, ByteArray(0))
                val etag = "\"" + Random.nextLong().toULong().toString(16) + "\""
                store[id] = Triple(token, etag, request.body!!)
                SyncResponse(if (fresh) 201 else 200, etag, ByteArray(0))
            }
            else -> SyncResponse(405, null, ByteArray(0))
        }
    }
}

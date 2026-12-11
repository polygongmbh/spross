package net.spross.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import net.spross.kern.box.BoxEngine
import net.spross.kern.model.BoxConfig
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.JoinStamp
import net.spross.kern.model.Rating
import net.spross.kern.model.Realization
import net.spross.kern.store.StoredBoxes
import net.spross.kern.sync.SyncClient
import net.spross.kern.sync.SyncOutcome
import net.spross.kern.sync.SyncPairing
import net.spross.kern.sync.SyncProtocol
import net.spross.kern.sync.SyncRequest
import net.spross.kern.sync.UrlConnectionTransport

/** The server's contract over real HTTP, and two devices syncing through it with kern's client. */
class SyncServerTest {

    private val dir = Files.createTempDirectory("sync-server").toFile()
    private val server = embeddedServer(CIO, port = 0) { syncServer(DocumentStore(dir), Limits(), sweeps = false) }
        .also { it.start() }
    private val base = "http://127.0.0.1:" + kotlinx.coroutines.runBlocking { server.engine.resolvedConnectors().first().port }
    private val http = UrlConnectionTransport()

    @AfterTest
    fun stop() = server.stop(0, 0)

    private val pairing = SyncPairing.parse(SyncPairing.fresh().link.replace(SyncProtocol.DEFAULT_BASE_URL, base))!!
    private val url = base + "/v1/boxes/" + "0".repeat(32)

    private fun send(method: String, headers: Map<String, String> = emptyMap(), body: ByteArray? = null) =
        http.send(SyncRequest(method, url, headers + ("Authorization" to "Bearer " + "a".repeat(43)), body))!!

    @Test
    fun aWriteMustNameTheVersionItReplaces() {
        val created = send("PUT", mapOf("If-None-Match" to "*"), byteArrayOf(1, 2))
        assertEquals(201, created.status)
        assertEquals(412, send("PUT", mapOf("If-None-Match" to "*"), byteArrayOf(3)).status)
        assertEquals(428, send("PUT", body = byteArrayOf(3)).status)
        assertEquals(204, send("PUT", mapOf("If-Match" to created.etag!!), byteArrayOf(3)).status)
        assertEquals(412, send("PUT", mapOf("If-Match" to created.etag!!), byteArrayOf(4)).status)
    }

    @Test
    fun aReadHandsBackTheBlobOrSaysItIsUnchanged() {
        val etag = send("PUT", mapOf("If-None-Match" to "*"), byteArrayOf(7)).etag!!
        assertEquals(listOf<Byte>(7), send("GET").body.toList())
        assertEquals(304, send("GET", mapOf("If-None-Match" to etag)).status)
    }

    @Test
    fun anotherTokenIsRefused() {
        send("PUT", mapOf("If-None-Match" to "*"), byteArrayOf(1))
        val other = http.send(SyncRequest("GET", url, mapOf("Authorization" to "Bearer " + "b".repeat(43)), null))!!
        assertEquals(403, other.status)
    }

    @Test
    fun aBlobPastTheLimitIsRefused() {
        assertEquals(413, send("PUT", mapOf("If-None-Match" to "*"), ByteArray(SyncProtocol.MAX_DOCUMENT_BYTES + 1)).status)
    }

    @Test
    fun aDocumentIdleBeyondRetentionIsDeleted() {
        send("PUT", mapOf("If-None-Match" to "*"), byteArrayOf(1))
        val later = object : Clock {
            override fun now(): Instant = Clock.System.now() + 181.days
        }
        assertEquals(1, DocumentStore(dir, later).expire(Limits().retention))
        assertEquals(404, send("GET").status)
    }

    @Test
    fun twoDevicesConvergeThroughTheServer() {
        val cards = (1..3).map { n ->
            Card(
                id = "w$n", kind = CardKind.Noun, area = "a", emoji = null, seedIndex = n, components = emptyList(),
                source = Realization("de", "g$n"), target = Realization("sw", "t$n"),
            )
        }
        val origin = BoxEngine.bootstrap(cards, BoxConfig.product(), JoinStamp("de", "sw", "fp"))
        val day = 1_782_000_000_000L
        val phoneBox = StoredBoxes.EMPTY.with(BoxEngine.answer(origin, "w1", Rating.Good, day))
        val tabletBox = StoredBoxes.EMPTY.with(BoxEngine.answer(origin, "w2", Rating.Good, day + 60_000))

        val phone = SyncClient(pairing, http)
        val tablet = SyncClient(pairing, http)
        val phoneMark = assertIs<SyncOutcome.Synced>(phone.start(phoneBox)).mark
        val joined = assertIs<SyncOutcome.Synced>(tablet.join(tabletBox))
        val back = assertIs<SyncOutcome.Synced>(phone.sync(phoneBox, phoneMark))

        assertEquals(setOf("w1", "w2"), joined.merged!!.boxes.getValue("sw").scheduling.keys)
        assertEquals(joined.merged, back.merged)
        assertNull(tablet.delete())
    }
}

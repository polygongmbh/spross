package net.spross.server

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.io.File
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
import net.spross.kern.sync.LinkOutcome
import net.spross.kern.sync.SignInOutcome
import net.spross.kern.sync.SyncAccount
import net.spross.kern.sync.SyncClient
import net.spross.kern.sync.SyncError
import net.spross.kern.sync.SyncInput
import net.spross.kern.sync.SyncOutcome
import net.spross.kern.sync.SyncRequest
import net.spross.kern.sync.SyncSignIn
import net.spross.kern.sync.UrlConnectionTransport

/** The server's contract over real HTTP, and two devices syncing through it with kern's client. */
class SyncServerTest {

    private val dir: File = Files.createTempDirectory("sync-server").toFile()
    private val mailbox = mutableMapOf<String, String>()
    private val mailer = Mailer { to, subject, _ -> mailbox[to] = subject.takeLast(6) }
    private val server = embeddedServer(CIO, port = 0) { syncServer(AccountStore(dir), Limits(), mailer, sweeps = false) }
        .also { it.start() }
    private val base = "http://127.0.0.1:" + kotlinx.coroutines.runBlocking { server.engine.resolvedConnectors().first().port }
    private val http = UrlConnectionTransport()

    @AfterTest
    fun stop() = server.stop(0, 0)

    private fun signIn(email: String = "ada@example.org"): SyncAccount {
        val signIn = SyncSignIn(http, base)
        assertNull(signIn.requestCode(email, "en"))
        return assertIs<SignInOutcome.SignedIn>(signIn.verify(email, mailbox.getValue(email))).account
    }

    private fun send(account: SyncAccount, method: String, headers: Map<String, String> = emptyMap(), body: ByteArray? = null) =
        http.send(SyncRequest(method, "$base/v1/box", headers + ("Authorization" to "Bearer " + account.token), body))!!

    @Test
    fun aMailedCodeSignsInAndAWrongOneDoesNot() {
        val signIn = SyncSignIn(http, base)
        signIn.requestCode("Ada@Example.org", "de")
        val code = mailbox.getValue("ada@example.org")
        val wrong = if (code == "000000") "111111" else "000000"

        assertEquals(SignInOutcome.Failed(SyncError.WrongCode), signIn.verify("ada@example.org", wrong))
        assertEquals("ada@example.org", assertIs<SignInOutcome.SignedIn>(signIn.verify("ada@example.org", code)).account.email)
    }

    @Test
    fun aWriteMustNameTheVersionItReplaces() {
        val account = signIn()
        val created = send(account, "PUT", mapOf("If-None-Match" to "*"), byteArrayOf(1, 2))
        assertEquals(201, created.status)
        assertEquals(412, send(account, "PUT", mapOf("If-None-Match" to "*"), byteArrayOf(3)).status)
        assertEquals(428, send(account, "PUT", body = byteArrayOf(3)).status)
        assertEquals(204, send(account, "PUT", mapOf("If-Match" to created.etag!!), byteArrayOf(3)).status)
        assertEquals(412, send(account, "PUT", mapOf("If-Match" to created.etag!!), byteArrayOf(4)).status)
    }

    @Test
    fun aReadHandsBackTheDocumentOrSaysItIsUnchanged() {
        val account = signIn()
        val etag = send(account, "PUT", mapOf("If-None-Match" to "*"), byteArrayOf(7)).etag!!
        assertEquals(listOf<Byte>(7), send(account, "GET").body.toList())
        assertEquals(304, send(account, "GET", mapOf("If-None-Match" to etag)).status)
    }

    @Test
    fun aTokenNobodyWasGivenIsRefused() {
        val forged = SyncAccount(base, "", "0".repeat(32) + "." + "a".repeat(43))
        assertEquals(401, send(forged, "GET").status)
    }

    @Test
    fun aDocumentPastTheLimitIsRefused() {
        assertEquals(413, send(signIn(), "PUT", mapOf("If-None-Match" to "*"), ByteArray(net.spross.kern.sync.SyncProtocol.MAX_DOCUMENT_BYTES + 1)).status)
    }

    @Test
    fun anAccountIdleBeyondRetentionIsDeleted() {
        val account = signIn()
        send(account, "PUT", mapOf("If-None-Match" to "*"), byteArrayOf(1))
        val later = object : Clock {
            override fun now(): Instant = Clock.System.now() + 181.days
        }
        assertEquals(1, AccountStore(dir, later).expire(Limits().retention))
        assertEquals(401, send(account, "GET").status)
    }

    /** The code a signed-in device shows signs one other device in, once. */
    @Test
    fun aLinkCodeSignsInASecondDeviceOnce() {
        val linked = assertIs<LinkOutcome.Linked>(SyncClient(signIn(), http).linkCode())
        val link = SyncInput.link(linked.link)!!

        assertEquals("ada@example.org", assertIs<SignInOutcome.SignedIn>(SyncSignIn.redeem(link, http)).account.email)
        assertEquals(SignInOutcome.Failed(SyncError.WrongCode), SyncSignIn.redeem(link, http))
    }

    @Test
    fun signingOutRevokesOnlyThatDevice() {
        val phone = signIn()
        val tablet = signIn()
        assertNull(SyncClient(phone, http).signOut())

        assertEquals(401, send(phone, "GET").status)
        assertEquals(404, send(tablet, "GET").status)
    }

    @Test
    fun twoDevicesConvergeThroughTheServerUntilTheAccountIsDeleted() {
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

        val phone = SyncClient(signIn(), http)
        val tablet = SyncClient(signIn(), http)
        val phoneMark = assertIs<SyncOutcome.Synced>(phone.sync(phoneBox, null)).mark
        val joined = assertIs<SyncOutcome.Synced>(tablet.sync(tabletBox, null))
        val back = assertIs<SyncOutcome.Synced>(phone.sync(phoneBox, phoneMark))

        assertEquals(setOf("w1", "w2"), joined.merged!!.boxes.getValue("sw").scheduling.keys)
        assertEquals(joined.merged, back.merged)
        assertNull(tablet.deleteAccount())
        assertEquals(SyncOutcome.Failed(SyncError.SignedOut), phone.sync(phoneBox, back.mark))
    }
}

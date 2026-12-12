package net.spross.kern.sync

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.serialization.json.Json
import net.spross.kern.box.Box
import net.spross.kern.box.BoxState
import net.spross.kern.model.Rating
import net.spross.kern.store.StoredBoxes

/** Two devices of one account, syncing through a server that stores the document and checks versions. */
class SyncClientTests {

    private val server = FakeServer()
    private val base = "https://sync.example.org"

    private val origin: BoxState = Box.state((1..3).map { Box.word(it) })
        .let { Box.answered(it, "w01", Rating.Good, Box.day1) }
    private val day3 = Box.plusDays(Box.day1, 2.0)

    private fun boxes(state: BoxState) = StoredBoxes.EMPTY.with(state)

    private fun synced(outcome: SyncOutcome): SyncOutcome.Synced = assertIs<SyncOutcome.Synced>(outcome)

    private fun signedIn(outcome: SignInOutcome): SyncAccount = assertIs<SignInOutcome.SignedIn>(outcome).account

    private fun phoneAccount(): SyncAccount {
        val signIn = SyncSignIn(server, base)
        assertNull(signIn.requestCode("ada@example.org", "en"))
        return signedIn(signIn.verify("ada@example.org", server.mailed.getValue("ada@example.org")))
    }

    /** The phone signs in by mail; the tablet by the code the phone shows. */
    private fun tabletAccount(phone: SyncAccount): SyncAccount {
        val linked = assertIs<LinkOutcome.Linked>(SyncClient(phone, server).linkCode())
        return signedIn(SyncSignIn.redeem(SyncInput.link(linked.link)!!, server))
    }

    @Test
    fun twoDevicesAnsweringApartEndUpHoldingTheSameBox() {
        val phoneAccount = phoneAccount()
        val phone = SyncClient(phoneAccount, server)
        val tablet = SyncClient(tabletAccount(phoneAccount), server)
        val started = synced(phone.sync(boxes(origin), null))
        val joined = synced(tablet.sync(StoredBoxes.EMPTY, null))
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
        val phone = SyncClient(phoneAccount(), server)
        val mark = synced(phone.sync(boxes(origin), null)).mark
        server.requests = 0

        val again = synced(phone.sync(boxes(origin), mark))
        assertNull(again.merged)
        assertEquals(1, server.requests)
    }

    /** The tablet pushes between the phone's read and its write: the phone reads again and keeps both. */
    @Test
    fun aPushThatLostTheRaceIsMergedAndPushedAgain() {
        val phoneAccount = phoneAccount()
        val phone = SyncClient(phoneAccount, server)
        val mark = synced(phone.sync(boxes(origin), null)).mark
        val tablet = SyncClient(tabletAccount(phoneAccount), FakeServer(server))
        val tabletBox = boxes(Box.answered(origin, "w03", Rating.Good, day3))
        server.beforeNextPut = { synced(tablet.sync(tabletBox, null)) }

        val phoneBox = boxes(Box.answered(origin, "w02", Rating.Good, day3))
        val outcome = synced(phone.sync(phoneBox, mark))
        assertEquals(setOf("w01", "w02", "w03"), outcome.merged!!.boxes.getValue("sw").scheduling.keys)
    }

    @Test
    fun aWrongCodeSignsNobodyIn() {
        val signIn = SyncSignIn(server, base)
        signIn.requestCode("ada@example.org", "en")
        val wrong = if (server.mailed.getValue("ada@example.org") == "000000") "111111" else "000000"
        assertEquals(SignInOutcome.Failed(SyncError.WrongCode), signIn.verify("ada@example.org", wrong))
    }

    /** Deleting the account from one device signs every other one out; their boxes stay theirs. */
    @Test
    fun aDeletedAccountSignsTheOtherDeviceOut() {
        val phoneAccount = phoneAccount()
        val tablet = SyncClient(tabletAccount(phoneAccount), server)
        val mark = synced(tablet.sync(boxes(origin), null)).mark

        assertNull(SyncClient(phoneAccount, server).deleteAccount())
        assertEquals(SyncOutcome.Failed(SyncError.SignedOut), tablet.sync(boxes(origin), mark))
    }
}

/**
 * What the server's contract promises, in memory: codes by mail, tokens per device,
 * one document per account, versioned. A second instance over [shared] is a second connection to the same server.
 */
private class FakeServer(shared: FakeServer? = null) : SyncTransport {
    val mailed: MutableMap<String, String> = shared?.mailed ?: mutableMapOf()
    private val tokens: MutableMap<String, String> = shared?.tokens ?: mutableMapOf()
    private val links: MutableMap<String, String> = shared?.links ?: mutableMapOf()
    private val documents: MutableMap<String, Pair<String, ByteArray>> = shared?.documents ?: mutableMapOf()
    var requests = 0
    var beforeNextPut: (() -> Unit)? = null

    override fun send(request: SyncRequest): SyncResponse {
        requests++
        val path = "/" + request.url.substringAfter("://").substringAfter('/')
        val body = request.body?.decodeToString().orEmpty()
        when (path) {
            SyncProtocol.CODE_PATH -> {
                val ask = Json.decodeFromString(CodeRequest.serializer(), body)
                mailed[ask.email] = Random.nextInt(1_000_000).toString().padStart(6, '0')
                return answer(204)
            }
            SyncProtocol.VERIFY_PATH -> {
                val ask = Json.decodeFromString(VerifyRequest.serializer(), body)
                if (mailed[ask.email] != ask.code) return answer(401)
                return signIn(ask.email)
            }
            SyncProtocol.REDEEM_PATH -> {
                val email = links.remove(Json.decodeFromString(RedeemRequest.serializer(), body).code) ?: return answer(401)
                return signIn(email)
            }
        }
        val email = tokens[request.headers["Authorization"]?.removePrefix("Bearer ")] ?: return answer(401)
        val held = documents[email]
        return when (request.method to path) {
            "POST" to SyncProtocol.LINK_PATH -> {
                val code = SyncInput.linkCodeOf(Random.nextBytes(5))
                links[code] = email
                answer(200, Json.encodeToString(LinkCode.serializer(), LinkCode(code, 600)).encodeToByteArray())
            }
            "DELETE" to SyncProtocol.ACCOUNT_PATH -> {
                documents.remove(email)
                tokens.values.removeAll { it == email }
                answer(204)
            }
            "GET" to SyncProtocol.BOX_PATH -> when {
                held == null -> answer(404)
                request.headers["If-None-Match"] == held.first -> answer(304, etag = held.first)
                else -> answer(200, held.second, held.first)
            }
            "PUT" to SyncProtocol.BOX_PATH -> {
                beforeNextPut?.also { beforeNextPut = null }?.invoke()
                val now = documents[email]
                val fresh = request.headers["If-None-Match"] == "*" && now == null
                val current = request.headers["If-Match"]?.let { it == now?.first } == true
                if (!fresh && !current) return answer(412)
                val etag = "\"" + Random.nextLong().toULong().toString(16) + "\""
                documents[email] = etag to request.body!!
                answer(if (fresh) 201 else 204, etag = etag)
            }
            else -> answer(405)
        }
    }

    private fun signIn(email: String): SyncResponse {
        val token = "t" + Random.nextLong().toULong().toString(16)
        tokens[token] = email
        return answer(200, Json.encodeToString(SignedIn.serializer(), SignedIn(token, email)).encodeToByteArray())
    }

    private fun answer(status: Int, body: ByteArray = ByteArray(0), etag: String? = null) = SyncResponse(status, etag, body)
}

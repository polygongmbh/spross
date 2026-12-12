package net.spross.kern.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.store.BoxBackup
import net.spross.kern.store.StoredBoxes

/**
 * The requests as `docs/sync.md` writes them out, recorded off the client — what a client in
 * another language sends. A change here breaks every client written to that page.
 */
class SyncWireTest {

    private val sent = mutableListOf<SyncRequest>()

    private fun answering(vararg responses: SyncResponse): SyncTransport {
        val queue = responses.toMutableList()
        return SyncTransport { request -> sent += request; queue.removeAt(0) }
    }

    private fun SyncRequest.line(): String =
        "$method $url ${headers.toSortedMap()} ${body?.decodeToString().orEmpty()}".trim()

    @Test
    fun aSignInIsTwoJsonPostsAndATokenBack() {
        val transport = answering(
            SyncResponse(204, null, ByteArray(0)),
            SyncResponse(200, null, """{"token":"t0k","email":"ada@example.org","since":1}""".encodeToByteArray()),
        )
        val signIn = SyncSignIn(transport, "https://s.example")
        signIn.requestCode("ada@example.org", "de")
        val outcome = signIn.verify("ada@example.org", "123456")

        assertEquals(
            listOf(
                """POST https://s.example/v1/auth/code {Content-Type=application/json} {"email":"ada@example.org","language":"de"}""",
                """POST https://s.example/v1/auth/verify {Content-Type=application/json} {"email":"ada@example.org","code":"123456"}""",
            ),
            sent.map { it.line() },
        )
        assertEquals(SignInOutcome.SignedIn(SyncAccount("https://s.example", "ada@example.org", "t0k")), outcome)
    }

    /** An account with no document yet: read, find none, create it with the device's boxes as the export writes them. */
    @Test
    fun theFirstSyncCreatesTheDocumentUnderTheDeviceToken() {
        val transport = answering(SyncResponse(404, null, ByteArray(0)), SyncResponse(201, "\"v1\"", ByteArray(0)))
        SyncClient(SyncAccount("https://s.example", "ada@example.org", "t0k"), transport).sync(StoredBoxes.EMPTY, null)

        assertEquals(
            listOf(
                "GET https://s.example/v1/box {Authorization=Bearer t0k}",
                "PUT https://s.example/v1/box {Authorization=Bearer t0k, Content-Type=application/json, If-None-Match=*} " +
                    BoxBackup.encode(StoredBoxes.EMPTY),
            ),
            sent.map { it.line() },
        )
    }

    @Test
    fun aSecondDeviceRedeemsTheCodeOnTheServerItsLinkNames() {
        val transport = answering(SyncResponse(200, null, """{"token":"t1","email":"ada@example.org"}""".encodeToByteArray()))
        SyncSignIn.redeem(SyncInput.link("https://s.example/signin#ABCD-EFGH")!!, transport)

        assertEquals(
            listOf("""POST https://s.example/v1/auth/redeem {Content-Type=application/json} {"code":"ABCDEFGH"}"""),
            sent.map { it.line() },
        )
    }
}

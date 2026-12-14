package net.spross.kern.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the learner types or scans on the way in: an address, the mailed code, another device's code. */
class SyncInputTests {

    @Test
    fun anAddressIsTrimmedAndLowercased() {
        assertEquals("ada@example.org", SyncInput.email("  Ada@Example.ORG "))
    }

    @Test
    fun somethingThatIsNoAddressIsRefused() {
        assertNull(SyncInput.email("ada at example.org"))
    }

    @Test
    fun theMailedCodeReadsThroughSpacing() {
        assertEquals("123456", SyncInput.code("123 456"))
        assertNull(SyncInput.code("12345"))
    }

    @Test
    fun aScannedLinkSignsInOnTheServerItNames() {
        val code = SyncInput.linkCodeOf(byteArrayOf(1, 2, 3, 4, 5))
        assertEquals(LinkInput("https://sync.example.org", code), SyncInput.link(SyncInput.linkOf("https://sync.example.org", code)))
    }

    @Test
    fun aTypedCodeSignsInOnTheDefaultServerWhateverItsCaseAndSpacing() {
        val code = SyncInput.linkCodeOf(byteArrayOf(9, 8, 7, 6, 5))
        val typed = SyncInput.grouped(code).lowercase().replace("-", " ")
        assertEquals(SyncProtocol.DEFAULT_BASE_URL?.let { LinkInput(it, code) }, SyncInput.link(typed))
    }

    /** A link that would send the code in the clear is no link. */
    @Test
    fun aPlainHttpServerOnTheInternetIsRefused() {
        assertNull(SyncInput.link("http://sync.example.org/signin#ABCDEFGH"))
    }
}

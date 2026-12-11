package net.spross.kern.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The pairing as it travels: a scanned link, a pasted one, a code typed by hand. */
class SyncPairingTests {

    private val pairing = SyncPairing.fresh("https://sync.example.org")

    @Test
    fun aLinkPairsWithTheServerItNames() {
        assertEquals(pairing, SyncPairing.parse(pairing.link))
    }

    @Test
    fun aTypedCodePairsWithTheDefaultServerWhateverItsCaseAndSpacing() {
        val typed = pairing.code.lowercase().replace("-", " ")
        val parsed = SyncPairing.parse(typed)!!
        assertEquals(SyncProtocol.DEFAULT_BASE_URL, parsed.baseUrl)
        assertEquals(pairing.link.substringAfter('#'), parsed.link.substringAfter('#'))
    }

    @Test
    fun aMistypedSymbolIsRefused() {
        val code = pairing.code
        val at = 5
        val wrong = if (code[at] == 'A') 'B' else 'A'
        assertNull(SyncPairing.parse(code.substring(0, at) + wrong + code.substring(at + 1)))
    }

    /** A pairing that would send its token in the clear is no pairing. */
    @Test
    fun aPlainHttpServerOnTheInternetIsRefused() {
        assertNull(SyncPairing.parse("http://sync.example.org/pair#" + pairing.link.substringAfter('#')))
    }
}

package net.spross.kern.box

import kotlin.test.Test
import kotlin.test.assertEquals
import net.spross.kern.catalog.Fixture

class AreaNamingTests {
    private val naming = AreaNaming(Fixture.catalog(), "de", ownTitle = "Eigene", ownSubtitle = "Deine Wörter")

    @Test
    fun anAreaTheCatalogCannotNameStillGetsAReadableTitle() {
        assertEquals("Attic", naming.title("attic"))
    }
}

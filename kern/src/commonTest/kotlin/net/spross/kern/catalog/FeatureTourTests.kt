package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FeatureTourTests {

    @Test
    fun firstArrivalGetsTheWholeTour() {
        val page = FeatureTour.page(seen = null, current = "11.0.1")
        assertEquals(FeatureTour.all, page)
        assertFalse(page!!.isUpdate)
    }

    @Test
    fun nothingNewShowsNothing() {
        assertNull(FeatureTour.page(seen = "11.0.1", current = "11.0.1"))
        assertNull(FeatureTour.page(seen = "11.0", current = "11.0.1"))
    }

    @Test
    fun updatePastAHighlightShowsItAsNew() {
        val page = FeatureTour.page(seen = "10.9", current = "11.0.1")
        assertEquals(FeatureTourPage(isUpdate = true, highlights = FeatureHighlight.entries), page)
    }

    @Test
    fun dottedVersionsCompareNumerically() {
        assertTrue(FeatureTour.isVersion("11.10", newerThan = "11.2"))
        assertFalse(FeatureTour.isVersion("11.0", newerThan = "11.0.0"))
        assertTrue(FeatureTour.isVersion("11.0.1", newerThan = "11.0"))
    }
}

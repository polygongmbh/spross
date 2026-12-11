package net.spross.kern.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The plural line the reveal reads: the catalog's sentinels, a form, or nothing. */
class DisplayTextTest {

    @Test
    fun aPluralIsASentinelAFormOrNothing() {
        assertEquals(PluralForm.SameAsSingular, pluralForm(realization("der Lehrer", plural = "=")))
        assertEquals(PluralForm.PluralOnly, pluralForm(realization("die Eltern", plural = "only")))
        val haus = Realization("de", "das Haus", forms = listOf(TaggedForm(FormTag.PLURAL, "die Häuser")))
        assertEquals(PluralForm.Form("die Häuser"), pluralForm(haus))
        assertNull(pluralForm(realization("nyumba", plural = "")))
    }

    private fun realization(text: String, plural: String? = null) = Realization(
        lang = "de",
        text = text,
        grammar = buildMap { plural?.let { put("plural", it) } },
    )
}

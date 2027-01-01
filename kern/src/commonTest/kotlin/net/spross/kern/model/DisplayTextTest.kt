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

    @Test
    fun nounClassFormsStayOutOfAlsoLine() {
        val cl7 = FormTag.parse("7")!!
        val good = Realization("sw", "-zuri", forms = listOf(TaggedForm(cl7, "kizuri")))
        assertEquals(emptyList(), alternates(good, shown = listOf("-zuri"), forms = good.forms))
    }

    @Test
    fun pluralFormStaysOutOfAlsoLine() {
        val tunda = Realization("sw", "tunda", forms = listOf(TaggedForm(FormTag.PLURAL, "matunda")))
        assertEquals(emptyList(), alternates(tunda, shown = listOf("tunda"), forms = tunda.forms))
        val card = Card(
            id = "fruit",
            area = "food",
            kind = CardKind.Noun,
            emoji = null,
            components = emptyList(),
            seedIndex = 0,
            source = Realization("de", "Obst", teaches = listOf("Frucht")),
            target = tunda,
        )
        val details = wordDetails(card)
        assertEquals(PluralForm.Form("matunda"), details.plural)
        assertNull(details.nounClass)
        assertEquals(emptyList(), details.alternates)
        assertEquals(listOf("Frucht"), details.sourceTeaches)
        assertEquals(listOf("Obst", "Frucht"), sourceMeanings(card.source))

        val rafiki = card.copy(
            id = "friend",
            target = Realization(
                lang = "sw",
                text = "rafiki",
                grammar = mapOf("class" to "M_WA"),
                forms = listOf(TaggedForm(FormTag.PLURAL, "marafiki")),
            ),
        )
        assertEquals(NounClass.M_WA, wordDetails(rafiki).nounClass)
    }

    @Test
    fun wordDetailsKeepsFeminineAndDropsPluralForms() {
        val f = FormTag.parse("f")!!
        val fPl = FormTag.parse("f.pl")!!
        val dieb = Realization(
            lang = "de",
            text = "Dieb",
            grammar = mapOf("article" to "der"),
            forms = listOf(
                TaggedForm(FormTag.PLURAL, "Diebe", article = "die"),
                TaggedForm(f, "Diebin", article = "die"),
                TaggedForm(fPl, "Diebinnen", article = "die"),
            ),
        )
        val card = Card(
            id = "thief",
            area = "city",
            kind = CardKind.Noun,
            emoji = null,
            components = emptyList(),
            seedIndex = 0,
            source = Realization("en", "thief"),
            target = dieb,
        )
        val details = wordDetails(card)
        assertEquals(PluralForm.Form("die Diebe"), details.plural)
        assertEquals(listOf(Alternate("die Diebin", f)), details.alternates)

        val bound = card.copy(source = Realization("sw", "-ake", teaches = listOf("wake", "yake")))
        assertEquals(emptyList(), wordDetails(bound).sourceTeaches)
        assertEquals(listOf("-ake"), sourceMeanings(bound.source))
    }

    @Test
    fun noteForAndWordDetailsSwitchToTargetNoteOnceSettled() {
        val withBoth = Realization("sw", "mji", note = "Stadt vs Großstadt", targetNote = "jiji = mji mkubwa")
        assertEquals("Stadt vs Großstadt", withBoth.noteFor(settled = false))
        assertEquals("jiji = mji mkubwa", withBoth.noteFor(settled = true))
        val readerOnly = Realization("sw", "mboga", note = "Beilage")
        assertEquals("Beilage", readerOnly.noteFor(settled = true))

        val card = Card(
            id = "city",
            area = "city",
            kind = CardKind.Noun,
            emoji = null,
            components = emptyList(),
            seedIndex = 0,
            source = Realization("de", "Stadt"),
            target = withBoth,
        )
        assertEquals("Stadt vs Großstadt", wordDetails(card, settled = false).note)
        assertEquals("jiji = mji mkubwa", wordDetails(card, settled = true).note)
    }

    private fun realization(text: String, plural: String? = null) = Realization(
        lang = "de",
        text = text,
        grammar = buildMap { plural?.let { put("plural", it) } },
    )
}

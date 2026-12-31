package net.spross.kern.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NounClassTest {

    @Test
    fun singularAndPluralSettleTheClass() {
        val pairs = mapOf(
            ("mtu" to "watu") to NounClass.M_WA,
            ("mti" to "miti") to NounClass.M_MI,
            ("chakula" to "vyakula") to NounClass.KI_VI,
            ("jicho" to "macho") to NounClass.JI_MA,
            ("ua" to "maua") to NounClass.JI_MA,
            ("ukuta wa mawe" to "kuta za mawe") to NounClass.U,
            ("ugonjwa" to "magonjwa") to NounClass.U,
            ("saa ya kengele" to "saa za kengele") to NounClass.N,
        )
        for ((pair, expected) in pairs) assertEquals(expected, nounClass(pair.first, pair.second), "$pair")
    }

    /** A person agrees as M-/WA- though the plural says ma-, so the catalog's word stands over the pair's. */
    @Test
    fun theAuthoredClassStandsOverThePair() {
        assertEquals(NounClass.M_WA, nounClass(noun("rafiki", "marafiki", mapOf("class" to "M_WA"))))
    }

    @Test
    fun anUnsettledNounAndAnyOtherWordHaveNone() {
        assertNull(nounClass(noun("samaki", null, mapOf("plural" to "="))))
        assertNull(nounClass(noun("kiti", "viti").copy(kind = CardKind.Phrase)))
    }

    @Test
    fun shownNounClassHidesRegularPrefixPluralsAndKeepsExceptions() {
        assertNull(shownNounClass(noun("tunda", "matunda")))
        assertNull(shownNounClass(noun("kiti", "viti")))
        assertNull(shownNounClass(noun("ufunguo", "funguo")))
        assertEquals(NounClass.M_WA, shownNounClass(noun("rafiki", "marafiki", mapOf("class" to "M_WA"))))
        assertEquals(NounClass.M_WA, shownNounClass(noun("samaki", null, mapOf("plural" to "=", "class" to "M_WA"))))
        assertEquals(NounClass.U, shownNounClass(noun("ugonjwa", "magonjwa")))
    }

    private fun noun(text: String, plural: String?, grammar: Map<String, String> = emptyMap()) = Card(
        id = text, kind = CardKind.Noun, area = "home", emoji = null, seedIndex = 0, components = emptyList(),
        source = Realization("de", text),
        target = Realization("sw", text, grammar = grammar, forms = listOfNotNull(plural?.let { TaggedForm(FormTag.PLURAL, it) })),
    )
}

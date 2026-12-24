package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.CardKind
import net.spross.kern.model.NounClass
import net.spross.kern.model.nounClass

/** Every Swahili noun says its class the same way, so one that says none reads as an oversight. */
class NounClassLintTest {
    private val catalog get() = RealCatalog.catalog

    /** Sources disagree on these or name no class; a speaker settles them (`catalog/backlog.md`). */
    private val open = setOf(
        "police", "thirst", "noise", "cv", "spring", "fall", "coast",
        "shopping-cart", "tendon", "gland", "degree-temperature",
    )

    @Test
    fun everySwahiliNounHasItsClassOrWaitsForASpeaker() {
        val nouns = catalog.join("en", "sw").filter { it.kind == CardKind.Noun }
        assertEquals(open, nouns.filter { nounClass(it) == null }.map { it.id }.toSet())
    }

    @Test
    fun onlySwahiliNounsStateAClass() {
        for (area in catalog.areas) for (concept in area.concepts) for ((lang, words) in area.realizations) {
            if ("class" !in words[concept.slug]?.grammar.orEmpty()) continue
            assertTrue(lang == "sw" && concept.kind == CardKind.Noun, "${area.name}/$lang.json ${concept.slug}: a class on no Swahili noun")
        }
    }

    /** The class on a card leads to its row, so the sheet writes each one as the card does. */
    @Test
    fun theSheetsClassSectionNamesEveryClass() {
        val id = catalog.rulesSection("sw", "en", null, NounClass.N)
        val table = catalog.rulesSheet("sw", "en")!!.first { it.id == id }.blocks.filterIsInstance<RulesBlock.Table>().first()
        val named = table.rows.map { it.first().plain.substringBefore(" ") }
        for (nounClass in NounClass.entries) assertTrue(nounClass.label in named, "rules/sw.json: no row for ${nounClass.label}")
    }
}

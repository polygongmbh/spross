package net.spross.kern.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which form a production turn asks with: only one the target side can answer. */
class PromptFormTests {
    private val f = FormTag.FEMININE

    private fun card(source: Realization, target: Realization) = Card(
        id = "teacher", kind = CardKind.Noun, area = "school", emoji = null, seedIndex = 0,
        components = emptyList(), source = source, target = target,
    )

    private val lehrer = Realization("de", "Lehrer", forms = listOf(TaggedForm(f, "Lehrerin")))
    private val profesor = Realization("es", "profesor", forms = listOf(TaggedForm(f, "profesora")))

    private fun prompts(card: Card) =
        (0..12).map { turnPrompt(card, PresentationRole.Produce, it, arrived = false) }.toSet()

    @Test
    fun productionAsksOnlyForAFormBothSidesHave() {
        assertEquals(setOf(PromptForm("teacher", null)), prompts(card(Realization("en", "teacher"), lehrer)))
        assertTrue(PromptForm("profesora", f) in prompts(card(profesor, lehrer)))
    }

    @Test
    fun productionAsksWithEachTaughtFormInTurn() {
        val auto = Realization("de", "Auto", teaches = listOf("Wagen"))
        assertEquals(setOf(PromptForm("Auto", null), PromptForm("Wagen", null)), prompts(card(auto, Realization("sw", "gari"))))
    }
}

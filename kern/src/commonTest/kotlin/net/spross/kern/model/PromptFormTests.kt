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

    private fun prompts(card: Card, arrived: Boolean = true) =
        (0..12).map { turnPrompt(card, PresentationRole.Produce, it, arrived) }.toSet()

    @Test
    fun productionAsksOnlyForAFormBothSidesHave() {
        assertEquals(setOf(PromptForm("teacher", null)), prompts(card(Realization("en", "teacher"), lehrer)))
        assertTrue(PromptForm("profesora", f) in prompts(card(profesor, lehrer)))
    }

    @Test
    fun productionAsksWithEachTaughtFormInTurnOnceTheWordHasArrived() {
        val car = card(Realization("de", "Auto", teaches = listOf("Wagen")), Realization("sw", "gari"))
        assertEquals(setOf(PromptForm("Auto", null)), prompts(car, arrived = false))
        assertEquals(setOf(PromptForm("Auto", null), PromptForm("Wagen", null)), prompts(car))
    }

    @Test
    fun nounClassTagNeverMarksAnUninflectedCounterpart() {
        val cl7 = FormTag.parse("7")!!
        assertEquals(Counterpart("gut", null), counterpart(Realization("de", "gut"), cl7))
    }
}

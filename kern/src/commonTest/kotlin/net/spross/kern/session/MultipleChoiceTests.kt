package net.spross.kern.session

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.FormTag
import net.spross.kern.model.Realization
import net.spross.kern.model.TaggedForm

/** The tiles beside the answer: never a second right answer, never the same tile twice, always in the prompt's form. */
class MultipleChoiceTests {

    private fun pick(answer: String, candidates: List<String>) = MultipleChoice.distractors(
        MultipleChoice.Option(answer, CardKind.Noun, "kitchen"),
        candidates.map { MultipleChoice.Option(it, CardKind.Noun, "kitchen") },
        MultipleChoice.SHORTLIST,
    )

    private fun noun(id: String, de: String, dePl: String?, sw: String, swPl: String? = null) = Card(
        id = id, kind = CardKind.Noun, area = "body", emoji = null, seedIndex = 0, components = emptyList(),
        source = Realization("de", de, forms = listOfNotNull(dePl?.let { TaggedForm(FormTag.PLURAL, it) })),
        target = Realization("sw", sw, forms = listOfNotNull(swPl?.let { TaggedForm(FormTag.PLURAL, it) })),
    )

    @Test
    fun distractorsExcludeTheAnswerCaseInsensitively() {
        assertEquals(listOf("Feuer"), pick("Wasser", listOf("wasser", "Feuer", "WASSER")))
    }

    @Test
    fun distractorsAreUniqueCaseInsensitively() {
        val picked = pick("Hund", listOf("Katze", "katze", "Maus"))
        assertEquals(2, picked.size)
        assertEquals(setOf("Katze", "Maus"), picked.toSet())
    }

    @Test
    fun citationPromptNeverOffersInflectedFormsOnTiles() {
        val throat = noun("throat", "Hals", "Hälse", "koo", "makoo")
        val paper = noun("paper", "Papier", "Papiere", "karatasi")
        val decade = noun("decade", "Jahrzehnt", "Jahrzehnte", "muongo")
        val present = noun("present", "Gegenwart", null, "sasa")
        val cards = listOf(throat, paper, decade, present)
        for (reviews in 0..5) {
            val pool = ChoicePool(cards, cards.associate { it.id to reviews }, emptySet(), emptyMap())
            val choices = pool.question(throat, meaningSide = true, alsoRight = emptySet(), random = Random(0))
            assertEquals("Hals", choices.answer)
            assertEquals(setOf("Hals", "Papier", "Jahrzehnt", "Gegenwart"), choices.options.toSet())
        }
    }

    @Test
    fun inflectedPromptMatchesAnswerAndPrefersInflectedDistractors() {
        val throat = noun("throat", "Hals", "Hälse", "koo", "makoo")
        val paper = noun("paper", "Papier", "Papiere", "karatasi")
        val decade = noun("decade", "Jahrzehnt", "Jahrzehnte", "muongo")
        val table = noun("table", "Tisch", "Tische", "meza")
        val present = noun("present", "Gegenwart", null, "sasa")
        val cards = listOf(throat, paper, decade, table, present)
        val pool = ChoicePool(cards, cards.associate { it.id to 4 }, emptySet(), emptyMap())
        val answer = pool.own(meaningSide = true, throat, FormTag.PLURAL)
        assertEquals("Hälse", answer.text)
        val ranked = MultipleChoice.distractors(
            answer,
            pool.candidates(meaningSide = true, throat.id, emptySet(), FormTag.PLURAL),
            limit = MultipleChoice.PER_QUESTION,
        )
        assertEquals(setOf("Papiere", "Jahrzehnte", "Tische"), ranked.toSet())
    }

    @Test
    fun boundStemStillStandsAsARealFormOnTiles() {
        val your = Card(
            id = "your", kind = CardKind.Adjective, area = "pronouns", emoji = null, seedIndex = 0, components = emptyList(),
            source = Realization("de", "dein"),
            target = Realization("sw", "-ako", forms = listOf(TaggedForm(FormTag.parse("1")!!, "wako"), TaggedForm(FormTag.parse("5")!!, "lako"))),
        )
        val pool = ChoicePool(listOf(your), mapOf("your" to 2), emptySet(), emptyMap())
        val answer = pool.own(meaningSide = false, your).text
        assertTrue(answer == "wako" || answer == "lako", "expected an agreeing form, got $answer")
    }
}

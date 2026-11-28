package net.spross.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.model.Gender
import net.spross.kern.model.Realization

/**
 * The article device: where the article on a card comes from and what of the text it tints.
 * Which gender a word carries is kern's (`Realization.gender`) and tested there.
 */
class ArticleColorTest {

    private fun noun(lang: String, text: String, article: String? = null) = Realization(
        lang = lang,
        text = text,
        grammar = article?.let { mapOf("article" to it) } ?: emptyMap(),
    )

    /** The article is the grammar's, so a multi-word noun tints its article and nothing more. */
    @Test
    fun theArticleComesFromGrammarNotFromTheFirstWord() {
        val toothpaste = ThemeLight.articleColoredText(noun("es", "pasta de dientes", "la"))
        assertEquals("la pasta de dientes", toothpaste.text)
        assertEquals(listOf(0 to 2), toothpaste.spanStyles.map { it.start to it.end })
        assertEquals(ThemeLight.genderTint(Gender.Feminine), toothpaste.spanStyles.single().item.color)
    }

    /** The join is kern's `articledForm`: an elided article writes onto its noun. */
    @Test
    fun anElidedArticleWritesOntoItsNoun() {
        val water = ThemeLight.articleColoredText(noun("it", "acqua", "l'"))
        assertEquals("l'acqua", water.text)
        assertEquals(listOf(0 to 2), water.spanStyles.map { it.start to it.end })
    }

    @Test
    fun aGenderlessTargetRendersTheTextAndNothingElse() {
        val house = ThemeLight.articleColoredText(noun("sw", "nyumba"))
        assertEquals("nyumba", house.text)
        assertTrue(house.spanStyles.isEmpty())
    }
}

package net.spross.kern.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The article → gender rule every surface reads from kern. */
class ArticleTests {

    @Test
    fun aCollidingFormResolvesByLanguageAloneOrNotAtAll() {
        assertEquals(Gender.Masculine, articleGender("le", "fr"))
        assertEquals(Gender.Feminine, articleGender("le", "it"))
        assertNull(articleGender("le"))
    }

    private fun noun(lang: String, article: String, gender: String? = null) = Realization(
        lang = lang, text = "x",
        grammar = mapOf("article" to article) + (gender?.let { mapOf("gender" to it) } ?: emptyMap()),
    )

    @Test
    fun theAuthoredGenderOutranksTheArticle() {
        assertEquals(Gender.Feminine, noun("es", "el", gender = "f").gender) // el agua
        assertEquals(Gender.Masculine, noun("es", "el").gender) // nothing authored: the article's
    }
}

package net.spross.kern.catalog

import net.spross.kern.model.Gender
import net.spross.kern.model.NounClass
import net.spross.kern.model.PluralForm
import net.spross.kern.session.Question
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class RulesSheetTest {
    private val sheet = """
        { "sections": [
          { "id": "gender", "title": { "de": "Zwei Genus", "en": "Two genders" },
            "blocks": [
              { "kind": "text", "text": { "de": "{m:le} maskulin, **un**", "en": "{m:le} masculine, **un**" } },
              { "kind": "bullets", "items": [
                { "uk": "своє", "en": "own" },
                { "de": "nur deutsch" } ] } ] },
          { "id": "plural", "topics": ["plural", "plural-only"], "title": { "en": "Plural" },
            "blocks": [ { "kind": "table", "rows": [ [ { "en": "+ s" }, "la tasse → les tasse**s**" ] ] } ] },
          { "id": "german-only", "title": { "de": "Nur deutsch" },
            "blocks": [ { "kind": "text", "text": { "de": "nur deutsch" } } ] } ] }
    """.trimIndent()

    private fun catalog(text: String = sheet) = Catalog.load(MapCatalogSource(Fixture.files + ("rules/uk.json" to text)))

    @Test
    fun markupBecomesSpans() {
        val line = (catalog().rulesSheet("uk", "en")!!.first().blocks.first() as RulesBlock.Text).line
        assertEquals(
            listOf(RulesSpan("le", gender = Gender.Masculine), RulesSpan(" masculine, "), RulesSpan("un", bold = true)),
            line.spans,
        )
    }

    @Test
    fun aWordingFallsToTheLearnedLanguageThenEnglishAndIsLeftOutWithNeither() {
        val bySw = catalog().rulesSheet("uk", "sw")!!
        assertEquals(listOf("gender", "plural"), bySw.map { it.id })
        assertEquals(listOf("своє"), (bySw.first().blocks[1] as RulesBlock.Bullets).items.map { it.plain })
        assertEquals("Two genders", bySw.first().title)
        assertEquals(listOf("своє", "nur deutsch"), (catalog().rulesSheet("uk", "de")!!.first().blocks[1] as RulesBlock.Bullets).items.map { it.plain })
    }

    @Test
    fun aPluralMarkOpensTheSectionCarryingItsTopic() {
        assertEquals("plural", catalog().rulesSection("uk", "en", PluralForm.Form("les yeux"), null))
        assertNull(catalog().rulesSection("uk", "en", PluralForm.SameAsSingular, null))
        assertNull(catalog().rulesSection("de", "en", PluralForm.Form("Tassen"), null))
    }

    /** A class outranks the plural beside it, and opens its section on a noun with no plural at all. */
    @Test
    fun aNounClassOpensItsOwnSection() {
        val classed = catalog(sheet.replace("\"id\": \"gender\",", "\"id\": \"classes\", \"topics\": [\"noun-class\"],"))
        assertEquals("classes", classed.rulesSection("uk", "en", PluralForm.Form("viti"), NounClass.KI_VI))
        assertEquals("classes", classed.rulesSection("uk", "en", null, NounClass.U))
    }

    @Test
    fun anElidedArticleOpensTheGenderRulesSection() {
        val gendered = catalog(sheet.replace("\"id\": \"gender\",", "\"id\": \"gender\", \"topics\": [\"genus-marker\", \"elision\"],"))
        assertEquals("gender", gendered.elidedGenderRulesSection("uk", "en"))
        assertEquals(
            Gender.Feminine,
            Question.Side("eau", "fr", Question.Form.Word, article = "l'", gender = Gender.Feminine).elidedGender,
        )
        assertNull(Question.Side("table", "fr", Question.Form.Word, article = "la", gender = Gender.Feminine).elidedGender)
        assertNull(Question.Side("élève", "fr", Question.Form.Word, article = "l'", gender = null).elidedGender)
    }

    @Test
    fun malformedContentFailsTheLoad() {
        for (broken in listOf(sheet.replace("plural-only", "plural-ish"), sheet.replace("**un**", "**un"), sheet.replace("{m:le}", "{x:le}"))) {
            assertFailsWith<CatalogFormatException> { catalog(broken) }
        }
    }
}

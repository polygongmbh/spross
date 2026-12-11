package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.catalog.AtlasCountryEntry
import net.spross.kern.catalog.AtlasLanguageEntry
import net.spross.kern.catalog.CountryDrillContent
import net.spross.kern.catalog.CountryName
import net.spross.kern.catalog.LanguageName
import net.spross.kern.catalog.NationalityName

/**
 * The ladder and the task shapes, on a hand-built atlas: three tiers, a country speaking
 * two languages, and a language spoken in two countries — the situations the real catalog
 * will keep reshuffling while these rules stay put.
 */
class CountryDrillTests {

    private fun language(code: String, tier: Int, source: String, target: String) = AtlasLanguageEntry(
        code = code,
        tier = tier,
        source = LanguageName(name = source, inForm = "in $source"),
        target = LanguageName(name = target, inForm = "in $target"),
    )

    private fun country(
        slug: String,
        tier: Int,
        languages: List<String>,
        source: String,
        target: String,
        sourceAccepts: List<String> = emptyList(),
    ) = AtlasCountryEntry(
        slug = slug,
        flag = "🏳",
        tier = tier,
        languages = languages,
        source = CountryName(text = source, accepts = sourceAccepts,
                             nationality = NationalityName("$source-person")),
        target = CountryName(text = target, nationality = NationalityName("$target-person")),
    )

    /** A de→sw profile: tier 1 is its own, tier 2 the neighbor, tier 3 two Sprossen out. */
    private val content = CountryDrillContent(
        source = "de",
        target = "sw",
        countries = listOf(
            country("homeland", 1, listOf("de"), "Deutschland", "Ujerumani"),
            country("second-home", 1, listOf("de", "fr"), "Österreich", "Austria"),
            country("islands", 1, listOf("sw"), "Kenia", "Kenya"),
            country("neighbor", 2, listOf("es"), "Spanien", "Uhispania"),
            country("far", 3, listOf("fr"), "Frankreich", "Ufaransa"),
        ),
        languages = listOf(
            language("de", 1, "Deutsch", "Kijerumani"),
            language("sw", 1, "Suaheli", "Kiswahili"),
            language("es", 2, "Spanisch", "Kihispania"),
            language("fr", 3, "Französisch", "Kifaransa"),
        ),
    )

    private val home = setOf("homeland", "second-home", "islands")

    /** Tier 1 is derived, not authored: exactly the rows carrying the profile's languages. */
    @Test
    fun sprosseOneAsksOnlyTheProfilesOwnCountriesByName() {
        val tasks = CountryDrill.tasks(content, 1)
        assertEquals(setOf(CountryTaskKind.CountryName), tasks.map { it.kind }.toSet())
        assertEquals(home, tasks.map { it.id }.toSet())
    }

    /** A ceiling the content does not reach is not an empty Sprosse: the pool widens until something stands. */
    @Test
    fun noSprosseIsLeftWithoutAQuestion() {
        val shallow = content.copy(
            countries = content.countries.filter { it.tier <= 1 },
            languages = content.languages.filter { it.tier <= 1 },
        )
        for (sprosse in 1..CountryDrill.MAX_SPROSSE + 1) {
            assertTrue(CountryDrill.tasks(shallow, sprosse).isNotEmpty(), "Sprosse $sprosse has no question")
        }
        val gapped = content.copy(countries = content.countries.filter { it.tier != 1 })
        assertEquals(setOf("neighbor"), CountryDrill.tasks(gapped, 1).map { it.id }.toSet())
    }

    /**
     * A name both languages spell alike is no question: the prompt would be the answer.
     * Accents do not make two names ("Peru"/"Perú"), and a form the other side accepts counts as the same name.
     */
    @Test
    fun aCountryBothLanguagesCallTheSameIsNotAskedByName() {
        val twinned = content.copy(
            countries = content.countries + listOf(
                country("accented", 1, listOf("de"), "Peru", "Perú"),
                country("variant-match", 1, listOf("de"), "die Schweiz", "Schweiz",
                        sourceAccepts = listOf("Schweiz")),
            ),
        )
        assertEquals(home, CountryDrill.tasks(twinned, 1).map { it.id }.toSet())
    }

    private fun sprosseAsking(kind: CountryTaskKind) =
        (1..CountryDrill.MAX_SPROSSE).first { kind in CountryDrill.kinds(it) }

    /** Every language of a country answers it, and every country a language reaches. */
    @Test
    fun aQuestionWithSeveralRightAnswersAcceptsEachOfThem() {
        val spokenIn = assertNotNull(
            CountryDrill.tasks(content, sprosseAsking(CountryTaskKind.SpokenIn)).firstOrNull {
                it.kind == CountryTaskKind.SpokenIn && it.id == "second-home"
            },
        )
        assertContains(spokenIn.accepted, "Kijerumani")
        assertContains(spokenIn.accepted, "Kifaransa")
        val spokenWhere = assertNotNull(
            CountryDrill.tasks(content, sprosseAsking(CountryTaskKind.SpokenWhere)).firstOrNull {
                it.kind == CountryTaskKind.SpokenWhere && it.id == "de"
            },
        )
        assertContains(spokenWhere.accepted, "Ujerumani")
        assertContains(spokenWhere.accepted, "Austria")
    }

    /** Reverse is a direction, not another ladder: the same pool, asked the other way. */
    @Test
    fun reverseSwapsThePromptAndTheAcceptedSide() {
        val forward = CountryDrill.tasks(content, 1).first { it.id == "homeland" }
        val back = CountryDrill.tasks(content, 1, reverse = true).first { it.id == "homeland" }
        assertEquals("Deutschland", forward.promptText)
        assertContains(forward.accepted, "Ujerumani")
        assertEquals("Ujerumani", back.promptText)
        assertContains(back.accepted, "Deutschland")
    }
}

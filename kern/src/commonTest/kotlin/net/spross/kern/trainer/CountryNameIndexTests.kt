package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import net.spross.kern.catalog.AtlasCountryEntry
import net.spross.kern.catalog.AtlasLanguageEntry
import net.spross.kern.catalog.CountryDrillContent
import net.spross.kern.catalog.CountryName
import net.spross.kern.catalog.LanguageName
import net.spross.kern.catalog.NationalityName
import net.spross.kern.model.LanguageInfo
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.Match

/**
 * The country drill's refusal check, on the atlas's real confusable shape: Switzerland and
 * Sweden are one edit apart in Swahili (`Uswisi`/`Uswidi`).
 */
class CountryNameIndexTests {

    private val content = CountryDrillContent(
        source = "de",
        target = "sw",
        countries = listOf(
            entry("switzerland", "🇨🇭", "die Schweiz", "Schweizer", "Uswisi", "Waswisi"),
            entry("sweden", "🇸🇪", "Schweden", "Schweden", "Uswidi", "Waswidi"),
            entry("spain", "🇪🇸", "Spanien", "Spanier", "Uhispania", "Wahispania"),
        ),
        languages = listOf(
            AtlasLanguageEntry(
                code = "sv",
                tier = 2,
                source = LanguageName("Schwedisch", "auf Schwedisch"),
                target = LanguageName("Kiswidi", "kwa Kiswidi"),
            ),
        ),
    )

    private val config = CountryDrillRunConfig(
        content = content,
        reverse = false,
        fast = false,
        normalizer = AnswerNormalizer.drill(
            LanguageInfo(code = "sw", name = "Kiswahili", englishName = "Swahili", flag = "🇹🇿"),
        ),
    )

    @Test
    fun anotherCountrysNameIsRefusedAndNamedByItsPromptSide() {
        val match = CountryDrillRun.grade("Uswidi", countryTask(), config)
        assertIs<Match.OtherWord>(match)
        assertEquals("Uswidi", match.word)
        assertEquals(listOf("Schweden"), match.meanings)
    }

    @Test
    fun aFumbleNamingNoEntryStaysATypo() {
        assertIs<Match.Typo>(CountryDrillRun.grade("Uswiisi", countryTask(), config))
    }

    private fun countryTask() = CountryDrillTask(
        kind = CountryTaskKind.CountryName,
        id = "switzerland",
        promptText = "die Schweiz",
        promptEmoji = "🇨🇭",
        accepted = listOf("Uswisi"),
        display = "Uswisi",
        gloss = null,
    )

    private fun entry(
        slug: String,
        flag: String,
        de: String,
        dePeople: String,
        sw: String,
        swPeople: String,
    ) = AtlasCountryEntry(
        slug = slug,
        flag = flag,
        tier = 1,
        languages = emptyList(),
        source = CountryName(text = de, nationality = NationalityName(dePeople)),
        target = CountryName(text = sw, nationality = NationalityName(swPeople)),
    )
}

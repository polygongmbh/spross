package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import net.spross.kern.catalog.Fixture
import net.spross.kern.model.LanguageInfo
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.Match

/**
 * The collision check on the drill grader: a slip the typo budget accepts is refused
 * when it NAMES a different value, and only then — the disjointness rule pinned from
 * both sides ([otherNumber]).
 */
class DrillGradingTests {

    @Test
    fun aBareTwinIsRefusedAndNamed() {
        val match = grade("es", "setenta", listOf("sesenta"))
        assertIs<Match.OtherWord>(match)
        assertEquals("setenta", match.word)
        assertEquals(listOf("70"), match.meanings)
    }

    @Test
    fun aCompoundAboveTheIndexedBandIsRefusedThroughItsDifferingWord() {
        // 178 sits above the indexed cardinals, so the whole answer names nothing and
        // the positional probe carries it: the word that differs is 70 where 60 was owed.
        val match = grade("es", "ciento setenta y ocho", listOf("ciento sesenta y ocho"))
        assertIs<Match.OtherWord>(match)
        assertEquals("setenta", match.word)
        assertEquals(listOf("70"), match.meanings)
    }

    @Test
    fun aFumbleNamingNothingStaysATypo() {
        assertIs<Match.Typo>(grade("es", "sesemta", listOf("sesenta")))
    }

    @Test
    fun anAcceptedSpellingStaysExactBeforeTheCheckCanRun() {
        // Both twins accepted: the Exact arm wins, so the check never sees the pair.
        assertEquals(Match.Exact, grade("es", "setenta", listOf("sesenta", "setenta")))
    }

    private fun grade(language: String, input: String, accepted: List<String>): Match {
        val info = Fixture.catalog().languages[language]
            ?: LanguageInfo(language, language, language, "🏳️")
        val normalizer = AnswerNormalizer.drill(info)
        return gradeDrillAnswer(
            input = input,
            accepted = accepted,
            display = accepted.first(),
            language = language,
            cardId = "drill",
            normalizer = normalizer,
            index = NumberReadingIndex(language, normalizer),
        )
    }
}

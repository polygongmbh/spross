package net.spross.kern.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.spross.kern.catalog.Fixture
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.LanguageInfo
import net.spross.kern.model.Rating
import net.spross.kern.model.Realization

/**
 * Produce-answer grading, configured from the catalog fixture's `languages.json`
 * (articles + verb prefixes) and exercised on joined fixture cards where possible.
 */
class AnswerNormalizerTests {
    private val catalog = Fixture.catalog()
    private val de = AnswerNormalizer(catalog.languages.getValue("de"))
    private val en = AnswerNormalizer(catalog.languages.getValue("en"))
    private val sw = AnswerNormalizer(catalog.languages.getValue("sw"))
    private val uk = AnswerNormalizer(catalog.languages.getValue("uk"))

    /**
     * German carrying the digraphs the shipping `languages.json` lists.
     * The fixture's own entry omits them deliberately:
     * folding `ü`→`ue` lengthens a word before the typo budget measures it.
     */
    private val deDigraphs = AnswerNormalizer(
        catalog.languages.getValue("de")
            .copy(diacriticDigraphs = mapOf("ä" to "ae", "ö" to "oe", "ü" to "ue")),
    )

    /** Accent-rich languages the fixture catalog never joins; only their grading is at stake. */
    private val fr = AnswerNormalizer(
        LanguageInfo(
            code = "fr", name = "Français", englishName = "French", flag = "🇫🇷",
            articles = listOf("le", "la", "les", "l'", "un", "une"),
        ),
    )
    private val es = AnswerNormalizer(
        LanguageInfo(
            code = "es", name = "Español", englishName = "Spanish", flag = "🇪🇸",
            articles = listOf("el", "la", "los", "las", "un", "una"),
        ),
    )
    private val it = AnswerNormalizer(
        LanguageInfo(
            code = "it", name = "Italiano", englishName = "Italian", flag = "🇮🇹",
            articles = listOf("il", "lo", "la", "l'", "i", "gli", "le", "un", "uno", "una"),
        ),
    )

    private val deToSw = catalog.join("de", "sw")
    private val deToEn = catalog.join("de", "en")
    private val deToUk = catalog.join("de", "uk")
    private val swToDe = catalog.join("sw", "de")

    private fun joined(cards: List<Card>, id: String): Card = cards.first { it.id == id }

    private fun card(
        lang: String,
        text: String,
        kind: CardKind = CardKind.Noun,
        grammar: Map<String, String> = emptyMap(),
        teaches: List<String> = emptyList(),
        accepts: List<String> = emptyList(),
    ): Card = Card(
        id = "test/x", kind = kind, area = "test", emoji = null, seedIndex = 0,
        components = emptyList(),
        source = Realization(lang = "xx", text = "prompt"),
        target = Realization(lang = lang, text = text, teaches = teaches, accepts = accepts, grammar = grammar),
    )

    /** Each rule that folds a spelling away, one case apiece. */
    @Test
    fun spellingThatCarriesNoMeaningFoldsAway() {
        assertEquals("spülmaschine", de.normalize("  Die Spülmaschine! "))
        assertEquals(de.normalize("Email"), de.normalize("E-Mail"))
        assertEquals("guten morgen", de.normalize("Guten   Morgen"))
        assertEquals("ja genau", de.normalize("ja — genau"))
        assertEquals(uk.normalize("ім'я"), uk.normalize("ім’я"))
    }

    @Test
    fun acceptedSetSpansTextTeachesAndAccepts() {
        val mouse = joined(deToUk, "mouse") // "миша" + synonym "мишеня" + variant "мишка"
        assertTrue(uk.matches("мишеня", mouse))
        assertTrue(uk.matches("мишка", mouse))
    }

    @Test
    fun anUnstressedAnswerMatchesAStressMarkedTargetExactly() {
        assertEquals(Match.Exact, uk.evaluate("північ", card("uk", "пі́вніч")))
    }

    @Test
    fun verbPrefixOptionalOnBothSides() {
        assertEquals(Match.Exact, sw.evaluate("pika", joined(deToSw, "cook"))) // "kupika"
        assertEquals(Match.Exact, sw.evaluate("kupika", card("sw", "pika", kind = CardKind.Verb)))
        assertEquals(Match.Exact, en.evaluate("cook", joined(deToEn, "cook"))) // "to cook"
    }

    @Test
    fun typoToleranceScalesWithLength() {
        val kuehlschrank = card("de", "Kühlschrank", grammar = mapOf("article" to "der"))
        // corrected carries the catalog spelling, never the lowercased comparison form
        assertEquals(Match.Typo("Kühlschrank"), de.evaluate("Kuhlschrank", kuehlschrank))
        assertEquals(Match.Wrong, de.evaluate("Spilmoskina", card("de", "Spülmaschine")))
        assertEquals(Match.Wrong, sw.evaluate("mto", card("sw", "mtu"))) // a short word is exact-only
    }

    /** A full ASCII spelling of a letter folds without spending the typo budget. */
    @Test
    fun asciiSpellingsOfALetterFold() {
        assertEquals(Match.Exact, de.evaluate("heissen", card("de", "heißen", kind = CardKind.Verb)))
        assertEquals(Match.Exact, deDigraphs.evaluate("Kueche", card("de", "Küche")))
    }

    /** A dropped accent is a slip even on a short word; a letter that only looks accented is not. */
    @Test
    fun aDroppedAccentIsATypoButADifferentLetterIsNot() {
        assertEquals(Match.Typo("où"), fr.evaluate("ou", card("fr", "où")))
        assertEquals(Match.Wrong, es.evaluate("ano", card("es", "año")))
    }

    @Test
    fun articleMismatchDemotesToTypoOnlyWithGenderGrammar() {
        val waiter = joined(swToDe, "waiter") // "Kellner", gender "der"
        assertEquals(Match.Exact, de.evaluate("der Kellner", waiter))
        assertEquals(Match.Exact, de.evaluate("Kellner", waiter)) // missing article stays exact
        assertEquals(Match.Typo("Kellner", "der Kellner"), de.evaluate("die Kellner", waiter))
    }

    /** A `teaches` entry is another word whose article the catalog does not know. */
    @Test
    fun aTaughtAlternatesOwnArticleNeverDemotes() {
        val vaccine = card("it", "vaccino", grammar = mapOf("article" to "il"), teaches = listOf("vaccinazione"))
        assertEquals(Match.Exact, it.evaluate("la vaccinazione", vaccine))
    }

    @Test
    fun aMistypedLeadingArticleIsTypoNotFailure() {
        val zug = card("de", "Zug")
        assertEquals(Match.Typo("Zug"), de.evaluate("de Zug", zug)) // "de" is one slip from "der"
        assertEquals(Match.Wrong, de.evaluate("grosses Zug", zug)) // long stray word: not forgiven
    }

    /**
     * A drill grades every word, because in a clock reading every word names WHICH time it is:
     * no stray leading word is peeled, and the authored article is required.
     */
    @Test
    fun drillGradingReadsEveryWord() {
        val drill = AnswerNormalizer(catalog.languages.getValue("de"), articleLeniency = false)
        assertEquals(Match.Wrong, drill.evaluate("fünf vor halb sieben", card("de", "halb sieben", kind = CardKind.Phrase)))
        val zug = card("de", "der Zug") // synthetic drill card: no gender grammar
        assertEquals(Match.Exact, drill.evaluate("der Zug", zug))
        assertEquals(Match.Wrong, drill.evaluate("die zug", zug))
    }

    @Test
    fun aPhraseMatchesWithoutItsLeadingArticleOrEllipsis() {
        assertEquals(Match.Exact, de.evaluate("Kühlschrank ist leer", card("de", "Der Kühlschrank ist leer.", kind = CardKind.Phrase)))
        assertEquals(Match.Exact, uk.evaluate("Мене звуть", card("uk", "Мене звуть …", kind = CardKind.Phrase)))
    }

    /** One budget over the whole answer, but one digit off is another number. */
    @Test
    fun theBudgetSpansTheWholeAnswerButNeverADigit() {
        val drill = AnswerNormalizer.drill(catalog.languages.getValue("sw"))
        val date = card("sw", "tarehe tano Agosti", kind = CardKind.Phrase)
        assertEquals(Match.Typo("tarehe tano Agosti"), drill.evaluate("tarehe tano augusti", date))
        val train = card("de", "Der Zug fährt um 18:05 Uhr ab.", kind = CardKind.Phrase)
        assertEquals(Match.Wrong, de.evaluate("Der Zug fährt um 18:06 Uhr ab.", train))
    }

    @Test
    fun decomposedUnicodeAndArticleInsideSynonymConverge() {
        val door = joined(swToDe, "door") // NFD "Tür", synonym "die  Türe"
        assertEquals(Match.Exact, de.evaluate("Tür", door))
        assertEquals(Match.Exact, de.evaluate("die Türe", door))
    }

    @Test
    fun producedRatingIsTheOneRuleEveryPlatformShares() {
        assertEquals(Rating.Good, Match.Exact.producedRating())
        assertEquals(Rating.Hard, Match.Typo("Kühlschrank").producedRating())
        // No rating of its own: routes through reveal, where the retype or give-up decides it.
        assertEquals(null, Match.Wrong.producedRating())
    }

    @Test
    fun blankIsEveryKindOfWhitespace() {
        // Swift's `.whitespaces` stops short of newlines, so a field holding one offered Check and met an inert submit.
        assertEquals(true, AnswerNormalizer.isBlankAnswer(" \n "))
        assertEquals(false, AnswerNormalizer.isBlankAnswer(" a "))
    }
}

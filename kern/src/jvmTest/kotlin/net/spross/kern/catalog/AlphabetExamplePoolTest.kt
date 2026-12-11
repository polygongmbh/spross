package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The catalog sweep behind a gap question, over the SHIPPING alphabets.
 *
 * The whole correctness argument of the sweep is that it only ever runs where the glyph
 * string identifies the row's sound on its own, so these are rules about WHICH rows may
 * mine and what a mined word has to be — never a pinned word list, which every catalog
 * edit would break for no reason.
 */
class AlphabetExamplePoolTest {
    private val catalog get() = RealCatalog.catalog
    private val languages get() = catalog.languages.keys.filter { catalog.alphabet(it) != null }

    /** Kern asks this of every candidate before it prompts; nothing may reach it and fail. */
    @Test
    fun everyMinedWordCutsExactlyOneGap() {
        forEachRow { lang, entry ->
            for (example in catalog.alphabetExamples(entry, lang)) {
                assertNotNull(
                    entry.gapWord(example.text),
                    "alphabet/$lang ${entry.ref}: \"${example.text}\" cuts no gap",
                )
            }
        }
    }

    /** The bar itself: a row whose glyph does not decide its own sound gets ONE word, the one a human chose. */
    @Test
    fun aRowThatCannotBeSweptKeepsItsOneAuthoredWord() {
        forEachRow { lang, entry ->
            if (catalog.alphabet(lang)!!.minesExamples(entry)) return@forEachRow
            assertTrue(
                catalog.alphabetExamples(entry, lang).size <= 1,
                "alphabet/$lang ${entry.ref}: swept despite being position-bound",
            )
        }
    }

    /**
     * And the other half: the sweep has to actually reach the rows it exists for, or the
     * drill quietly goes back to asking the same word all evening with every gate green.
     */
    @Test
    fun aPlainDigraphDrawsFromTheWholeCatalog() {
        val sch = assertNotNull(catalog.alphabet("de")?.entry("sch"), "de sch went missing")
        assertTrue(catalog.alphabetExamples(sch, "de").size >= 5, "de sch: too few words to gap")
    }

    private fun forEachRow(action: (lang: String, entry: AlphabetEntry) -> Unit) {
        assertTrue(languages.isNotEmpty(), "no alphabets loaded")
        for (lang in languages) {
            for (entry in catalog.alphabet(lang)!!.entries) {
                if (entry.kind == AlphabetKind.Letter || entry.kind == AlphabetKind.Rule) continue
                action(lang, entry)
            }
        }
    }
}

package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.catalog.Alphabet
import net.spross.kern.catalog.AlphabetEntry
import net.spross.kern.catalog.AlphabetKind
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.catalog.alphabet
import net.spross.kern.catalog.alphabetExamples
import net.spross.kern.catalog.letterRecordingPath
import net.spross.kern.model.Language

/**
 * The drill run against the SHIPPING alphabets — rules only, never a pinned draw:
 * every question the content yields can be answered, whatever the next content edit brings.
 */
class RealCatalogLetterDrillTest {
    private val catalog get() = RealCatalog.catalog
    private val languages = listOf("uk", "de")

    /** `promptableRefs` with every voice installed — the widest set the app can hand in. */
    private fun promptableRefs(lang: Language, alphabet: Alphabet): List<String> =
        alphabet.entries.filter { entry ->
            if (!entry.drill || entry.kind == AlphabetKind.Rule) {
                false
            } else if (entry.kind == AlphabetKind.Letter) {
                entry.name != null || catalog.letterRecordingPath(lang, entry.glyph) != null
            } else {
                examples(lang)(entry).isNotEmpty()
            }
        }.map { it.ref }

    /**
     * The example resolver with nothing filtered out: the whole pool, plus the escape
     * hatch where it is empty.
     */
    private fun examples(lang: Language): (AlphabetEntry) -> List<LetterDrill.AlphabetExampleWord> = { entry ->
        catalog.alphabetExamples(entry, lang)
            .map { LetterDrill.AlphabetExampleWord(it.text, it.slug) }
            .ifEmpty { listOfNotNull(entry.exampleText?.let { LetterDrill.AlphabetExampleWord(it, null) }) }
    }

    private fun draws(lang: Language, sprosse: Int, count: Int = 120): List<LetterDrillTask> {
        val alphabet = assertNotNull(catalog.alphabet(lang), "no $lang alphabet is authored")
        val refs = promptableRefs(lang, alphabet)
        assertTrue(refs.size >= 5, "$lang: only ${refs.size} promptable entries")
        val rng = Random(sprosse * 1000 + lang.hashCode())
        var avoid: String? = null
        var avoidWord: String? = null
        return (1..count).map {
            assertNotNull(
                LetterDrill.sample(alphabet, examples(lang), sprosse, refs, avoid, avoidWord, emptySet(), rng),
            ).also {
                avoid = it.answerRef
                avoidWord = it.promptText
            }
        }
    }

    /** Every question has something to say and accepts the glyph it asks for. */
    @Test
    fun everyQuestionCanBeAnswered() {
        for (lang in languages) {
            val alphabet = assertNotNull(catalog.alphabet(lang))
            for (sprosse in 1..LetterDrill.MAX_SPROSSE_WITHOUT_DICTATION) {
                for (task in draws(lang, sprosse)) {
                    val entry = assertNotNull(alphabet.entry(task.answerRef), "$lang: unknown ref")
                    assertTrue(task.promptText.isNotBlank(), "$lang: ${entry.ref} would be spoken as nothing")
                    assertEquals(listOf(entry.glyph), task.accepted)
                }
            }
        }
    }

    @Test
    fun everyGapBlanksExactlyOneGrapheme() {
        for (lang in languages) {
            for (sprosse in 1..LetterDrill.MAX_SPROSSE_WITHOUT_DICTATION) {
                for (task in draws(lang, sprosse)) {
                    val gap = task.gapText ?: continue
                    assertEquals(1, gap.count { it == '＿' }, "$lang: ${task.answerRef} gapped \"$gap\"")
                }
            }
        }
    }

    @Test
    fun noTileEverLeaksOrRepeatsTheAnswer() {
        for (lang in languages) {
            for (sprosse in 1..5) {
                for (task in draws(lang, sprosse)) {
                    val tiles = assertNotNull(task.choices, "$lang Sprosse $sprosse: a choice format needs tiles")
                    assertEquals(tiles.distinct(), tiles, "$lang: repeated tile in $tiles")
                    // Same-glyph siblings (the three de `ch` rows) can never share a question.
                    assertEquals(
                        1,
                        tiles.count { it.equals(task.display, ignoreCase = true) },
                        "$lang: ${task.answerRef} offers its own glyph twice — $tiles",
                    )
                }
            }
        }
    }

    @Test
    fun aHeardNameNeverOffersTwoTilesThatSoundAlike() {
        for (lang in languages) {
            val alphabet = assertNotNull(catalog.alphabet(lang))
            for (sprosse in 1..5) {
                for (task in draws(lang, sprosse)) {
                    if (task.gapText != null) continue
                    val identical = alphabet.homophones(task.answerRef).map { it.glyph }.toSet()
                    assertTrue(
                        task.choices.orEmpty().none { it in identical },
                        "$lang: ${task.answerRef} is unanswerable against ${task.choices}",
                    )
                }
            }
        }
    }
}

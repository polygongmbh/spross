package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import net.spross.kern.catalog.RealCatalog
import net.spross.kern.model.Card
import net.spross.kern.model.Language

/**
 * The two scrambles against the SHIPPING catalog — rules only, never a pinned draw:
 * every question the content yields can be put back together.
 * Every card past the display bar ([ScrambleFixture.box]) is the widest pool the word scramble can ever see.
 */
class RealCatalogScrambleTest {

    private val pairs = listOf("en" to "de", "de" to "sw", "de" to "fr")

    private fun cards(source: Language, target: Language): List<Card> =
        RealCatalog.catalog.join(source, target)

    // MARK: - Word scramble

    /** Every form a run could hand over is one word, written in letters. */
    @Test
    fun everyFormOfferedIsOneSpelling() {
        for ((source, target) in pairs) {
            val words = WordScrambleAvailability.report(ScrambleFixture.box(cards(source, target))).words
            for (spelling in words) {
                for (form in spelling.forms) {
                    assertEquals(1, ScrambleTokenizer.tokens(form).size, "$target: \"$form\" is not one token")
                    assertTrue(spellableOutOfLetters(form), "$target: \"$form\" is not spelled in letters")
                }
            }
        }
    }

    /** Every question a sweep draws mixes the word's own letters. */
    @Test
    fun everyWordQuestionMixesTheSpellingItAsksFor() {
        for ((source, target) in pairs + ("de" to "uk")) {
            val config = WordScrambleRunConfig(
                report = WordScrambleAvailability.report(ScrambleFixture.box(cards(source, target))),
                normalizer = null,
            )
            for (sprosse in 1..3) {
                var state = WordScrambleRun.openAt(config, sprosse, Random(sprosse * 31 + target.hashCode()))
                repeat(40) {
                    val task = state.task ?: return@repeat
                    val display = task.scrambled.display
                    assertTrue(
                        spellableOutOfLetters(display),
                        "$target: \"$display\" mixes something that is not a letter",
                    )
                    assertEquals(
                        task.display.lowercase().toList().sorted(),
                        display.lowercase().toList().sorted(),
                        "$target: \"$display\" is not the letters of \"${task.display}\"",
                    )
                    state = WordScrambleRun.reduce(
                        WordScrambleRun.reduce(state, WordScrambleIntent.Submit(task.display), Random(1)).state,
                        WordScrambleIntent.ConfirmPending,
                        Random(2),
                    ).state
                }
            }
        }
    }

    // MARK: - Sentence scramble

    @Test
    fun everyPhraseOfferedHasAWordOrderToPutBack() {
        for ((source, target) in pairs) {
            val report = SentenceScrambleAvailability.report(ScrambleFixture.box(cards(source, target)))
            for (phrase in report.phrases) {
                val text = phrase.card.target.text
                // The round trip is what lets the platforms render atoms instead of the phrase.
                assertEquals(
                    rejoinable(text).lowercase(),
                    ScrambleTokenizer.joined(phrase.atoms).lowercase(),
                    "$target: \"$text\" does not rejoin",
                )
            }
        }
    }

    /** Every question a sweep draws deals the phrase's own atoms. */
    @Test
    fun everyArrangementDealsItsOwnAtoms() {
        for ((source, target) in pairs) {
            val config = SentenceScrambleRunConfig(
                SentenceScrambleAvailability.report(ScrambleFixture.box(cards(source, target))),
            )
            var state = SentenceScrambleRun.openAt(config, 1, Random(target.hashCode()))
            repeat(60) {
                val task = state.task ?: return@repeat
                assertEquals(
                    task.canonical.map { it.id }.sorted(),
                    task.shuffled.map { it.id }.sorted(),
                    "$target: ${task.cardId} was dealt atoms it does not own",
                )
                state = solve(state)
            }
        }
    }

    /** Arrange the question on screen correctly and book it. */
    private fun solve(state: SentenceScrambleRunState): SentenceScrambleRunState {
        val task = assertNotNull(state.task)
        val arranged = task.canonical.fold(state) { carried, atom ->
            SentenceScrambleRun.reduce(
                carried,
                SentenceScrambleIntent.PlaceAtom(task.shuffled.indexOfFirst { it.id == atom.id }),
                Random(3),
            ).state
        }
        return SentenceScrambleRun.reduce(
            arranged,
            SentenceScrambleIntent.ConfirmPending,
            Random(4),
        ).state
    }

    /**
     * [text] as the atoms can give it back: without the sentence's own full stop, and with a
     * mark sitting tight against its word, which is where French sets a space instead.
     */
    private fun rejoinable(text: String): String = text
        .removeSuffix(".")
        .replace(Regex("\\s+([?!,;:…])"), "$1")
        .replace(Regex("([¿¡])\\s+"), "$1")

    /**
     * Letters and nothing else — plus the apostrophe, which sw "ng'ombe" and uk "м'який" are
     * SPELLED with. A hyphen, a digit or a stop is not something a scramble may hand over.
     */
    private fun spellableOutOfLetters(form: String): Boolean =
        form.all { it.isLetter() || it == '\u0301' || it == '\'' || it == '’' || it == 'ʼ' }
}

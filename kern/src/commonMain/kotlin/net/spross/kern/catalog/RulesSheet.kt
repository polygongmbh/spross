package net.spross.kern.catalog

import net.spross.kern.model.Gender
import net.spross.kern.model.Language
import net.spross.kern.model.NounClass
import net.spross.kern.model.PluralForm

/**
 * What a card mark raises and a sheet section answers — the closed set a section's `topics`
 * draw from, so a mark finds its section without either side naming the other.
 * A sheet without the topic shows no link, so a language grows into it.
 */
enum class RulesTopic(val id: String) {
    /** A plural form on the card: what the regular plural is, so an irregular one stands out. */
    Plural("plural"),

    /** `= Pl.`: the plural is the singular. */
    PluralInvariable("plural-invariable"),

    /** `pl. only`: the word has no singular to teach. */
    PluralOnly("plural-only"),

    /** The noun's class, which decides its plural and all agreement with it. */
    NounClass("noun-class"),

    /** Gender markers where the article alone cannot show them. */
    GenusMarker("genus-marker"),

    /** Elided articles (`l'`) that hide grammatical gender. */
    Elision("elision"),
    ;

    companion object {
        fun of(id: String): RulesTopic? = entries.firstOrNull { it.id == id }

        /** The topic the reveal's plural line raises. */
        fun of(plural: PluralForm): RulesTopic = when (plural) {
            PluralForm.SameAsSingular -> PluralInvariable
            PluralForm.PluralOnly -> PluralOnly
            is PluralForm.Form -> Plural
        }
    }
}

/**
 * A run of a sheet's text: plain, bold, or an article chip in its [gender]'s hue.
 * A chip's label is the article itself, so it reads without its color.
 */
data class RulesSpan(val text: String, val bold: Boolean = false, val gender: Gender? = null)

/** One line of a sheet as spans, parsed once from the file's markup. */
data class RulesLine(val spans: List<RulesSpan>) {
    /** The line without its styling — what a screen reader hears. */
    val plain: String get() = spans.joinToString("") { it.text }
}

/** What a section is made of; each platform lays a kind out in its own idiom. */
sealed class RulesBlock {
    data class Text(val line: RulesLine) : RulesBlock()

    data class Bullets(val items: List<RulesLine>) : RulesBlock()

    /**
     * Rows of cells: a rule beside its example, or a verb's persons.
     * [header] is empty where the table has none.
     */
    data class Table(val header: List<RulesLine>, val rows: List<List<RulesLine>>) : RulesBlock()
}

/** A section as one reader reads it: a heading and its blocks, [id] what a link opens it by. */
data class RulesSection(val id: String, val title: String, val blocks: List<RulesBlock>)

/**
 * A string of a sheet: [neutral] where it is written in the learned language and stored once,
 * else keyed by the reader.
 */
internal class RulesWording(val neutral: RulesLine?, val byReader: Map<Language, RulesLine>) {
    /** The reader's wording, else the learned language's own, else English; null with none of them. */
    fun read(reader: Language, learned: Language): RulesLine? =
        neutral ?: byReader[reader] ?: byReader[learned] ?: byReader[Catalog.FALLBACK_SOURCE]
}

internal sealed class RawRulesBlock {
    class Text(val text: RulesWording) : RawRulesBlock()
    class Bullets(val items: List<RulesWording>) : RawRulesBlock()
    class Table(val header: List<RulesWording>, val rows: List<List<RulesWording>>) : RawRulesBlock()
}

internal class RawRulesSection(
    val id: String,
    val topics: Set<RulesTopic>,
    val title: RulesWording,
    val blocks: List<RawRulesBlock>,
)

/**
 * One learned language's rules sheet, `catalog/rules/<lang>.json`: what holds for every card.
 * File presence is the registry, as for the alphabet.
 */
internal class RulesSheet(val language: Language, val sections: List<RawRulesSection>) {

    /**
     * The sheet in [reader]'s words. Reader coverage degrades, never breaks:
     * a row, item or block with no wording for the reader, the learned language or English is left out,
     * and a section left with no block or title goes with it.
     */
    fun read(reader: Language): List<RulesSection> = sections.mapNotNull { section ->
        val blocks = section.blocks.mapNotNull { read(it, reader) }
        val title = section.title.read(reader, language)?.plain
        if (blocks.isEmpty() || title == null) return@mapNotNull null
        RulesSection(section.id, title, blocks)
    }

    private fun read(block: RawRulesBlock, reader: Language): RulesBlock? {
        fun RulesWording.line(): RulesLine? = read(reader, language)
        fun List<RulesWording>.cells(): List<RulesLine>? = map { it.line() ?: return null }
        return when (block) {
            is RawRulesBlock.Text -> block.text.line()?.let { RulesBlock.Text(it) }
            is RawRulesBlock.Bullets -> block.items.mapNotNull { it.line() }
                .takeIf { it.isNotEmpty() }?.let { RulesBlock.Bullets(it) }
            is RawRulesBlock.Table -> block.rows.mapNotNull { it.cells() }
                .takeIf { it.isNotEmpty() }
                ?.let { RulesBlock.Table(block.header.cells() ?: emptyList(), it) }
        }
    }
}

/** [learned]'s rules sheet in [reader]'s words, or null where the language has none. */
fun Catalog.rulesSheet(learned: Language, reader: Language): List<RulesSection>? =
    rulesSheets[learned]?.read(reader)

/**
 * The section a reveal's plural line opens — its class's where it names one, else its plural's —
 * or null where [learned]'s sheet has none for it: the line then stays plain text.
 */
fun Catalog.rulesSection(learned: Language, reader: Language, plural: PluralForm?, nounClass: NounClass?): String? {
    val topics = listOfNotNull(nounClass?.let { RulesTopic.NounClass }, plural?.let { RulesTopic.of(it) })
    return rulesSection(learned, reader, topics)
}

/** The section for an elided article's gender chip (`m.` / `f.` beside `l'`), or null where the sheet has none. */
fun Catalog.elidedGenderRulesSection(learned: Language, reader: Language): String? =
    rulesSection(learned, reader, listOf(RulesTopic.Elision, RulesTopic.GenusMarker))

/** The first section in [learned]'s sheet carrying any of [topics] in priority order, readable by [reader]. */
fun Catalog.rulesSection(learned: Language, reader: Language, topics: List<RulesTopic>): String? {
    val sheet = rulesSheets[learned] ?: return null
    val id = topics.firstNotNullOfOrNull { topic -> sheet.sections.firstOrNull { topic in it.topics }?.id } ?: return null
    return id.takeIf { sheet.read(reader).any { it.id == id } }
}

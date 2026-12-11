package net.spross.kern.catalog

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import net.spross.kern.model.Gender
import net.spross.kern.model.Language

/**
 * `catalog/glance/<lang>.json` → [RulesSheet], on [CatalogParser]'s conventions: unknown keys
 * rejected, every failure a [CatalogFormatException] naming the file and the place.
 * The inline markup is parsed here once, so no platform parses it.
 */
internal object RulesSheetParser {
    private val SECTION_KEYS = setOf("id", "topics", "title", "blocks", "poster")
    private val ID_PATTERN = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
    private val CHIPS = mapOf('m' to Gender.Masculine, 'f' to Gender.Feminine, 'n' to Gender.Neuter)

    fun parse(path: String, text: String, language: Language, declared: Set<Language>): RulesSheet {
        val root = parseJson(path, text).obj(path, "root")
        root.rejectUnknownKeys(path, "root", setOf("sections", "poster"))
        root["poster"]?.obj(path, "poster")
        val rows = root["sections"]?.arr(path, "sections") ?: parseError(path, "missing \"sections\"")
        if (rows.isEmpty()) parseError(path, "empty sections")
        val sections = rows.mapIndexed { i, el -> section(path, el.obj(path, "sections[$i]"), "sections[$i]", declared) }
        sections.groupingBy { it.id }.eachCount().forEach { (id, count) ->
            if (count > 1) parseError(path, "duplicate section \"$id\"")
        }
        sections.flatMap { it.topics }.groupingBy { it }.eachCount().forEach { (topic, count) ->
            if (count > 1) parseError(path, "topic \"${topic.id}\" on $count sections")
        }
        return RulesSheet(language, sections)
    }

    private fun section(path: String, o: JsonObject, where: String, declared: Set<Language>): RawRulesSection {
        o.rejectUnknownKeys(path, where, SECTION_KEYS)
        val id = o.requireString(path, where, "id")
        if (!ID_PATTERN.matches(id)) parseError(path, "$where: bad id \"$id\"")
        val at = "$where ($id)"
        o["poster"]?.obj(path, "$at.poster")
        val topics = o.stringList(path, at, "topics").map {
            RulesTopic.of(it) ?: parseError(path, "$at: unknown topic \"$it\"")
        }.toSet()
        val blocks = o["blocks"]?.arr(path, "$at.blocks") ?: parseError(path, "$at: missing \"blocks\"")
        if (blocks.isEmpty()) parseError(path, "$at: empty blocks")
        return RawRulesSection(
            id = id,
            topics = topics,
            title = wording(path, o["title"] ?: parseError(path, "$at: missing \"title\""), "$at.title", declared),
            blocks = blocks.mapIndexed { i, el -> block(path, el.obj(path, "$at.blocks[$i]"), "$at.blocks[$i]", declared) },
        )
    }

    private fun block(path: String, o: JsonObject, where: String, declared: Set<Language>): RawRulesBlock {
        fun wordings(key: String): List<RulesWording> =
            o[key]?.arr(path, "$where.$key")?.mapIndexed { i, el -> wording(path, el, "$where.$key[$i]", declared) }
                ?: emptyList()

        fun rows(): List<List<RulesWording>> {
            val rows = o["rows"]?.arr(path, "$where.rows") ?: parseError(path, "$where: missing \"rows\"")
            if (rows.isEmpty()) parseError(path, "$where: empty rows")
            return rows.mapIndexed { i, row ->
                row.arr(path, "$where.rows[$i]").mapIndexed { j, el -> wording(path, el, "$where.rows[$i][$j]", declared) }
                    .also { if (it.isEmpty()) parseError(path, "$where.rows[$i]: empty row") }
            }
        }
        o["poster"]?.obj(path, "$where.poster")
        return when (val kind = o.requireString(path, where, "kind")) {
            "text" -> {
                o.rejectUnknownKeys(path, where, setOf("kind", "text", "poster"))
                RawRulesBlock.Text(wording(path, o["text"] ?: parseError(path, "$where: missing \"text\""), "$where.text", declared))
            }
            "bullets" -> {
                o.rejectUnknownKeys(path, where, setOf("kind", "items", "poster"))
                RawRulesBlock.Bullets(wordings("items").also { if (it.isEmpty()) parseError(path, "$where: no items") })
            }
            "table" -> {
                o.rejectUnknownKeys(path, where, setOf("kind", "header", "rows", "poster"))
                RawRulesBlock.Table(wordings("header"), rows())
            }
            else -> parseError(path, "$where: unknown kind \"$kind\"")
        }
    }

    /** A string is written in the learned language and stored once; an object is keyed by the reader. */
    private fun wording(path: String, el: JsonElement, where: String, declared: Set<Language>): RulesWording {
        if (el is JsonPrimitive) return RulesWording(markup(path, el.str(path, where), where), emptyMap())
        val byReader = el.obj(path, where).mapValues { (lang, value) ->
            if (lang !in declared) parseError(path, "$where: wording for undeclared language \"$lang\"")
            markup(path, value.str(path, "$where.$lang"), "$where.$lang")
        }
        if (byReader.isEmpty()) parseError(path, "$where: no wording")
        return RulesWording(null, byReader)
    }

    /** `**bold**` and `{m:le}` / `{f:la}` / `{n:das}` article chips; anything else is text. */
    fun markup(path: String, text: String, where: String): RulesLine {
        if (text.isBlank() || text.trim() != text) parseError(path, "$where: blank or untrimmed \"$text\"")
        val spans = mutableListOf<RulesSpan>()
        val run = StringBuilder()
        var bold = false
        var i = 0
        fun flush() {
            if (run.isNotEmpty()) spans.add(RulesSpan(run.toString(), bold))
            run.clear()
        }
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    flush()
                    bold = !bold
                    i += 2
                }
                text[i] == '{' -> {
                    val end = text.indexOf('}', i)
                    val gender = CHIPS[text.getOrNull(i + 1)]
                    if (bold || end < 0 || gender == null || text.getOrNull(i + 2) != ':' || end == i + 3) {
                        parseError(path, "$where: bad chip in \"$text\"")
                    }
                    flush()
                    spans.add(RulesSpan(text.substring(i + 3, end), gender = gender))
                    i = end + 1
                }
                text[i] == '}' -> parseError(path, "$where: stray \"}\" in \"$text\"")
                else -> run.append(text[i++])
            }
        }
        if (bold) parseError(path, "$where: unclosed \"**\" in \"$text\"")
        flush()
        return RulesLine(spans)
    }
}

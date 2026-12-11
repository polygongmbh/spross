package net.spross.kern.catalog

import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The rules-sheet rules only the REAL catalog can break. Shape rules (closed topics, markup,
 * reader keys ⊆ declared) fail the load itself, so every test touching [RealCatalog] holds them.
 */
class RulesSheetLintTest {
    private val catalog get() = RealCatalog.catalog

    /** File presence is the registry: a sheet for an undeclared language would sit unread. */
    @Test
    fun everySheetBelongsToADeclaredLanguageAndLoads() {
        for (name in sheetFiles()) {
            val lang = name.removeSuffix(".json")
            assertTrue(lang in catalog.languages, "glance/$name: undeclared language")
            assertNotNull(catalog.rulesSheets[lang], "glance/$name: declared but never loaded")
        }
    }

    /** The two readers every sheet is written for; any other reads the fallback. */
    @Test
    fun everyReaderKeyedWordingCarriesGermanAndEnglish() {
        for ((lang, sheet) in catalog.rulesSheets) {
            for (section in sheet.sections) {
                val wordings = listOf(section.title) + section.blocks.flatMap { block ->
                    when (block) {
                        is RawRulesBlock.Text -> listOf(block.text)
                        is RawRulesBlock.Bullets -> block.items
                        is RawRulesBlock.Table -> block.header + block.rows.flatten()
                    }
                }
                for (wording in wordings.filter { it.neutral == null }) {
                    val missing = READERS - wording.byReader.keys
                    assertTrue(missing.isEmpty(), "glance/$lang.json ${section.id}: no $missing in ${wording.byReader.values.first().plain}")
                }
            }
        }
    }

    private fun sheetFiles(): List<String> =
        File(RealCatalog.root, "glance").listFiles().orEmpty().map { it.name }.filter { it.endsWith(".json") }

    private companion object {
        val READERS = setOf("de", "en")
    }
}

package net.spross.kern.arch

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import net.spross.kern.repoRoot

/**
 * A role is read only as its shape.
 *
 * `PresentationRole.shape` is where Produce, Recognize and Hear become the three choices a turn is made of:
 * the language the prompt stands in, whether it plays by ear, whether it may be typed.
 * A rule that names a role instead re-derives one of those choices for itself,
 * and each such derivation has drifted from its siblings: a plural on one prompt and not another,
 * a speaker on one correction, a submit that revealed on one recalled turn and did nothing on the next.
 *
 * So no code outside [MAPPING] names a role.
 * Waive a genuine exception with `// role-ok: <reason>` on the line or the one above it.
 */
class RoleShapeTest {

    @Test
    fun theScanReadsTheMappingItAllows() {
        val mapping = File(repoRoot, MAPPING).readText()
        assertTrue(ROLE.findAll(mapping).count() >= 3, "the role scan no longer matches how $MAPPING names the roles")
    }

    @Test
    fun noRuleNamesARoleOutsideItsShape() {
        val bad = ROOTS.flatMap { root ->
            File(repoRoot, root).walkTopDown()
                .filter { it.isFile && (it.extension == "kt" || it.extension == "swift") }
                .filter { it.relativeTo(repoRoot).path != MAPPING }
                .flatMap { file -> hits(file).map { (line, text) -> "${file.relativeTo(repoRoot).path}:$line: $text" } }
                .toList()
        }
        assertTrue(
            bad.isEmpty(),
            "a rule names a presentation role — read the turn's `shape` (`TurnShape`) instead, " +
                "or waive with `// role-ok: <reason>`:\n" + bad.joinToString("\n"),
        )
    }
}

private const val MAPPING = "kern/src/commonMain/kotlin/net/spross/kern/model/Presentation.kt"

private val ROOTS = listOf(
    "kern/src/commonMain", "apple/App/Sources", "android/src/main", "apple/Watch/Sources",
    "apple/Widgets/Sources", "apple/WatchWidgets/Sources", "apple/Shared/Sources",
)

/** A role named by its type, as Kotlin and Swift both spell it. */
private val ROLE = Regex("""\bPresentationRole\.(Produce|Recognize|Hear|produce|recognize|hear)\b""")

private fun hits(file: File): List<Pair<Int, String>> {
    val lines = file.readLines()
    return lines.withIndex()
        .filter { (i, line) ->
            val code = line.trim()
            !code.startsWith("//") && !code.startsWith("*") && !code.startsWith("/*") && !code.startsWith("///") &&
                ROLE.containsMatchIn(code.substringBefore("//")) &&
                listOfNotNull(line, lines.getOrNull(i - 1)).none { "role-ok:" in it }
        }
        .map { (i, line) -> i + 1 to line.trim() }
}

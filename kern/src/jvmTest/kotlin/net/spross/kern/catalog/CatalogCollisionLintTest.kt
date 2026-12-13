package net.spross.kern.catalog

import net.spross.kern.model.nfcNormalized
import net.spross.kern.model.stressFolded
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The prompt-collision half of [CatalogLintTest] — two concepts that reach the learner as the
 * same string. A merge (sw `ndege` is bird AND plane, de `gehen` is to go AND to walk) needs
 * nothing: every concept a prompt stands for answers it ([net.spross.kern.session.TurnGrading]).
 * What is left to catch is the authoring slip, one meaning written as two concepts.
 */
class CatalogCollisionLintTest {
    private val catalog get() = RealCatalog.catalog

    /**
     * Prompt forms as the learner SEES them — text plus `teaches` (both rotate as prompts),
     * NFC- and stress-folded (uk `пі́вніч` is still `північ`).
     * Case-SENSITIVE on purpose: `Husten`/`husten` and `jua`/`kujua` are real visual distinctions
     * that keep noun/verb homographs unambiguous.
     */
    private fun promptForms(raw: RawRealization): List<String> =
        (listOf(raw.text) + raw.teaches).map { stressFolded(nfcNormalized(it)).trim() }

    /**
     * A concept pair that collides in EVERY language realizing both is one meaning authored twice —
     * unify it. A pair some language keeps apart is that language's distinction, and the others' merge.
     */
    @Test
    fun noMeaningIsAuthoredTwice() {
        val languagesOf = mutableMapOf<String, MutableSet<String>>()
        val byForm = mutableMapOf<Pair<String, String>, MutableSet<String>>()
        for (area in catalog.areas) {
            for ((lang, words) in area.realizations) {
                for ((slug, raw) in words) {
                    val id = "${area.name}/$slug"
                    languagesOf.getOrPut(id) { mutableSetOf() } += lang
                    for (form in promptForms(raw)) byForm.getOrPut(lang to form) { mutableSetOf() } += id
                }
            }
        }
        val collidingIn = mutableMapOf<Pair<String, String>, MutableSet<String>>()
        for ((key, ids) in byForm) {
            val sorted = ids.sorted()
            for (i in sorted.indices) {
                for (j in i + 1 until sorted.size) {
                    collidingIn.getOrPut(sorted[i] to sorted[j]) { mutableSetOf() } += key.first
                }
            }
        }
        val duplicated = collidingIn.filter { (pair, langs) ->
            langs.containsAll(languagesOf.getValue(pair.first) intersect languagesOf.getValue(pair.second))
        }
        assertTrue(duplicated.isEmpty(), "one meaning authored as two concepts — unify each: $duplicated")
    }
}

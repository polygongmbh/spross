package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import net.spross.kern.session.AnswerNormalizer
import net.spross.kern.session.Match

/**
 * The dates drill's refusal check, on the calendar's real confusable shape: `Juni` and
 * `Juli` are one edit apart, the single-card typo budget would certify exactly the
 * confusion the drill exists to fix, and the owner's ruling grades strictness by how much
 * of the answer the confusable word is — the whole of it on a bare Sprosse, one word of an
 * assembled date above them.
 */
class DateNameIndexTests {

    private val config = DateDrillRunConfig(
        content = DateDrillFixture.germanContent,
        reverse = false,
        fast = false,
        normalizer = AnswerNormalizer.drill(DateDrillFixture.german),
    )

    private fun monthTask(index: Int) =
        DateDrillTasks.pool(DateDrillFixture.germanContent, DateTaskKind.Month, reverse = false)[index]

    /** Where the whole answer is the name, `Juli` for `Juni` is July — refused and named. */
    @Test
    fun aBareMonthThatIsAnotherMonthIsRefusedWithItsMeaning() {
        val match = DateDrillRun.grade("Juli", monthTask(5), config)
        assertIs<Match.OtherWord>(match)
        assertEquals(listOf("July"), match.meanings)
    }

    /** A fumble spelling NO name stays the forgiven slip it always was. */
    @Test
    fun aFumbleNamingNoNameStaysATypo() {
        assertIs<Match.Typo>(DateDrillRun.grade("Juki", monthTask(5), config))
    }

    /**
     * A month slip INSIDE an assembled date books a typo — the owner's ruling: a learner
     * who assembled the whole date and slipped inside one word got the structure right,
     * so the index is never consulted above the bare Sprossen.
     */
    @Test
    fun anAssembledDateKeepsItsBridge() {
        val task = DateDrillTasks.dayMonth(DateDrillFixture.germanContent, 3, 5)
        val match = DateDrillRun.grade("der dritte Juli", task, config)
        assertIs<Match.Typo>(match)
        assertEquals("der dritte Juni", match.corrected)
    }
}

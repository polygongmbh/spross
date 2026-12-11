package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * `prompt` is the machine contract and `promptDisplay` is what a learner reads.
 * What is asserted here is the seam between them: the grouped form must always
 * be the plain one plus separators, never a different number.
 */
class NumbersPromptGroupingTests {

    private val separator = '\u202F'

    @Test
    fun groupingStartsAtFiveDigits() {
        assertEquals("9999", groupDigits("9999"))
        assertEquals("10${separator}000", groupDigits("10000"))
        assertEquals("1${separator}000${separator}000", groupDigits("1000000"))
    }

    @Test
    fun sampledNumberPromptsStayParseableAndDisplayOnlyAddsSeparators() {
        val rng = Random(20260806)
        for (language in Numbers.languages) {
            for (sprosse in 1..Numbers.maxSprosse(NumbersReading.Cardinal)) {
                repeat(20) {
                    val task = Numbers.sample(NumbersReading.Cardinal, language, sprosse, rng)
                    val where = "$language sprosse=$sprosse ${task.prompt}"
                    assertEquals(task.prompt, task.promptDisplay.filter { it.isDigit() }, where)
                    assertEquals(task.prompt.toLong().toString(), task.prompt, where)
                }
            }
        }
    }

}

package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

class NumbersPropertyTests {

    @Test
    fun sampledTasksAreWellFormed() {
        val rng = Random(0xBEEF)
        for (kind in NumbersReading.entries) {
            for (language in Numbers.languages) {
                repeat(200) {
                    val task = Numbers.sample(kind, language, rng)
                    assertTrue(task.prompt.isNotEmpty())
                    assertTrue(task.accepted.isNotEmpty())
                    assertTrue(task.accepted.all { it.isNotEmpty() })
                    assertTrue(
                        task.display in task.accepted,
                        "$kind/$language: display must be accepted (${task.display})",
                    )
                    assertTrue(task.kind == kind && task.language == language)
                }
            }
        }
    }

}

package net.spross.app

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import net.spross.kern.trainer.NumbersExercise
import net.spross.kern.trainer.NumbersMode

/**
 * What back does from each screen: the plain steps land where the learner came from, and
 * the screens that save or stop something on the way out are never stepped off from under
 * their own handler.
 */
class ScreenBackTest {

    @Test
    fun aPlainScreenStepsBackToWhereItIsReachedFrom() {
        for (page in listOf(Screen.Box(), Screen.Settings, Screen.Numbers)) assertEquals(Screen.Home, page.back(), "$page")
        assertEquals(Screen.Settings, Screen.About.back())
    }

    @Test
    fun aScreenThatSavesOnTheWayOutHasNoPlainStep() {
        val runs = listOf(Screen.Session, Screen.NumbersRun(NumbersMode(NumbersExercise.Counting, "de")))
        for (run in runs) assertNull(run.back(), "$run")
    }
}

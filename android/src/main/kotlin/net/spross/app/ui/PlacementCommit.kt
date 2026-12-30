package net.spross.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.PlacementPick
import net.spross.app.counted
import net.spross.kern.box.AreaNaming
import net.spross.kern.box.BoxState
import net.spross.kern.box.PlacementCheckRun
import net.spross.kern.box.PlacementCheckStep
import net.spross.kern.box.PlacementFlow
import net.spross.kern.box.PlacementStep
import net.spross.kern.catalog.Catalog

/**
 * Commits [draft]'s level in kern's order ([PlacementFlow]), wherever a level is asked — setup, a language with no box yet, the Box's level row:
 * the check full-screen on the session's own card ([PlacementCheckScreen]) where the level has one,
 * then [onAreas] with the line the check ended on where areas are left to start with, else [onDone] with the pick.
 * Shown from the commit until one of them is called; back on the check calls [onCancel], which commits nothing.
 * [box] is the box the pick lands in, null for one not opened yet.
 */
@Composable
internal fun PlacementCommit(
    model: AppModel,
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    target: String,
    placement: PlacementCards,
    draft: PlacementDraft,
    box: BoxState? = null,
    coached: Boolean = false,
    onAreas: (String?) -> Unit,
    onDone: (PlacementPick) -> Unit,
    onCancel: () -> Unit,
) {
    val ladder = placement.ladder
    val flow = remember(placement, box) { PlacementFlow(ladder, box) }
    val first = remember { flow.afterLevel(draft.level) }
    fun settle(result: String?) {
        if (flow.afterCheck(draft.through(ladder)) == PlacementStep.Areas) {
            onAreas(result)
        } else {
            onDone(draft.pick(ladder))
        }
    }
    if (first != PlacementStep.Check) {
        LaunchedEffect(Unit) { settle(null) }
        return
    }
    val run = remember(placement) {
        PlacementCheckRun(placement.cards, catalog.languages.getValue(target), catalog.languages.getValue(source))
    }
    val naming = remember(catalog, source, chrome) { AreaNaming(catalog, source, chrome.boxOwnShelf, null) }
    fun ended(step: PlacementCheckStep) {
        draft.checked(step.check.throughArea, step.check.answers, ladder)
        settle(checkResult(chrome, run, step, naming))
    }

    // why: the dialog is a window of its own, which would read its type at the platform's scale
    // rather than at the one a big window stands at (TypeScaled).
    val density = LocalDensity.current
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        CompositionLocalProvider(LocalDensity provides density) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
                    PlacementCheckScreen(
                        model = model,
                        chrome = chrome,
                        catalog = catalog,
                        source = source,
                        target = target,
                        run = run,
                        floor = draft.checkFloor(ladder),
                        coached = coached,
                        onClose = { current -> if (current.check.answers.isNotEmpty()) ended(current) else settle(null) },
                        onFinished = ::ended,
                    )
                }
            }
        }
    }
}

private fun checkResult(chrome: Chrome, run: PlacementCheckRun, step: PlacementCheckStep, naming: AreaNaming): String {
    val through = step.check.throughArea ?: return chrome.placementCheckResultNone
    val line = if (step.check.capped) chrome.placementCheckResultCapped else chrome.placementCheckResult
    return line.format(naming.title(through), chrome.counted(run.wordsThrough(step)))
}

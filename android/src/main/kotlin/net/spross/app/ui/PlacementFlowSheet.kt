package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
 * What committing [draft]'s level runs, wherever a level is asked — setup, a language with no box yet, the settings row —
 * in kern's order ([PlacementFlow]): the check full-screen on the session's own card ([PlacementCheckScreen]),
 * then the areas to start with. One full-screen flow across both: dismissing it commits nothing,
 * Skip keeps the level, and [doneLabel] on the areas hands over the pick.
 * [box] is the box the pick lands in, null for one not opened yet; [chrome] is the known language's.
 */
@Composable
internal fun PlacementFlowSheet(
    model: AppModel,
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    target: String,
    placement: PlacementCards,
    draft: PlacementDraft,
    box: BoxState? = null,
    coached: Boolean = false,
    doneLabel: String = chrome.commonDone,
    onDone: (PlacementPick) -> Unit,
    onDismiss: () -> Unit,
) {
    val ladder = placement.ladder
    val flow = remember(placement, box) { PlacementFlow(ladder, box) }
    val naming = remember(catalog, source, chrome) { AreaNaming(catalog, source, chrome.boxOwnShelf, null) }
    var step by remember { mutableStateOf(flow.afterLevel(draft.level)) }
    // The check as it ended, which the areas open on.
    var checked by remember { mutableStateOf<PlacementCheckStep?>(null) }
    val run = remember(placement) {
        PlacementCheckRun(placement.cards, catalog.languages.getValue(target), catalog.languages.getValue(source))
    }
    // why: a level with nothing left to ask hands its pick over at once.
    LaunchedEffect(step) { if (step == null) onDone(draft.pick(ladder)) }
    val current = step ?: return

    // why: the dialog is a window of its own, which would read its type at the platform's scale
    // rather than at the one a big window stands at (TypeScaled).
    val density = LocalDensity.current
    Dialog(
        onDismissRequest = onDismiss,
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
                    when (current) {
                        PlacementStep.Check -> PlacementCheckScreen(
                            model = model,
                            chrome = chrome,
                            catalog = catalog,
                            source = source,
                            target = target,
                            run = run,
                            floor = draft.checkFloor(ladder),
                            coached = coached,
                            onClose = { current ->
                                if (current.check.answers.isNotEmpty()) {
                                    draft.checked(current.check.throughArea, current.check.answers, ladder)
                                    checked = current
                                    step = flow.afterCheck(current.check.throughArea)
                                } else {
                                    step = flow.afterCheck(draft.through(ladder))
                                }
                            },
                            onFinished = { ended ->
                                draft.checked(ended.check.throughArea, ended.check.answers, ladder)
                                checked = ended
                                step = flow.afterCheck(ended.check.throughArea)
                            },
                        )
                        PlacementStep.Areas -> Column(Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
                            ) {
                                RunCloseButton(onDismiss, chrome.commonCancel)
                                Text(
                                    chrome.placementShelfPick,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.semantics { heading() },
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
                            ) {
                                checked?.let {
                                    Text(checkResult(chrome, run, it, naming), style = MaterialTheme.typography.bodyLarge)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
                                    Text(chrome.placementShelfQuestion, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        chrome.placementShelfSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                PlacementAreaList(
                                    chrome = chrome,
                                    catalog = catalog,
                                    source = source,
                                    areas = flow.startAreas(draft.through(ladder)),
                                    naming = naming,
                                    picked = draft.startAreas,
                                    onToggle = { draft.toggleStart(it) },
                                )
                            }
                            SheetPrimary(doneLabel) { onDone(draft.pick(ladder)) }
                        }
                    }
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

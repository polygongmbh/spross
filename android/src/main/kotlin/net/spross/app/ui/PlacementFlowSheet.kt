package net.spross.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlin.random.Random
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.PlacementPick
import net.spross.app.TurnFlow
import net.spross.app.counted
import net.spross.kern.box.AreaNaming
import net.spross.kern.box.BoxState
import net.spross.kern.box.PlacementCheckRun
import net.spross.kern.box.PlacementCheckStep
import net.spross.kern.box.PlacementFlow
import net.spross.kern.box.PlacementStep
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.LanguageChoices

/**
 * What committing [draft]'s level runs, wherever a level is asked — setup, a language with no box yet, the settings row —
 * in kern's order ([PlacementFlow]): the check, each word asked on the session's own card, then the areas to start with.
 * One sheet across both: dismissing it commits nothing, Skip keeps the level, and Done on the areas hands over the pick.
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

    // why: the areas' Done stands under the list, and a half-open sheet would hold it below the screen.
    GrowableSheet(
        onDismiss = onDismiss,
        expanded = true,
        content = {
            when (step) {
                PlacementStep.Check -> {
                    Text(chrome.placementCheckTitle, style = MaterialTheme.typography.titleLarge)
                    PlacementCheckTurns(model, chrome, run, draft.checkFloor(ladder), target) { ended ->
                        draft.checked(ended.check.throughArea, ended.check.answers, ladder)
                        checked = ended
                        step = flow.afterCheck(ended.check.throughArea)
                    }
                }
                PlacementStep.Areas -> {
                    checked?.let { Text(checkResult(chrome, run, it, naming), style = MaterialTheme.typography.bodyLarge) }
                    Text(chrome.placementShelfQuestion, style = MaterialTheme.typography.titleLarge)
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
                null -> Unit
            }
        },
        action = {
            when (step) {
                PlacementStep.Check -> TextButton(
                    onClick = { step = flow.afterCheck(draft.through(ladder)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.sm),
                ) { Text(chrome.placementCheckSkip) }
                PlacementStep.Areas -> SheetPrimary(chrome.commonDone) { onDone(draft.pick(ladder)) }
                null -> Unit
            }
        },
    )
}

/**
 * The check's words, each a typed produce turn on the review's own card and answer area ([TurnFlow], [ReviewAnswer]):
 * the same face, field, verdict ink and reveal as a round, with the verdict standing on the card before the next word.
 * A miss reveals the answer and goes on with Next, asking no retype (kern's `TurnState.retypeAsked`).
 * Where it differs it says so by parameter: a turn's end hands the walk the answer, booked only once the level is committed —
 * no round bar and no summary, and no voice, since the language may have no box or voice yet.
 */
@Composable
private fun PlacementCheckTurns(
    model: AppModel,
    chrome: Chrome,
    run: PlacementCheckRun,
    floor: String?,
    target: String,
    onFinished: (PlacementCheckStep) -> Unit,
) {
    val hooks = rememberTurnHooks(model)
    var step by remember(run) { mutableStateOf(run.open(floor, Random.nextLong(), System.currentTimeMillis())) }
    val turn = remember(step) {
        step.turn?.let { start ->
            lateinit var flow: TurnFlow
            flow = TurnFlow(
                machine = run.machine,
                start = start,
                nowMillis = System::currentTimeMillis,
                onAnswer = { step = run.answered(step, flow.state, flow.input, System.currentTimeMillis()) },
                onTone = hooks.tone,
                onReleaseFocus = hooks.releaseFocus,
                screenReaderOn = { model.pronouncer.readsScreenAloud },
            )
            flow
        }
    }
    LaunchedEffect(step) { if (step.finished) onFinished(step) }
    turn ?: return
    key(turn) { BeatEffect(turn.beatToken, turn.armedBeat, turn::advanceElapsed) }
    QuestionStage(turn) { QuestionCard(it, chrome, surface = QuestionSurface.Review) }
    ReviewAnswer(
        model,
        turn,
        chrome = chrome,
        nextSubtitle = Chrome.forSource(target).takeIf { LanguageChoices.hasChrome(target) && it != chrome }?.commonNext,
        coached = false,
        voiced = false,
    )
}

private fun checkResult(chrome: Chrome, run: PlacementCheckRun, step: PlacementCheckStep, naming: AreaNaming): String {
    val through = step.check.throughArea ?: return chrome.placementCheckResultNone
    val line = if (step.check.capped) chrome.placementCheckResultCapped else chrome.placementCheckResult
    return line.format(naming.title(through), chrome.counted(run.wordsThrough(step)))
}

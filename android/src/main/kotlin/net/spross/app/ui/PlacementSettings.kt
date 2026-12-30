package net.spross.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.PlacementPick
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.LanguageChoices

/**
 * The Box's level row, opening the sheet that raises or lowers it.
 * [early] asks whether the level fits, while the learner is settling in ([net.spross.kern.box.BoxStatistics.settlingIn]).
 */
@Composable
internal fun PlacementAdjustRow(model: AppModel, box: BoxState, early: Boolean, modifier: Modifier = Modifier) {
    val chrome = model.chrome
    val placement = rememberPlacementCards(model.catalog, box.joinStamp.source, box.joinStamp) { box.cards.values.toList() }
    var adjusting by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth()
            .clickable(enabled = placement != null, role = Role.Button) { adjusting = true }
            .padding(vertical = Theme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            if (early) {
                Text(
                    chrome.placementAdjustEarly,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SettingTitle(SprossIcons.Seal, chrome.placementAdjustTitle)
        }
        Icon(SprossIcons.ChevronRight, contentDescription = null, tint = Theme.colors.textSecondary)
    }
    if (adjusting && placement != null) {
        PlacementAdjustSheet(model, placement, box) { adjusting = false }
    }
}

/**
 * The level a box stands at, changed in place and refined by the check, then the areas to start with ([PlacementCommit]):
 * kern adds or takes back placed words and queues the picked areas ([BoxEngine.start]).
 * It opens on the level the box has reached, which only another level commits.
 */
@Composable
private fun PlacementAdjustSheet(model: AppModel, placement: PlacementCards, box: BoxState, onDismiss: () -> Unit) {
    val chrome = model.chrome
    val reached = remember { placement.ladder.reached(box) }
    val draft = remember { PlacementDraft(reached, placement.ladder.floor(reached)) }
    var committing by remember { mutableStateOf(false) }
    // The areas step's check line once it is open, else null.
    var areas by remember { mutableStateOf<AreasStep?>(null) }
    val catalog = model.catalog
    val stamp = box.joinStamp
    val place = { pick: PlacementPick ->
        model.updateBox { BoxEngine.start(it, pick.throughArea, pick.startAreas, pick.answers, model.now()) }
        onDismiss()
    }
    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            val step = areas
            if (step != null && catalog != null) {
                BackHandler { areas = null }
                Text(chrome.placementShelfPick, style = MaterialTheme.typography.titleLarge)
                PlacementAreasStep(chrome, catalog, stamp.source, placement, draft, box, step.result)
            } else {
                Text(chrome.placementAdjustTitle, style = MaterialTheme.typography.titleLarge)
                PlacementLevelPicker(chrome, placement, draft)
                SettingHint(chrome.placementAdjustHint)
            }
        },
        action = {
            if (areas != null) {
                SheetPrimary(chrome.commonDone) { place(draft.pick(placement.ladder)) }
            } else {
                val label = if (draft.leadsOn(placement.ladder, box)) chrome.commonNext else chrome.placementApply
                SheetPrimary(label, enabled = draft.level != reached) { committing = true }
            }
        },
    )
    if (committing && catalog != null) {
        PlacementCommit(
            model = model,
            chrome = chrome,
            catalog = catalog,
            source = stamp.source,
            target = stamp.target,
            placement = placement,
            draft = draft,
            box = box,
            onAreas = { committing = false; areas = AreasStep(it) },
            onDone = { committing = false; place(it) },
            onCancel = { committing = false },
        )
    }
}

/** A sheet's areas step, open over its level, and the line the check ended on ([PlacementCommit]). */
private data class AreasStep(val result: String?)

/**
 * A target the device holds no box for, asked about before it opens: how much of it the learner knows,
 * then the check and the areas to start with ([PlacementCommit]).
 * In the chrome of [source], the known language the box will open under.
 * Dismissing it switches nothing.
 */
@Composable
internal fun NewLanguageSheet(
    model: AppModel,
    catalog: Catalog,
    source: String,
    target: String,
    onStart: (PlacementPick) -> Unit,
    onDismiss: () -> Unit,
) {
    val chrome = remember(source) { Chrome.forSource(source) }
    val placement = rememberPlacementCards(catalog, source, target) { catalog.join(source, target) }
    val draft = rememberSaveable(source, target, saver = PlacementDraft.saver) { PlacementDraft.fresh() }
    var committing by rememberSaveable { mutableStateOf(false) }
    var areas by remember { mutableStateOf<AreasStep?>(null) }
    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            val step = areas
            if (step != null && placement != null) {
                BackHandler { areas = null }
                Text(chrome.placementShelfPick, style = MaterialTheme.typography.titleLarge)
                PlacementAreasStep(chrome, catalog, source, placement, draft, null, step.result)
            } else {
                Text(
                    chrome.onboardingLevelQuestion.format(LanguageChoices.name(target, catalog.languages[target])),
                    style = MaterialTheme.typography.titleLarge,
                )
                PlacementQuestion(chrome, null, placement, draft)
            }
        },
        action = {
            if (areas != null && placement != null) {
                SheetPrimary(chrome.commonDone) { onStart(draft.pick(placement.ladder)) }
            } else {
                val label = if (placement?.ladder?.let(draft::leadsOn) != false) chrome.commonNext else chrome.placementStart
                SheetPrimary(label, enabled = placement != null) { committing = true }
            }
        },
    )
    if (committing && placement != null) {
        PlacementCommit(
            model = model,
            chrome = chrome,
            catalog = catalog,
            source = source,
            target = target,
            placement = placement,
            draft = draft,
            onAreas = { committing = false; areas = AreasStep(it) },
            onDone = { committing = false; onStart(it) },
            onCancel = { committing = false },
        )
    }
}

/** A sheet's one filled button, under its scrolling half. */
@Composable
internal fun SheetPrimary(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.md),
        shape = MaterialTheme.shapes.small,
    ) { Text(label) }
}

package net.spross.app.ui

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
import net.spross.app.counted
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxPlacement
import net.spross.kern.box.BoxState
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.LanguageChoices

/** The box's level: what it was placed at, and a sheet that raises or lowers it. */
@Composable
internal fun PlacementSetting(model: AppModel, box: BoxState) {
    val chrome = model.chrome
    val placement = rememberPlacementCards(box.joinStamp) { box.cards.values.toList() }
    var adjusting by remember { mutableStateOf(false) }
    val value = box.placement?.let { placed ->
        placement?.ladder?.let {
            chrome.placementSettingsValue.format(
                chrome.placementLevelLabel(it.level(placed.throughArea)),
                chrome.counted(it.wordsThrough(placed.throughArea)),
            )
        }
    } ?: chrome.placementSettingsUnset
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = placement != null, role = Role.Button) { adjusting = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            SettingTitle(SprossIcons.Seal, chrome.placementSettingsTitle)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(SprossIcons.ChevronRight, contentDescription = null, tint = Theme.colors.textSecondary)
    }
    if (adjusting && placement != null) {
        PlacementAdjustSheet(model, placement, box.placement) { adjusting = false }
    }
}

/**
 * The level a box stands at, changed in place and refined by the check: kern adds or takes back placed words ([BoxEngine.place]).
 */
@Composable
private fun PlacementAdjustSheet(model: AppModel, placement: PlacementCards, current: BoxPlacement?, onDismiss: () -> Unit) {
    val chrome = model.chrome
    val draft = remember {
        PlacementDraft(placement.ladder.level(current?.throughArea), current?.throughArea)
    }
    var checking by remember { mutableStateOf(false) }
    fun apply(through: String?) {
        model.updateBox { BoxEngine.place(it, through, model.now()) }
        onDismiss()
    }
    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            Text(chrome.placementSettingsTitle, style = MaterialTheme.typography.titleLarge)
            PlacementLevelPicker(chrome, placement, draft)
            SettingHint(chrome.placementAdjustHint)
        },
        action = {
            SheetPrimary(chrome.placementApply) {
                if (draft.checkFloor(placement.ladder) == null) apply(draft.through(placement.ladder)) else checking = true
            }
        },
    )
    val catalog = model.catalog
    val source = model.profile.source
    val target = model.profile.target
    if (checking && catalog != null && source != null && target != null) {
        PlacementCheckSheet(
            chrome = chrome,
            catalog = catalog,
            source = source,
            target = target,
            placement = placement,
            floor = draft.checkFloor(placement.ladder),
            onSkip = { apply(draft.through(placement.ladder)) },
            onDone = { apply(it) },
            onDismiss = { checking = false },
        )
    }
}

/**
 * A target the device holds no box for, asked about before it opens: how much of it the learner knows.
 * In the chrome of [source], the known language the box will open under.
 * Dismissing it switches nothing.
 */
@Composable
internal fun NewLanguageSheet(
    catalog: Catalog,
    source: String,
    target: String,
    onStart: (PlacementPick) -> Unit,
    onDismiss: () -> Unit,
) {
    val chrome = remember(source) { Chrome.forSource(source) }
    val placement = rememberPlacementCards(catalog, source, target) { catalog.join(source, target) }
    val draft = rememberSaveable(source, target, saver = PlacementDraft.saver) { PlacementDraft.fresh() }
    var checking by rememberSaveable { mutableStateOf(false) }
    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            Text(
                chrome.onboardingLevelQuestion.format(LanguageChoices.nameInSentence(catalog, source, target)),
                style = MaterialTheme.typography.titleLarge,
            )
            PlacementQuestion(chrome, null, catalog, source, target, placement, draft)
        },
        action = {
            SheetPrimary(chrome.placementStart, enabled = placement != null) {
                placement?.let { if (draft.checkFloor(it.ladder) == null) onStart(draft.pick(it.ladder)) else checking = true }
            }
        },
    )
    if (checking && placement != null) {
        PlacementCheckSheet(
            chrome = chrome,
            catalog = catalog,
            source = source,
            target = target,
            placement = placement,
            floor = draft.checkFloor(placement.ladder),
            onSkip = { onStart(draft.pick(placement.ladder)) },
            onDone = {
                draft.checked(it, placement.ladder)
                onStart(draft.pick(placement.ladder))
            },
            onDismiss = { checking = false },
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

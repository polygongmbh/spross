package net.spross.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.spross.app.Chrome
import net.spross.kern.box.AreaNaming
import net.spross.kern.box.BoxState
import net.spross.kern.box.PlacementFlow
import net.spross.kern.catalog.Catalog

/**
 * The areas [draft]'s placement leaves to start with ([PlacementFlow.startAreas]), under the line the check ended on ([result])
 * and the question they answer; [box] is the box the pick lands in, null for one not opened yet.
 */
@Composable
internal fun PlacementAreasStep(
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    placement: PlacementCards,
    draft: PlacementDraft,
    box: BoxState?,
    result: String?,
) {
    val naming = remember(catalog, source, chrome) { AreaNaming(catalog, source, chrome.boxOwnShelf, null) }
    val areas = remember(placement, box, draft.through(placement.ladder)) {
        PlacementFlow(placement.ladder, box).startAreas(draft.through(placement.ladder))
    }
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        result?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            Text(chrome.placementShelfQuestion, style = MaterialTheme.typography.titleLarge)
            Text(
                chrome.placementShelfSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PlacementAreaList(chrome, catalog, source, areas, naming, draft.startAreas) { draft.toggleStart(it) }
    }
}

/**
 * The areas a placement leaves to learn ([areas], seed order), any number to start with or none ("in order"),
 * under the catalog's group titles; each tap toggles one.
 */
@Composable
internal fun PlacementAreaList(
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    areas: List<String>,
    naming: AreaNaming,
    picked: Set<String>,
    onToggle: (String?) -> Unit,
) {
    val left = areas.toSet()
    val inOrder = picked.none { it in left }
    Column {
        InOrderCard(
            title = chrome.placementShelfInOrder,
            subtitle = chrome.placementShelfInOrderSubtitle,
            active = inOrder,
            onClick = { onToggle(null) },
        )
        catalog.groups.forEach { group ->
            val shown = group.areas.filter { it in left }
            if (shown.isEmpty()) return@forEach
            Text(
                group.title(source),
                style = MaterialTheme.typography.titleSmall,
                color = Theme.colors.textSecondary,
                modifier = Modifier.padding(top = Theme.spacing.md, bottom = Theme.spacing.xs)
                    .semantics { heading() },
            )
            shown.forEach { area ->
                AreaRow("${naming.emoji(area)} ${naming.title(area)}", area in picked) { onToggle(area) }
            }
        }
    }
}

@Composable
private fun InOrderCard(
    title: String,
    subtitle: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = Theme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 48.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (active) palette.surfaceTint else palette.surface)
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) palette.accent else palette.separator,
                shape = MaterialTheme.shapes.medium,
            )
            .selectable(selected = active, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = if (active) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AreaRow(text: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onClick() }),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

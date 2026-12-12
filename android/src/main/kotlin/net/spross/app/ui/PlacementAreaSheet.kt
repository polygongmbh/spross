package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import net.spross.app.Chrome
import net.spross.kern.box.AreaNaming
import net.spross.kern.catalog.Catalog

/**
 * The areas a placement leaves to learn ([areas], seed order), any number to start with or none ("in order"),
 * under the catalog's group titles; each tap toggles one, and the sheet closes on done.
 */
@Composable
internal fun PlacementAreaSheet(
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    areas: List<String>,
    naming: AreaNaming,
    picked: Set<String>,
    onToggle: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val left = areas.toSet()
    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            Text(chrome.placementShelfQuestion, style = MaterialTheme.typography.titleLarge)
            Column {
                AreaRow(chrome.placementShelfInOrder, picked.none { it in left }) { onToggle(null) }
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
        },
        action = { SheetPrimary(chrome.commonDone, onClick = onDismiss) },
    )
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

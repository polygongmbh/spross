package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
 * The areas a placement leaves to learn ([areas], seed order), one to start with or none ("in order"),
 * under the catalog's group titles; a pick closes the sheet.
 */
@Composable
internal fun PlacementAreaSheet(
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    areas: List<String>,
    naming: AreaNaming,
    picked: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val left = areas.toSet()
    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            Text(chrome.placementShelfQuestion, style = MaterialTheme.typography.titleLarge)
            Column {
                AreaRow(chrome.placementShelfInOrder, picked == null) { onPick(null) }
                catalog.groups.forEach { group ->
                    val shown = group.areas.filter { it in left }
                    if (shown.isEmpty()) return@forEach
                    // The box browser's fallback for a group the known language has no title for.
                    val title = group.titles[source] ?: group.titles[Catalog.FALLBACK_SOURCE]
                        ?: group.id.replaceFirstChar { it.uppercaseChar() }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Theme.colors.textSecondary,
                        modifier = Modifier.padding(top = Theme.spacing.md, bottom = Theme.spacing.xs)
                            .semantics { heading() },
                    )
                    shown.forEach { area ->
                        AreaRow("${naming.emoji(area)} ${naming.title(area)}", picked == area) { onPick(area) }
                    }
                }
            }
        },
        action = {},
    )
}

@Composable
private fun AreaRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

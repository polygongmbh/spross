package net.spross.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.Tab
import net.spross.app.dismissTour
import net.spross.app.selectTab
import net.spross.app.startListening
import net.spross.app.startMemory
import net.spross.kern.catalog.FeatureHighlight
import net.spross.kern.catalog.FeatureTourPage

/**
 * The one-page tour sheet standing over Home: the full list on first arrival or from Settings,
 * and only newly shipped highlights after an update ([FeatureTourPage]).
 */
@Composable
internal fun FeatureTourSheet(
    model: AppModel,
    page: FeatureTourPage,
    version: String,
) {
    val chrome = model.chrome
    val highlights = page.highlights.filter { highlight ->
        when (highlight) {
            FeatureHighlight.Listening -> model.listeningOffered
            FeatureHighlight.Memory -> model.box != null
            FeatureHighlight.Meadow, FeatureHighlight.Box -> true
        }
    }

    GrowableSheet(
        onDismiss = model::dismissTour,
        expanded = true,
        content = {
            Text(
                if (page.isUpdate) chrome.tourWhatsNew.format(version) else chrome.tourWelcome,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            highlights.forEach { highlight ->
                val onOpen: (() -> Unit)? = when (highlight) {
                    FeatureHighlight.Memory -> ({
                        model.dismissTour()
                        model.startMemory()
                    })
                    FeatureHighlight.Listening -> ({
                        model.dismissTour()
                        model.startListening()
                    })
                    FeatureHighlight.Box -> ({
                        model.dismissTour()
                        model.selectTab(Tab.Box)
                    })
                    // Meadow is already standing on Home behind this sheet.
                    FeatureHighlight.Meadow -> null
                }
                TourHighlightRow(
                    emoji = highlight.emoji,
                    text = highlight.text(chrome),
                    onClick = onOpen,
                )
            }
        },
        action = {
            SheetPrimary(chrome.commonDone) { model.dismissTour() }
            Text(
                chrome.tourFooter,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Theme.spacing.lg, end = Theme.spacing.lg, bottom = Theme.spacing.lg),
            )
        },
    )
}

@Composable
private fun TourHighlightRow(
    emoji: String,
    text: String,
    onClick: (() -> Unit)?,
) {
    val modifier = Modifier
        .fillMaxWidth()
        .sizeIn(minHeight = 48.dp)
        .clip(MaterialTheme.shapes.small)
        .semantics(mergeDescendants = true) {}
        .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
        .padding(vertical = Theme.spacing.sm, horizontal = Theme.spacing.xs)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        Text(
            emoji,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Icon(
                SprossIcons.ChevronRight,
                contentDescription = null,
                tint = Theme.colors.textSecondary,
            )
        }
    }
}

private fun FeatureHighlight.text(chrome: Chrome): String = when (this) {
    FeatureHighlight.Meadow -> chrome.tourHighlightMeadow
    FeatureHighlight.Memory -> chrome.tourHighlightMemory
    FeatureHighlight.Listening -> chrome.tourHighlightListening
    FeatureHighlight.Box -> chrome.tourHighlightBox
}

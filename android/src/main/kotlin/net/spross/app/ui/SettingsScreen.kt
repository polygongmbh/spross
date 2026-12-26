package net.spross.app.ui

import androidx.compose.runtime.Composable
import net.spross.app.AppModel

/**
 * The third section: the pair being learned, whether words are read aloud, the backup, the
 * one destructive door, and the way to who spoke the recordings.
 *
 * One column, or in a split window the language ([LanguageSettings]) beside the rest ([GeneralSettings]).
 */
@Composable
fun SettingsScreen(model: AppModel) {
    val catalog = model.catalog
    val box = model.box
    if (catalog == null || box == null) return
    PaneColumns(
        margin = Theme.spacing.xl,
        spacing = Theme.spacing.lg,
        bottom = Theme.spacing.lg,
    ) {
        item(PaneSide.Leading) { PageTitle(model.chrome.settingsTitle) }
        item(PaneSide.Leading) { LanguageSettings(model, catalog, box) }
        item(PaneSide.Trailing) { GeneralSettings(model, catalog, box) }
        item(PaneSide.Trailing) { AboutFooter(model) }
    }
}

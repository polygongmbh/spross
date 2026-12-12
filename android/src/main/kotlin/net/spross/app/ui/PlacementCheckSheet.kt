package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random
import net.spross.app.Chrome
import net.spross.app.counted
import net.spross.kern.box.AreaNaming
import net.spross.kern.box.PlacementCheck
import net.spross.kern.box.PlacementCheckState
import net.spross.kern.box.PlacementVerdict
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.session.TurnFeedback

/**
 * The quick check a committed level runs first: a meaning on screen, the target typed back, shelf by shelf around [floor],
 * the chosen level's baseline. Every rule is [PlacementCheck]'s; this renders its state and hands it the text.
 * Done hands back the area the check reached, skip keeps the baseline; dismissing commits nothing.
 */
@Composable
internal fun PlacementCheckSheet(
    chrome: Chrome,
    catalog: Catalog,
    source: String,
    target: String,
    placement: PlacementCards,
    floor: String?,
    onSkip: () -> Unit,
    onDone: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val naming = remember(catalog, source, chrome) { AreaNaming(catalog, source, chrome.boxOwnShelf, null) }
    val check = remember(placement) {
        PlacementCheck(placement.cards, catalog.languages.getValue(target), catalog.languages.getValue(source))
    }
    var state by remember(check) { mutableStateOf(check.open(floor, Random.nextLong())) }
    var typed by remember { mutableStateOf("") }
    val targetName = LanguageChoices.nameInSentence(catalog, source, target)

    fun submit(text: String) {
        state = check.answer(state, text)
        typed = ""
    }

    GrowableSheet(
        onDismiss = onDismiss,
        content = {
            Text(chrome.placementCheckTitle, style = MaterialTheme.typography.titleLarge)
            state.verdict?.let { CheckVerdict(chrome, it) }
            val probe = state.probe
            if (probe != null) {
                Text(
                    "${naming.emoji(probe.area)} ${naming.title(probe.area)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Theme.colors.textSecondary,
                )
                Text(
                    listOfNotNull(probe.emoji, probe.prompt).joinToString(" "),
                    style = MaterialTheme.typography.headlineMedium,
                )
                AnswerField(
                    value = typed,
                    onValueChange = { typed = it },
                    placeholder = chrome.placementCheckPlaceholder.format(targetName),
                    feedback = TurnFeedback.Neutral,
                    chrome = chrome,
                    onDone = { submit(typed) },
                )
                TextButton(onClick = onSkip) { Text(chrome.placementCheckSkip) }
            } else {
                Text(checkResult(chrome, check, state, naming), style = MaterialTheme.typography.bodyLarge)
            }
        },
        action = {
            if (state.finished) {
                SheetPrimary(chrome.commonDone) { onDone(state.throughArea) }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { submit("") }) { Text(chrome.sessionChoiceDontKnow) }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { submit(typed) }, shape = MaterialTheme.shapes.small) { Text(chrome.commonCheck) }
                }
            }
        },
    )
}

/** How the previous answer came out, read out as it lands. */
@Composable
private fun CheckVerdict(chrome: Chrome, verdict: PlacementVerdict) {
    Row(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (verdict.known) SprossIcons.Check else SprossIcons.Close,
            contentDescription = null,
            tint = if (verdict.known) Theme.colors.success else Theme.colors.wrong,
            modifier = Modifier.size(20.dp),
        )
        Text(
            if (verdict.known) chrome.placementCheckKnown else chrome.placementCheckMissed.format(verdict.answer),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

private fun checkResult(chrome: Chrome, check: PlacementCheck, state: PlacementCheckState, naming: AreaNaming): String {
    val through = state.throughArea ?: return chrome.placementCountNone
    val line = if (state.capped) chrome.placementCheckResultCapped else chrome.placementCheckResult
    return line.format(naming.title(through), chrome.counted(check.wordsThrough(state)))
}

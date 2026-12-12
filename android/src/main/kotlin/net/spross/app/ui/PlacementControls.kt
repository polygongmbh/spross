package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.spross.app.Chrome
import net.spross.app.PlacementPick
import net.spross.app.counted
import net.spross.kern.box.AreaNaming
import net.spross.kern.box.PlacementLadder
import net.spross.kern.box.PlacementLevel
import net.spross.kern.catalog.Catalog
import net.spross.kern.model.Card

/** A pair's cards as a level question reads them, with the ladder of single words over them. */
internal class PlacementCards(val cards: List<Card>) {
    val ladder = PlacementLadder(cards)
}

/**
 * [cards] as a level question reads them, built off the main thread once per change of [keys]:
 * the join and the ladder's sort walk every card of the pair. Null until the first build lands.
 */
@Composable
internal fun rememberPlacementCards(vararg keys: Any?, cards: () -> List<Card>): PlacementCards? =
    produceState<PlacementCards?>(null, *keys) {
        value = withContext(Dispatchers.Default) { PlacementCards(cards()) }
    }.value

/**
 * A level question's answer: a level, the area its words reach where that stands in for the level's floor —
 * a check's result, or the placement a box already has — until a level is tapped, and the areas to start with.
 */
@Stable
internal class PlacementDraft(level: PlacementLevel, reached: String?, startAreas: Set<String> = emptySet()) {
    var level by mutableStateOf(level)
        private set
    private var reached by mutableStateOf(reached)

    /** The areas to queue first, none for the box's own order. */
    var startAreas by mutableStateOf(startAreas)
        private set

    fun choose(level: PlacementLevel, ladder: PlacementLadder?) {
        this.level = level
        reached = null
        keepStart(ladder)
    }

    /** A finished check's frontier, which names its level and stands in for that level's floor. */
    fun checked(throughArea: String?, ladder: PlacementLadder) {
        level = ladder.level(throughArea)
        reached = throughArea
        keepStart(ladder)
    }

    /** [area] picked or unpicked; null picks none, the box's own order. */
    fun toggleStart(area: String?) {
        startAreas = when (area) {
            null -> emptySet()
            in startAreas -> startAreas - area
            else -> startAreas + area
        }
    }

    /** Another pair: its check and its areas are not this one's. */
    fun forgetPair() {
        reached = null
        startAreas = emptySet()
    }

    /** The area the words are placed through, null for none. */
    fun through(ladder: PlacementLadder): String? = reached ?: ladder.floor(level)

    /** The picked areas in the list's order. */
    fun startAreas(ladder: PlacementLadder): List<String> = ladder.areasAfter(through(ladder)).filter { it in startAreas }

    fun pick(ladder: PlacementLadder): PlacementPick = PlacementPick(through(ladder), startAreas(ladder))

    private fun keepStart(ladder: PlacementLadder?) {
        startAreas = ladder?.let { startAreas(it).toSet() }.orEmpty()
    }

    companion object {
        fun fresh() = PlacementDraft(PlacementLevel.entries.first(), null)

        val saver: Saver<PlacementDraft, Any> = listSaver(
            save = { listOf(it.level.name, it.reached, ArrayList(it.startAreas)) },
            restore = {
                @Suppress("UNCHECKED_CAST")
                PlacementDraft(PlacementLevel.valueOf(it[0] as String), it[1] as String?, (it[2] as List<String>).toSet())
            },
        )
    }
}

internal fun Chrome.placementLevelLabel(level: PlacementLevel): String = when (level) {
    PlacementLevel.Starting -> placementLevelStarting
    PlacementLevel.Basics -> placementLevelBasics
    PlacementLevel.GettingBy -> placementLevelGettingBy
    PlacementLevel.Comfortable -> placementLevelComfortable
}

/** What a placement through [through] puts in the box, against all the single words it could. */
internal fun Chrome.placementCountLine(ladder: PlacementLadder, through: String?): String =
    if (through == null) {
        placementCountNone
    } else {
        placementCount.format(counted(ladder.wordsThrough(through)), counted(ladder.wordCount))
    }

/**
 * The four levels as the onboarding page's own tiles, two to a row for the longer labels,
 * and under them what the choice puts in the box.
 */
@Composable
internal fun PlacementLevelPicker(chrome: Chrome, placement: PlacementCards?, draft: PlacementDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        val columns = minOf(LEVEL_COLUMNS, gridColumns())
        PlacementLevel.entries.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            ) {
                row.forEach { level ->
                    ChoiceTile(
                        text = chrome.placementLevelLabel(level),
                        picked = draft.level == level,
                        modifier = Modifier.weight(1f),
                    ) { draft.choose(level, placement?.ladder) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        placement?.let {
            Text(
                chrome.placementCountLine(it.ladder, draft.through(it.ladder)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * What a new language asks — how much of it the learner knows, under [heading] where the page needs one,
 * with the quick check that can raise it — and which area to start with.
 */
@Composable
internal fun PlacementQuestion(
    chrome: Chrome,
    heading: String?,
    catalog: Catalog,
    source: String,
    target: String,
    placement: PlacementCards?,
    draft: PlacementDraft,
) {
    var checking by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val naming = remember(catalog, source, chrome) { AreaNaming(catalog, source, chrome.boxOwnShelf, null) }
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            heading?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            PlacementLevelPicker(chrome, placement, draft)
            TextButton(
                onClick = { checking = true },
                enabled = placement != null,
                contentPadding = SETTINGS_BUTTON_PADDING,
            ) { Text(chrome.placementCheckOffer) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            Text(chrome.placementShelfQuestion, style = MaterialTheme.typography.titleSmall)
            OutlinedButton(onClick = { picking = true }, enabled = placement != null) {
                val areas = placement?.let { draft.startAreas(it.ladder) }.orEmpty()
                Text(
                    if (areas.isEmpty()) {
                        chrome.placementShelfPick
                    } else {
                        areas.joinToString(", ") { "${naming.emoji(it)} ${naming.title(it)}" }
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    if (checking && placement != null) {
        PlacementCheckSheet(
            chrome = chrome,
            catalog = catalog,
            source = source,
            target = target,
            placement = placement,
            floor = placement.ladder.floor(draft.level),
            naming = naming,
            onDone = {
                draft.checked(it, placement.ladder)
                checking = false
            },
            onDismiss = { checking = false },
        )
    }
    if (picking && placement != null) {
        PlacementAreaSheet(
            chrome = chrome,
            catalog = catalog,
            source = source,
            areas = placement.ladder.areasAfter(draft.through(placement.ladder)),
            naming = naming,
            picked = draft.startAreas,
            onToggle = { draft.toggleStart(it) },
            onDismiss = { picking = false },
        )
    }
}

private const val LEVEL_COLUMNS = 2

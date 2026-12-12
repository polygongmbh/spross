package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.spross.app.Chrome
import net.spross.app.counted
import net.spross.kern.box.PlacementLadder
import net.spross.kern.box.PlacementLevel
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
 * A level question's answer: a level, and the area its words reach where that stands in for the level's floor —
 * the placement a box already has — until a level is tapped.
 */
@Stable
internal class PlacementDraft(level: PlacementLevel, reached: String?) {
    var level by mutableStateOf(level)
        private set
    private var reached by mutableStateOf(reached)

    fun choose(level: PlacementLevel) {
        this.level = level
        reached = null
    }

    /** The area the words are placed through, null for none. */
    fun through(ladder: PlacementLadder): String? = reached ?: ladder.floor(level)

    companion object {
        fun fresh() = PlacementDraft(PlacementLevel.entries.first(), null)

        val saver: Saver<PlacementDraft, Any> = listSaver(
            save = { listOf(it.level.name, it.reached) },
            restore = { PlacementDraft(PlacementLevel.valueOf(it[0] as String), it[1] as String?) },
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
                    ) { draft.choose(level) }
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

/** The question a new language asks — how much of it the learner knows — under [heading] where the page needs one. */
@Composable
internal fun PlacementQuestion(chrome: Chrome, heading: String?, placement: PlacementCards?, draft: PlacementDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        heading?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        PlacementLevelPicker(chrome, placement, draft)
    }
}

private const val LEVEL_COLUMNS = 2

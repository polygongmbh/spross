package net.spross.app.ui

import android.icu.text.ListFormatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.spross.app.Chrome
import net.spross.app.PlacementPick
import net.spross.app.counted
import net.spross.kern.box.BoxState
import net.spross.kern.box.PlacementAnswer
import net.spross.kern.box.PlacementFlow
import net.spross.kern.box.PlacementLadder
import net.spross.kern.box.PlacementLevel
import net.spross.kern.catalog.AreaGroup
import net.spross.kern.catalog.Catalog
import net.spross.kern.model.Card

/** A pair's cards as a level question reads them, with the ladder of single words over them, in [source]. */
internal class PlacementCards(val cards: List<Card>, groups: List<AreaGroup>, private val source: String) {
    val ladder = PlacementLadder(cards, groups)

    /** The topic groups [level] adds, each with its icon, joined the way [source] lists them; null for none. */
    fun addedGroups(level: PlacementLevel): String? = ladder.addedGroups(level).map { it.label(source) }
        .takeIf { it.isNotEmpty() }
        ?.let { ListFormatter.getInstance(Locale.forLanguageTag(source)).format(it) }
}

/**
 * [cards] as a level question reads them, built off the main thread once per change of [catalog], [source] or [keys]:
 * the join and the ladder's sort walk every card of the pair. Null until the first build lands, or while there is no catalog.
 */
@Composable
internal fun rememberPlacementCards(catalog: Catalog?, source: String, vararg keys: Any?, cards: () -> List<Card>): PlacementCards? =
    produceState<PlacementCards?>(null, catalog, source, *keys) {
        value = catalog?.let { withContext(Dispatchers.Default) { PlacementCards(cards(), it.groups, source) } }
    }.value

/**
 * A level question's answer: a level, the area its words reach where that stands in for the level's floor —
 * a check's result, or the placement a box already has — until a level is tapped, the check's answers with it,
 * and the areas to start with.
 */
@Stable
internal class PlacementDraft(
    level: PlacementLevel,
    reached: String?,
    startAreas: Set<String> = emptySet(),
    answers: List<PlacementAnswer> = emptyList(),
) {
    var level by mutableStateOf(level)
        private set
    private var reached by mutableStateOf(reached)

    /** The areas to queue first, none for the box's own order. */
    var startAreas by mutableStateOf(startAreas)
        private set

    /** The check's first answers, which the placement books. */
    private var answers by mutableStateOf(answers)

    fun choose(level: PlacementLevel, ladder: PlacementLadder?) {
        this.level = level
        reached = null
        answers = emptyList()
        keepStart(ladder)
    }

    /** A finished check's frontier, which names its level and stands in for that level's floor, and its [answers]. */
    fun checked(throughArea: String?, answers: List<PlacementAnswer>, ladder: PlacementLadder) {
        level = ladder.level(throughArea)
        reached = throughArea
        this.answers = answers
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
        answers = emptyList()
        startAreas = emptySet()
    }

    /** Whether committing the level opens another step ([PlacementFlow.afterLevel]), so its button reads Next. */
    fun leadsOn(ladder: PlacementLadder, box: BoxState? = null): Boolean = PlacementFlow(ladder, box).afterLevel(level) != null

    /** The baseline the check refines once the level is committed; null asks nothing ("Just starting"). */
    fun checkFloor(ladder: PlacementLadder): String? = ladder.floor(level)

    /** The area the words are placed through, null for none. */
    fun through(ladder: PlacementLadder): String? = reached ?: ladder.floor(level)

    /** The picked areas in the list's order. */
    fun startAreas(ladder: PlacementLadder): List<String> = ladder.areasAfter(through(ladder)).filter { it in startAreas }

    fun pick(ladder: PlacementLadder): PlacementPick = PlacementPick(through(ladder), startAreas(ladder), answers)

    private fun keepStart(ladder: PlacementLadder?) {
        startAreas = ladder?.let { startAreas(it).toSet() }.orEmpty()
    }

    companion object {
        fun fresh() = PlacementDraft(PlacementLevel.entries.first(), null)

        val saver: Saver<PlacementDraft, Any> = listSaver(
            save = { draft ->
                val answers = draft.answers
                listOf(
                    draft.level.name, draft.reached, ArrayList(draft.startAreas),
                    ArrayList(answers.map { it.cardId }), answers.map { it.known }.toBooleanArray(), answers.map { it.atEpochMillis }.toLongArray(),
                )
            },
            restore = {
                @Suppress("UNCHECKED_CAST")
                val ids = it[3] as List<String>
                val known = it[4] as BooleanArray
                val at = it[5] as LongArray
                PlacementDraft(
                    PlacementLevel.valueOf(it[0] as String), it[1] as String?, (it[2] as List<String>).toSet(),
                    ids.indices.map { i -> PlacementAnswer(ids[i], known[i], at[i]) },
                )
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

/** How many single words a placement through [through] marks as known, against all it could — the total too where it marks none. */
internal fun Chrome.placementCountLine(ladder: PlacementLadder, through: String?): String =
    if (through == null) {
        placementCountNone.format(counted(ladder.wordCount))
    } else {
        placementCount.format(counted(ladder.wordsThrough(through)), counted(ladder.wordCount))
    }

/**
 * The four levels as the onboarding page's own tiles, two to a row for the longer labels,
 * each naming the topic groups it adds, and under them what the choice puts in the box.
 */
@Composable
internal fun PlacementLevelPicker(chrome: Chrome, placement: PlacementCards?, draft: PlacementDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        EvenGrid(columns = minOf(LEVEL_COLUMNS, gridColumns())) {
            PlacementLevel.entries.forEach { level ->
                ChoiceTile(
                    text = chrome.placementLevelLabel(level),
                    picked = draft.level == level,
                    modifier = Modifier,
                    subtitle = placement?.addedGroups(level),
                    subtitleLines = Int.MAX_VALUE,
                ) { draft.choose(level, placement?.ladder) }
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

/** [content]'s cells in [columns] equal columns, every cell as tall as the tallest, so a longer subtitle grows the whole grid. */
@Composable
private fun EvenGrid(columns: Int, content: @Composable () -> Unit) {
    val gap = Theme.spacing.sm
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { cells, constraints ->
        val gapPx = gap.roundToPx()
        val width = (constraints.maxWidth - gapPx * (columns - 1)) / columns
        val height = cells.maxOf { it.maxIntrinsicHeight(width) }
        val placed = cells.map { it.measure(Constraints.fixed(width, height)) }
        val rows = (placed.size + columns - 1) / columns
        layout(constraints.maxWidth, rows * height + (rows - 1) * gapPx) {
            placed.forEachIndexed { i, cell ->
                cell.place((i % columns) * (width + gapPx), (i / columns) * (height + gapPx))
            }
        }
    }
}

/**
 * What a new language asks — how much of it the learner knows, under [heading] where the page needs one;
 * committing the level runs [PlacementFlowSheet]: the check, then the areas to start with.
 */
@Composable
internal fun PlacementQuestion(chrome: Chrome, heading: String?, placement: PlacementCards?, draft: PlacementDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        heading?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        PlacementLevelPicker(chrome, placement, draft)
    }
}

private const val LEVEL_COLUMNS = 2

package net.spross.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.countLine
import net.spross.kern.box.AreaGroupSection
import net.spross.kern.box.AreaNaming
import net.spross.kern.box.AreaStatistics
import net.spross.kern.box.BoxBrowser
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.ShelfControl
import net.spross.kern.box.StageCounts
import net.spross.kern.design.Mark
import androidx.compose.foundation.layout.size

/**
 * A foldable group row — a hairline and no card of its own, so the area cards below stay
 * the heaviest thing on the screen. Folded shut, the emojis hint at what is inside.
 */
@Composable
internal fun GroupHeader(
    section: AreaGroupSection,
    emojis: String,
    open: Boolean,
    chrome: Chrome,
    onToggle: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .clickable(onClick = onToggle)
                .semantics {
                    stateDescription = if (open) chrome.a11yStateExpanded else chrome.a11yStateCollapsed
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            Icon(
                if (open) SprossIcons.ChevronDown else SprossIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                section.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(emojis, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
        HorizontalDivider(color = Theme.colors.separator)
    }
}

/**
 * One area as a single foldable card: its heading and bar, its words underneath once opened.
 * Queuing sits BESIDE the heading as its own tap target — it must never cost the fold.
 */
@Composable
internal fun AreaSection(
    model: AppModel,
    area: String,
    naming: AreaNaming,
    stats: AreaStatistics?,
    expanded: Boolean,
    onToggle: () -> Unit,
    /** Handed on to every row's menu: writing an own word from one of these. */
    onWriteOwn: (OwnWordDraft) -> Unit,
    /** False in a split window's list, where [expanded] means chosen and the words stand in the other pane. */
    showsCards: Boolean = true,
) {
    val chrome = model.chrome
    val box = model.box ?: return
    // why: both numbers come from the one pass the model already took — asked here,
    // each was a scan and a sort of the whole box, per shelf, per frame. The queue
    // itself still derives its ids from the state it is about to change, so the
    // count and the action cannot come apart.
    val counts = model.numbers.shelfCounts[area]
    val open = expanded && showsCards
    val cards = remember(box.cards, area, open) {
        if (open) BoxBrowser.cardsInArea(box, area) else emptyList()
    }

    val shape = MaterialTheme.shapes.medium
    // why: the ripple fills what the tap folds — the whole card while shut, only the heading
    // once the words hang under it, so it never bleeds past the card's own corners.
    val headingShape = if (open) shape.copy(bottomStart = CornerSize(0), bottomEnd = CornerSize(0)) else shape
    val chevronTurn by animateFloatAsState(if (open) 180f else 0f, label = "areaChevron")
    val control = ShelfControl.of(counts, stats)

    val chosen = expanded && !showsCards
    Column(
        Modifier.fillMaxWidth().panel(shape)
            .then(if (chosen) Modifier.border(2.dp, Theme.colors.accent, shape) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(headingShape)
                .clickable(onClick = onToggle)
                .semantics {
                    if (showsCards) {
                        stateDescription =
                            if (expanded) chrome.a11yStateExpanded else chrome.a11yStateCollapsed
                    } else {
                        selected = expanded
                    }
                }
                .padding(Theme.spacing.lg),
        ) {
            AreaChip(
                name = naming.title(area),
                emoji = naming.emoji(area),
                subtitle = naming.subtitle(area),
                stats = stats,
                chrome = chrome,
                hideProgress = control.hidesProgress,
                modifier = Modifier.weight(1f),
            )
            Column(
                modifier = Modifier.fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                QueueControl(chrome, naming.title(area), control,
                    onQueue = {
                        model.updateBox { BoxEngine.queue(it, BoxBrowser.queueableCardIds(it, area), model.now()) }
                    },
                    onUnqueue = { model.updateBox { BoxEngine.unqueueArea(it, area, model.now()) } })
                Icon(
                    if (showsCards) SprossIcons.ChevronDown else SprossIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronTurn),
                )
            }
        }
        if (open) {
            Column(
                modifier = Modifier.padding(start = Theme.spacing.lg, end = Theme.spacing.lg, bottom = Theme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            ) {
                cards.forEach { card ->
                    BoxCardRow(model, card, onWriteOwn = onWriteOwn)
                }
            }
        }
    }
}

/**
 * The shelf's own control as kern's [ShelfControl] names it: a plus, a minus taking the queue
 * back out as a batch, or the shelf's mark ([ShelfControl.mark]).
 * Icon-only, so the heading stays one line tall; the spoken label names the area.
 */
@Composable
internal fun QueueControl(
    chrome: Chrome,
    areaName: String,
    control: ShelfControl,
    onQueue: () -> Unit,
    onUnqueue: () -> Unit,
) {
    if (control == ShelfControl.Queue) {
        QueueButton(QueueDirection.In, chrome.a11yBoxShelfQueue.format(areaName), onQueue)
    } else if (control == ShelfControl.Unqueue) {
        QueueButton(QueueDirection.Out, chrome.a11yBoxShelfUnqueue.format(areaName), onUnqueue)
    } else {
        control.mark?.let {
            MarkIcon(
                it,
                Modifier
                    .padding(Theme.spacing.md)
                    .size(24.dp)
                    .clearAndSetSemantics {}, // why: a minor status mark; the bar already says the area is done
            )
        }
    }
}

/**
 * Per-area heading: emoji, name, the catalog's own flavor clause where it authors one,
 * the two (or three) counts, and the bar underneath them.
 *
 * Plain content, no card chrome of its own: it sits inside the area's card, and a second
 * background there would read as a card inside a card.
 */
@Composable
fun AreaChip(
    name: String,
    emoji: String,
    subtitle: String?,
    stats: AreaStatistics?,
    chrome: Chrome,
    modifier: Modifier = Modifier,
    /** An area fully queued AND settled swaps its header mark for a jade one
     * (the screen's own `QueueControl`) and has nothing left for the counts/bar to
     * say — so they step aside, leaving just the emoji/name/subtitle. */
    hideProgress: Boolean = false,
) {
    val settled = stats?.allSettled ?: 0
    val allGrowing = stats?.allGrowing ?: 0
    val locked = stats?.phrasesLocked ?: 0
    val spoken = listOfNotNull(name, subtitle).joinToString(", ")

    Column(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Row(
            // why: a long area name wraps to a second line rather than clipping — Top keeps
            // the emoji sitting with the FIRST line instead of floating mid-block.
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            Text(emoji, style = MaterialTheme.typography.titleLarge)
            Text(
                name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!hideProgress) {
            Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
                // Two counts where the bar beneath draws three stages: there is room here for
                // the split that matters (cleared the bar, or not yet), and the bar carries
                // the finer one.
                // layer-ok: the settled count wears the settled stage's own mark
                CountLabel(chrome.countLine(chrome.progressAllSettledCountOne, chrome.progressAllSettledCount, settled), Theme.colors.settled, Mark.Settled)
                CountLabel("$LEAF ${chrome.countLine(chrome.progressAllGrowingCountOne, chrome.progressAllGrowingCount, allGrowing)}", Theme.colors.success)
                // why: the padlock carries the "locked", so the text only names what is
                // locked — and it appears only when it says something.
                if (locked > 0) CountLabel(
                        "$LOCK ${chrome.countLine(chrome.boxAreaPhrasesLockedShortOne, chrome.boxAreaPhrasesLockedShort, locked)}",
                    )
            }
            AreaProgressBar(stats ?: EMPTY_AREA)
        }
    }
}

@Composable
private fun CountLabel(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, mark: Mark? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        mark?.let { MarkIcon(it, Modifier.size(14.dp)) }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** What an area the statistics have not caught up with draws: a bar with nothing on it. */
private val EMPTY_AREA = AreaStatistics(
    name = "",
    total = 0,
    stages = StageCounts(),
    queued = 0,
    phrasesLocked = 0,
)

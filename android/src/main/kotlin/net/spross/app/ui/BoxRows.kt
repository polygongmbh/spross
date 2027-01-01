package net.spross.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.removeOwnWord
import net.spross.app.reportedIssue
import net.spross.kern.box.BoxBrowser
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.CardRowState
import net.spross.kern.box.OwnWords
import net.spross.kern.catalog.PronounceTrigger
import net.spross.kern.catalog.Pronunciation
import net.spross.kern.catalog.pronunciation
import net.spross.kern.model.Card
import net.spross.kern.model.Realization
import net.spross.kern.model.article
import net.spross.kern.model.kindEmoji
import net.spross.kern.model.shownArticle
import net.spross.kern.model.sourceMeanings

/**
 * One word as the box lists it: its picture, the TARGET citation over the word the learner
 * already knows, and its standing.
 *
 * The row itself is the audio control — no speaker icon competing with the unsuspend and queue
 * controls for width; a plain tap anywhere on it speaks the target, whether or not reading
 * aloud is switched on (a tap is a request, never an autoplay). A long press opens the
 * word's own menu ([BoxRowMenu]) — everything a learner might want to do to this one word —
 * and a reported word wears its flag beside whatever standing it already had.
 *
 * [queue] and [onShowInBox] are the row's two variations, and both belong to the SEARCH: a
 * hit was reached by name rather than off a shelf, so it is the one place a single word can
 * be queued and the one place its shelf is worth jumping to. In an area listing neither is
 * offered (the shelf's own control queues there, and the shelf is already open), which is why
 * both are parameters rather than something the row works out. Taking a word back OUT of the queue
 * needs no such parameter: [BoxEngine.unqueue] is offered wherever a queued row is drawn.
 * The menu offers both regardless: a menu opened by name is the learner naming this word.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BoxCardRow(
    model: AppModel,
    card: Card,
    queue: (() -> Unit)? = null,
    /** Opens the own-word form — on a copy of this card, or on the word itself. */
    onWriteOwn: ((OwnWordDraft) -> Unit)? = null,
    /** Sends the box to this word's shelf; offered where the row was not reached from one. */
    onShowInBox: (() -> Unit)? = null,
    /** True inside a taller container ([RecentReviewRow]) that draws the shared background itself. */
    embedded: Boolean = false,
) {
    val chrome = model.chrome
    val state = model.box ?: return
    val standing = BoxBrowser.cardRowState(state, card.id, queueOffered = queue != null)
    // why: this hands back a fresh closure every time it is asked, so unremembered it
    // changed the row's own click identity once a frame and no row could ever be skipped.
    val pronounce = remember(card.id, model.catalog) { model.boxPronounceAction(card.target) }
    // why: only a word the learner wrote is theirs to delete — a catalog word can be
    // suspended, never removed, so it grows no such gesture at all.
    val remove: (() -> Unit)? = remember(card.id) {
        if (OwnWords.owns(card.id)) ({ model.removeOwnWord(card.id) }) else null
    }
    var menuOpen by remember(card.id) { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val actions = remember(pronounce, remove, chrome) {
        buildList {
            if (pronounce != null) add(CustomAccessibilityAction(chrome.a11yActionPronounce) { pronounce(); true })
            if (remove != null) add(CustomAccessibilityAction(chrome.boxOwnWordRemove) { remove(); true })
        }
    }

    val reported = model.reportedIssue(card.id) != null
    val markings = listOfNotNull(
        chrome.a11yBoxCardSuspended.takeIf { standing == CardRowState.Suspended },
        chrome.a11yReportReported.takeIf { reported },
    ).joinToString(", ")

    val surfaceModifier = if (embedded) {
        Modifier
    } else {
        Modifier
            .sizeIn(minHeight = 48.dp)
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                if (queue != null) MaterialTheme.shapes.medium else MaterialTheme.shapes.small,
            )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(surfaceModifier)
            // why: the row is one stop, its paused and reported marks folded in as its state.
            .semantics {
                customActions = actions
                markings.takeIf { it.isNotEmpty() }?.let { stateDescription = it }
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = true,
                onLongClickLabel = chrome.boxCardActions,
                onLongClick = { menuOpen = true },
                onClick = pronounce ?: {},
            )
            .padding(
                start = Theme.spacing.md,
                end = Theme.spacing.md,
                top = Theme.spacing.sm,
                bottom = if (embedded) 0.dp else Theme.spacing.sm,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        // why: the picture repeats the word beside it — spoken, it is noise.
        Text(
            card.emoji ?: kindEmoji(card.kind),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            // Exposure surfaces render the TARGET side first (`Card.pairLine`).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            ) {
                Text(
                    localizedTarget(Theme.colors.articleColoredText(card.target), card.target.lang),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                // why: `pronounce` is nil for exactly the words neither a recording nor the
                // device's own voice can say — the one state where the row's tap-to-speak
                // does nothing, so it is the one that needs to say so.
                if (pronounce == null) {
                    Icon(
                        SprossIcons.SpeakerOff,
                        contentDescription = null,
                        tint = Theme.colors.textSecondary,
                        modifier = Modifier.size(SPEAKER_GLYPH),
                    )
                }
            }
            Text(
                remember(card.source) { sourceMeanings(card.source).joinToString(" / ") },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // why: standing apart from the badge on purpose — a report says nothing about where
        // the word stands, and a reported word keeps whatever badge it had.
        if (reported) {
            Text("🚩", modifier = Modifier.clearAndSetSemantics { })
        }
        CardStanding(model, card, standing, queue, chrome)
        BoxRowMenu(
            model = model,
            card = card,
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            onWriteOwn = onWriteOwn,
            onShowInBox = onShowInBox,
        )
    }
}

/**
 * The row's right edge, drawn. WHICH of the five things a row has to state is the box's
 * ruling ([BoxBrowser.cardRowState]) — including that an unexposed card states nothing at
 * all, since in a shelf of unstarted words a "new" badge would be most of the rows.
 */
@Composable
private fun CardStanding(
    model: AppModel,
    card: Card,
    standing: CardRowState,
    queue: (() -> Unit)?,
    chrome: Chrome,
) {
    when (standing) {
        CardRowState.Suspended -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        ) {
            Text("💤", modifier = Modifier.clearAndSetSemantics { })
            TextButton(onClick = {
                model.updateBox { BoxEngine.setSuspended(it, card.id, false, model.now()) }
            }) {
                Text(chrome.boxCardUnsuspend, style = MaterialTheme.typography.bodySmall)
            }
        }

        CardRowState.QueueOffered -> queue?.let {
            QueueButton(QueueDirection.In, chrome.boxCardQueue, it)
        }

        // Direct tap, no confirmation: nothing has been studied yet, so taking a queued
        // word back out costs it nothing (mirrors CardRowState.Suspended's own unsuspend tap).
        // Offered per word only where queueOffered gates it — an area listing takes its
        // whole queue out through the shelf's own control (QueueControl) instead.
        is CardRowState.Queued -> if (standing.removalOffered) {
            QueueButton(QueueDirection.Out, chrome.boxCardUnqueue) {
                model.updateBox { BoxEngine.unqueue(it, card.id, model.now()) }
            }
        } else {
            // A pill, not an icon: a bare tray glyph reads as a control here too, and
            // this one has none — the shelf's own takes the whole queue out. Clay, not
            // green: green is the growth ladder's, and a queued word is not on it yet.
            Pill(chrome.boxCardQueued, Theme.colors.accent)
        }

        CardRowState.Plain -> Unit

        is CardRowState.Standing -> StageBadge(standing, chrome)
    }
}

/**
 * Tap-to-replay for a word standing OUTSIDE a session, where the language is the card's own
 * rather than the run's. Null where the device can neither play nor speak it — a word that
 * cannot be heard grows no gesture that does nothing.
 */
fun AppModel.boxPronounceAction(target: Realization): (() -> Unit)? {
    val pronunciation: Pronunciation =
        catalog?.pronunciation(target.lang, target.text) ?: return null
    if (!pronouncer.canPronounce(pronunciation)) return null
    // The citation form is the canonical one here — no rotation reaches a browser row — so
    // the voice says it with its article, exactly as the row draws it (`docs/audio.md`).
    val article = shownArticle(target.article, target.text, target.text)
    return { pronouncer.pronounce(pronunciation, PronounceTrigger.Tap, article) }
}

/** Which way a word is moving between the shelf and the round it is queued for. */
enum class QueueDirection { In, Out }

/**
 * The tap that moves a word in or out — one word from its own row, a whole area from its
 * shelf.
 *
 * Ochre going IN, where coming back out is clay: the pair reads as two directions rather
 * than one control. Neither wears a growth-ladder color — a queued word is not on the
 * ladder yet, and the clay is the queued pill's own.
 */
@Composable
fun QueueButton(direction: QueueDirection, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            if (direction == QueueDirection.In) SprossIcons.QueueIn else SprossIcons.QueueOut,
            contentDescription = label,
            tint = if (direction == QueueDirection.In) Theme.colors.amber else Theme.colors.accent,
        )
    }
}

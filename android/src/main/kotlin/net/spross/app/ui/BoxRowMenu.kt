package net.spross.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.spross.app.AppModel
import net.spross.app.CardDisplay
import net.spross.app.Chrome
import net.spross.app.cardGrowth
import net.spross.app.forgetCard
import net.spross.app.ownWords
import net.spross.app.removeOwnWord
import net.spross.kern.box.BoxBrowser
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.CardRowState
import net.spross.kern.model.Card
import net.spross.kern.model.wordDetails

/**
 * Everything a learner might want to do to ONE word, on the long press every box row carries.
 *
 * Only what applies, and in one order wherever a row is drawn: where the word IS (the jump
 * to its shelf, offered only where the row was not reached from one), then where it stands
 * in the queue, then where it stands in the schedule, then what can be made of it, then what
 * is wrong with it, and last — set apart — taking it out for good.
 *
 * WHICH of those apply is kern's answer, not this file's: [BoxBrowser.cardRowState] rules on
 * the standing, and it is asked with `queueOffered = true` because the MENU always offers the
 * queue. The row's own right edge is the surface that varies (a shelf queues by the shelf);
 * a menu opened by name is the learner naming this one word.
 *
 * The session card's menu is deliberately NOT this one ([ReportableCard]): a round is no
 * place to reorganize the box.
 */
@Composable
internal fun BoxRowMenu(
    model: AppModel,
    card: Card,
    expanded: Boolean,
    onDismiss: () -> Unit,
    /** Opens the own-word form on the draft handed to it — a copy of this card, or an edit. */
    onWriteOwn: ((OwnWordDraft) -> Unit)?,
    /**
     * Sends the box to the word's own shelf, where a row reached by TYPING has no
     * neighbors to be read among. Absent on a row the box is already listing.
     */
    onShowInBox: (() -> Unit)? = null,
) {
    val chrome = model.chrome
    val state = model.box ?: return
    val standing = BoxBrowser.cardRowState(state, card.id, queueOffered = true)
    val scheduled = standing is CardRowState.Suspended || standing is CardRowState.Standing
    val own = model.ownWords.firstOrNull { it.id == card.id }
    val stamp = state.joinStamp

    CardMenu(
        model = model,
        card = card,
        expanded = expanded,
        // Nothing was being answered here, so the report carries no typed answer.
        learnerInput = "",
        onDismiss = onDismiss,
        before = { close ->
            // why: the row has no width for any of this and the box has no card to
            // reveal, so the long press is where a word explains itself — the same
            // lines the session's reveal wears, above every action rather than among them.
            WordCardLines(model, card, chrome)
            onShowInBox?.let { show -> MenuAction(chrome.boxCardShowInBox) { close(); show() } }
            when (standing) {
                CardRowState.QueueOffered -> MenuAction(chrome.boxCardQueue) {
                    close()
                    model.updateBox { BoxEngine.queue(it, listOf(card.id), model.now()) }
                }

                is CardRowState.Queued -> MenuAction(chrome.boxCardUnqueue) {
                    close()
                    model.updateBox { BoxEngine.unqueue(it, card.id, model.now()) }
                }

                is CardRowState.Standing -> MenuAction(chrome.boxCardSuspend) {
                    close()
                    model.updateBox { BoxEngine.setSuspended(it, card.id, true, model.now()) }
                }

                CardRowState.Suspended -> MenuAction(chrome.boxCardUnsuspend) {
                    close()
                    model.updateBox { BoxEngine.setSuspended(it, card.id, false, model.now()) }
                }

                CardRowState.Plain -> Unit
            }
            if (scheduled) {
                MenuAction(chrome.boxCardForget) { close(); model.forgetCard(card.id) }
            }
            onWriteOwn?.let { write ->
                // Both sides carried over: the learner wants THIS pair in their own words,
                // not a blank sheet with the search box's guess in it.
                MenuAction(chrome.boxCardOwnFrom) {
                    close()
                    write(
                        OwnWordDraft(
                            sourceText = card.source.text,
                            targetText = card.target.text,
                            emoji = card.emoji.orEmpty(),
                        ),
                    )
                }
                own?.let { word ->
                    MenuAction(chrome.boxOwnWordEdit) {
                        close()
                        write(OwnWordDraft.of(word, stamp.source, stamp.target))
                    }
                }
            }
        },
        after = { close ->
            // why: only a word the learner wrote is theirs to delete — a catalog word can be
            // suspended, never removed, so it grows no such entry at all. Last and in the
            // error color: the one irreversible thing in the menu.
            own?.let { word ->
                MenuAction(chrome.boxOwnWordRemove, destructive = true) {
                    close()
                    model.removeOwnWord(word.id)
                }
            }
        },
    )
}

/**
 * What the long press hands over beyond the row itself, in the reveal's own order:
 * extra source meanings when present, the plural and noun class ([CardDisplay.grammarLine]),
 * the remaining non-plural family ([CardDisplay.alsoLine]), the catalog's note ([PauseLine]),
 * and how long the word keeps.
 *
 * Draws nothing at all — not even its divider — where the word carries none of them,
 * so the menu is not opened by an empty header.
 */
@Composable
private fun WordCardLines(model: AppModel, card: Card, chrome: Chrome) {
    val details = wordDetails(card, settled = model.box?.let { BoxEngine.hasSettled(it, card.id) } == true)
    val sourceLine = details.sourceTeaches.takeIf { it.isNotEmpty() }
        ?.let { (listOf(card.source.text) + it).joinToString(" / ") }
    val grammar = CardDisplay.grammarLine(details.plural, details.nounClass, chrome)
    val also = CardDisplay.alsoLine(details.alternates, chrome)
    val note = details.note
    val lasts = model.cardGrowth(card.id)?.lastsDays
    if (sourceLine == null && grammar == null && also == null && note == null && lasts == null) return
    Column(
        Modifier.widthIn(max = 280.dp).padding(Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        sourceLine?.let { CardCue(it, Modifier.fillMaxWidth()) }
        grammar?.let { CardLine(it, Modifier.fillMaxWidth()) }
        also?.let { CardLine(it, Modifier.fillMaxWidth()) }
        note?.let { PauseLine(it) }
        lasts?.let {
            val form = if (it == 1) chrome.boxCardLastsOne else chrome.boxCardLasts
            CardCue(form.format(it), Modifier.fillMaxWidth())
        }
    }
    HorizontalDivider()
}

/** One entry of a word's menu; [destructive] is the only one that is not undoable. */
@Composable
internal fun MenuAction(label: String, destructive: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                label,
                color = if (destructive) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        },
        onClick = onClick,
    )
}

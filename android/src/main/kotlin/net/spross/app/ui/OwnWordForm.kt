package net.spross.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import net.spross.app.AppModel
import net.spross.app.ownWordIds
import net.spross.app.saveOwnWord
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.DraftKind
import net.spross.kern.box.OwnWords
import net.spross.kern.catalog.LanguageChoices

/**
 * Writing down a word the catalog has none of — or rewriting one already written.
 *
 * Both sides are asked for, because a word is only studiable as a pair, and each field says
 * which language it wants with that language's flag in front of its own name for itself.
 * One side alone is still taken, as a SUGGESTION: the learner noticed a gap and only has the
 * half they came with. It is never scheduled — there is nothing to ask them yet — and waits
 * in the own-content section to be sent on to the catalog ([BoxOwnSection]).
 *
 * The note field takes what neither side can hold, and takes it ALONE: a form with nothing
 * but a note filed is a REMARK, which is how the learner says something that is about no
 * word — this form is the only surface that is not already a card's.
 *
 * What happens to the word is kern's: [OwnWords.fromDraft] mints its id from the target
 * side and writes it under the pair's two languages, and [BoxEngine.addOwnWord] QUEUES it —
 * the learner named this word themselves, so waiting for growth to walk to it would be
 * absurd. An EDIT ([BoxEngine.updateOwnWord]) mints nothing: the id stays, and with it the
 * schedule and the queue slot, so fixing a typo never costs the progress made on the word.
 *
 * [initial] is what the form opens on — blank, a query, a card copied over, or a word
 * being rewritten — and [OwnWordDraft.editing] is what tells the last of those from the rest.
 */
@Composable
fun OwnWordForm(
    model: AppModel,
    initial: OwnWordDraft,
    /** Called once the word is in the box, studiable or still waiting for its other half. */
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val chrome = model.chrome
    val catalog = model.catalog ?: return
    val stamp = model.box?.joinStamp ?: return
    // why: a draft in plain `remember` is gone the moment the composition is — a rotation,
    // or the system reclaiming the app while the learner answers a message — and they come
    // back to an empty form. Only the typed text is saved; what the form opened ON is the
    // caller's and arrives again with [initial].
    val saver = remember(initial) {
        listSaver<OwnWordDraft, String>(
            save = { listOf(it.sourceText, it.targetText, it.emoji, it.comment) },
            restore = {
                initial.copy(sourceText = it[0], targetText = it[1], emoji = it[2], comment = it[3])
            },
        )
    }
    var draft by rememberSaveable(stateSaver = saver) { mutableStateOf(initial) }
    val rewriting = draft.editing != null
    BackHandler { onCancel() }

    fun label(code: String): String =
        chrome.boxOwnWordInLanguage.format(LanguageChoices.tileLabel(code, catalog.languages[code]))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Theme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (rewriting) chrome.boxOwnWordEdit else chrome.boxOwnWordTitle,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onCancel) { Text(chrome.commonCancel) }
        }
        WordField(
            label = label(stamp.source),
            value = draft.sourceText,
            onValueChange = { draft = draft.copy(sourceText = it) },
            imeAction = ImeAction.Next,
        )
        // Between the two fields, where what it does is visible: for the learner who filled
        // them in the wrong way round, which is a retype of both otherwise.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { draft = draft.swapped() }) {
                Text("⇅ ${chrome.boxOwnWordSwap}", style = MaterialTheme.typography.bodySmall)
            }
        }
        WordField(
            label = label(stamp.target),
            value = draft.targetText,
            onValueChange = { draft = draft.copy(targetText = it) },
            imeAction = ImeAction.Next,
        )
        PictureField(
            label = chrome.boxOwnWordPicture,
            value = draft.emoji,
            onValueChange = { draft = draft.withPicture(it) },
        )
        WordField(
            label = chrome.boxOwnWordComment,
            value = draft.comment,
            onValueChange = { draft = draft.copy(comment = it) },
            imeAction = ImeAction.Done,
            prose = true,
        )
        Text(
            when (draft.draftKind) {
                DraftKind.Remark -> chrome.boxOwnWordExplainerRemark
                DraftKind.Pair -> chrome.boxOwnWordExplainer
                DraftKind.Suggestion -> chrome.boxOwnWordExplainerSuggestion
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                val word = draft.word(
                    source = stamp.source,
                    target = stamp.target,
                    taken = model.ownWordIds,
                ) ?: return@Button
                model.saveOwnWord(word, rewriting = rewriting)
                onDone()
            },
            enabled = draft.hasAnything,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
        ) { Text(if (rewriting) chrome.boxOwnWordSave else chrome.boxOwnWordAdd) }
    }
}

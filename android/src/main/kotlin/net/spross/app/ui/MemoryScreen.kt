package net.spross.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.closeMemory
import net.spross.app.finishMemory
import net.spross.app.speakMemoryFace
import net.spross.kern.memory.MemoryCardState
import net.spross.kern.memory.MemoryEffect
import net.spross.kern.memory.MemoryFace
import net.spross.kern.memory.MemoryGame
import net.spross.kern.memory.MemoryGames
import net.spross.kern.memory.MemoryIntent
import net.spross.kern.memory.MemoryPool
import net.spross.kern.memory.MemoryResult
import net.spross.kern.memory.MemorySetup
import net.spross.kern.session.Cue

/**
 * The memory game, opened from its Home card: the setup first, then the board, then the board again.
 * Which words lie on it, what a flip does and who wins are kern's ([MemoryPool], [MemoryGames]);
 * this draws the setup, the grid and the flips, and books what a cleared board leaves ([finishMemory]).
 */
@Composable
fun MemoryScreen(model: AppModel) {
    val box = model.box ?: return
    val pool = remember(box.joinStamp) { MemoryPool.of(model.catalog, box) }
    var setup by remember { mutableStateOf(MemorySetup.solo(box)) }
    var game by remember { mutableStateOf<MemoryGame?>(null) }
    var deals by remember { mutableIntStateOf(0) }
    BackHandler { model.closeMemory() }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Theme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
            RunCloseButton({ model.closeMemory() }, model.chrome.commonClose)
            Text(model.chrome.memoryTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        }
        val dealt = game
        if (dealt == null) {
            MemorySetupPane(model, pool, setup, onChange = { setup = it }) {
                game = pool.deal(setup, model.now())
                deals += 1
            }
        } else {
            key(deals) {
                MemoryBoard(model, dealt) {
                    game = pool.deal(dealt.setup, model.now())
                    deals += 1
                }
            }
        }
    }
}

/** A player's typed name, or "Player 2". */
internal fun Chrome.memoryName(game: MemoryGame, index: Int): String =
    game.players[index].name?.takeIf { it.isNotBlank() } ?: memoryPlayerDefault.format(index + 1)

private fun MemoryFace.said(): String = text ?: emoji.orEmpty()

/** A board's time as "1:23". */
internal fun memoryTime(ms: Long): String {
    val seconds = ms / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
private fun MemoryBoard(model: AppModel, dealt: MemoryGame, again: () -> Unit) {
    val chrome = model.chrome
    val view = LocalView.current
    var game by remember { mutableStateOf(dealt) }
    var hideDelay by remember { mutableStateOf<Long?>(null) }
    var hideToken by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<MemoryResult?>(null) }
    var record by remember { mutableStateOf(false) }

    fun reduce(intent: MemoryIntent) {
        val reduction = MemoryGames.reduce(game, intent)
        game = reduction.game
        for (effect in reduction.effects) when (effect) {
            is MemoryEffect.Speak -> model.speakMemoryFace(effect.text, effect.lang)
            is MemoryEffect.Cued -> (effect.cue as? Cue.Tone)?.let { view.cueTone(it.kind, model.cues) }
            // why: under TalkBack a timed turn-back would pull the cards away mid-announcement; the next flip turns them.
            is MemoryEffect.ArmHide -> if (!model.pronouncer.readsScreenAloud) {
                hideDelay = effect.delayMs
                hideToken += 1
            }
            is MemoryEffect.Matched -> view.announceForAccessibility(
                chrome.a11yMemoryFound.format(game.cards.filter { it.cardId == effect.cardId }.joinToString(", ") { it.face.said() }),
            )
            is MemoryEffect.Passed -> view.announceForAccessibility(chrome.memoryTurn.format(chrome.memoryName(game, effect.player)))
            is MemoryEffect.Finished -> {
                hideDelay = null
                record = model.finishMemory(effect.result)
                result = effect.result
            }
        }
    }

    LaunchedEffect(hideToken) {
        val wait = hideDelay ?: return@LaunchedEffect
        delay(wait)
        hideDelay = null
        reduce(MemoryIntent.Hide)
    }

    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
        MemoryHeader(chrome, game)
        val columns = game.setup.size.columns
        for (row in game.cards.indices.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
                for (index in row) MemoryCell(chrome, game, index, Modifier.weight(1f)) {
                    reduce(MemoryIntent.Flip(index, model.now()))
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        result?.let { MemoryResultPanel(chrome, game, it, record, again) }
    }
}

@Composable
private fun MemoryHeader(chrome: Chrome, game: MemoryGame) {
    if (game.players.size == 1) {
        Text(
            "${game.scores.first()} / ${game.cards.size / 2}",
            style = MaterialTheme.typography.titleMedium,
            color = Theme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { },
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            for (index in game.players.indices) {
                val current = index == game.turn && !game.finished
                val tint = if (current) Theme.colors.accent else Theme.colors.textSecondary
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                        .border(if (current) 2.dp else 0.dp, Theme.colors.accent, MaterialTheme.shapes.medium)
                        .padding(vertical = Theme.spacing.xs)
                        .semantics(mergeDescendants = true) { },
                ) {
                    Text(chrome.memoryName(game, index), style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${game.scores[index]}", style = MaterialTheme.typography.titleMedium, color = tint)
                }
            }
        }
        if (!game.finished) {
            Text(chrome.memoryTurn.format(chrome.memoryName(game, game.turn)), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** One card: its back while face down, its word or picture once turned, flipped about the vertical axis. */
@Composable
private fun MemoryCell(chrome: Chrome, game: MemoryGame, index: Int, modifier: Modifier, onFlip: () -> Unit) {
    val face = game.cards[index].face
    val state = game.state(index)
    // why: Compose scales this by the system's animator setting, so "Remove animations" turns the card at once.
    val rotation by animateFloatAsState(if (state.shown) 180f else 0f, turnTween(), label = "memoryFlip")
    val position = chrome.a11yMemoryCell.format(game.row(index), game.column(index))
    val palette = Theme.colors
    Box(
        modifier = modifier
            .aspectRatio(0.75f)
            .graphicsLayer { rotationY = rotation; cameraDistance = 12 * density }
            .clip(MaterialTheme.shapes.medium)
            .background(
                when {
                    rotation <= 90f -> palette.wash(palette.accent)
                    state == MemoryCardState.Found -> palette.wash(palette.success)
                    else -> palette.surfaceTint
                },
            )
            .semantics(mergeDescendants = true) {
                when (state) {
                    MemoryCardState.Down -> {
                        contentDescription = position
                        stateDescription = chrome.a11yMemoryDown
                    }
                    MemoryCardState.Found -> {
                        contentDescription = chrome.a11yMemoryFound.format(face.said())
                        stateDescription = position
                    }
                    else -> stateDescription = position
                }
            }
            .clickable(enabled = state == MemoryCardState.Down && !game.finished, role = Role.Button, onClick = onFlip),
        contentAlignment = Alignment.Center,
    ) {
        if (rotation > 90f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
                modifier = Modifier.graphicsLayer { rotationY = 180f }.padding(Theme.spacing.xs),
            ) {
                face.emoji?.let {
                    val size = if (face.text == null) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall
                    Text(it, style = size, modifier = Modifier.clearAndSetSemantics { })
                }
                val text = face.text
                val lang = face.lang
                if (text != null && lang != null) {
                    Text(
                        localizedTarget(text, lang),
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryResultPanel(chrome: Chrome, game: MemoryGame, result: MemoryResult, record: Boolean, again: () -> Unit) {
    val names = result.winners.map { chrome.memoryName(game, it) }
    val headline = when {
        result.recordKey != null -> chrome.memoryResultCleared.format(memoryTime(result.elapsedMs))
        names.size == 1 -> chrome.memoryResultWinner.format(names.single())
        else -> chrome.memoryResultTie.format(names.joinToString(", "))
    }
    DayCard {
        Text(headline, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (record) Text(chrome.memoryResultRecord, style = MaterialTheme.typography.titleMedium, color = Theme.colors.accent)
        Button(onClick = again, modifier = Modifier.fillMaxWidth()) { Text(chrome.memoryAgain) }
    }
}

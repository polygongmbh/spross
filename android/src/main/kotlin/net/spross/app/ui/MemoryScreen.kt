package net.spross.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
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
import androidx.compose.ui.graphics.Color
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
import net.spross.kern.design.Palette
import net.spross.kern.memory.MemoryCardState
import net.spross.kern.memory.MemoryEffect
import net.spross.kern.memory.MemoryFace
import net.spross.kern.memory.MemoryGame
import net.spross.kern.memory.MemoryGrid
import net.spross.kern.memory.MemoryGames
import net.spross.kern.memory.MemoryIntent
import net.spross.kern.memory.MemoryPool
import net.spross.kern.memory.MemoryResult
import net.spross.kern.memory.MemorySetup
import net.spross.kern.memory.MemorySize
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
    var setup by remember { mutableStateOf(MemorySetup.opening(pool, model.memoryRecords.table())) }
    var game by remember { mutableStateOf<MemoryGame?>(null) }
    var deals by remember { mutableIntStateOf(0) }
    var titleHeight by remember { mutableIntStateOf(0) }
    BackHandler { model.closeMemory() }

    val dealt = game
    if (dealt != null) {
        key(deals) {
            MemoryBoard(model, dealt) {
                game = pool.deal(dealt.setup, model.now())
                deals += 1
            }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The space a board will have under the run's top bar, which the sizes on offer are measured on.
        val boardHeight = maxHeight - Theme.spacing.lg * 2 - RUN_BAR_ESTIMATE
        val boardWidth = maxWidth - Theme.spacing.lg * 2
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Theme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
            ) {
                RunCloseButton({ model.closeMemory() }, model.chrome.commonClose)
                Text(model.chrome.memoryTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            }
            val offered = MemorySize.offered(boardWidth.value.toDouble(), boardHeight.value.toDouble(), Theme.spacing.sm.value.toDouble())
            MemorySetupPane(model, pool, setup, offered, onChange = { setup = it }) {
                model.memoryRecords.keepTable(setup)
                game = pool.deal(setup, model.now())
                deals += 1
            }
        }
    }
}

/** The run's top bar with its close button, as the board will stand under it. */
private val RUN_BAR_ESTIMATE = 48.dp // card-parity: the run bar's height, for sizing only

/** A player's typed name, or "Player 2". */
internal fun Chrome.memoryName(game: MemoryGame, index: Int): String =
    game.players[index].name?.takeIf { it.isNotBlank() } ?: memoryPlayerDefault.format(index + 1)

internal fun MemoryFace.said(): String = text ?: emoji.orEmpty()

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
    // Per card index, how often it popped and shook ([MemoryCell]).
    val pops = remember { mutableStateMapOf<Int, Int>() }
    val shakes = remember { mutableStateMapOf<Int, Int>() }
    var runCall by remember { mutableStateOf<Int?>(null) }
    var runCalls by remember { mutableIntStateOf(0) }
    var confetti by remember { mutableIntStateOf(0) }

    fun reduce(intent: MemoryIntent) {
        val reduction = MemoryGames.reduce(game, intent)
        game = reduction.game
        for (effect in reduction.effects) when (effect) {
            is MemoryEffect.Speak -> model.speakMemoryFace(effect.text, effect.lang)
            is MemoryEffect.Cued -> (effect.cue as? Cue.Tone)?.let { view.cueTone(it.kind, model.cues) }
            is MemoryEffect.ArmHide -> {
                for (i in game.up) shakes[i] = (shakes[i] ?: 0) + 1
                // why: under TalkBack a timed turn-back would pull the cards away mid-announcement; the next flip turns them.
                if (!model.pronouncer.readsScreenAloud) {
                    hideDelay = effect.delayMs
                    hideToken += 1
                }
            }
            is MemoryEffect.Matched -> {
                val pair = game.cards.indices.filter { game.cards[it].cardId == effect.cardId }
                for (i in pair) pops[i] = (pops[i] ?: 0) + 1
                if (effect.run >= 2) {
                    runCall = effect.run
                    runCalls += 1
                }
                val halves = pair.joinToString(", ") { game.cards[it].face.said() }
                view.announceForAccessibility(
                    if (game.players.size > 1) chrome.a11yMemoryFoundBy.format(chrome.memoryName(game, effect.player), halves)
                    else chrome.a11yMemoryFound.format(halves),
                )
            }
            is MemoryEffect.Passed -> view.announceForAccessibility(chrome.memoryTurn.format(chrome.memoryName(game, effect.player)))
            is MemoryEffect.Finished -> {
                hideDelay = null
                record = model.finishMemory(effect.result)
                result = effect.result
                model.cues.cheer()
            }
        }
    }

    LaunchedEffect(runCalls) {
        if (runCall == null) return@LaunchedEffect
        delay(1_200)
        runCall = null
    }

    LaunchedEffect(hideToken) {
        val wait = hideDelay ?: return@LaunchedEffect
        delay(wait)
        hideDelay = null
        reduce(MemoryIntent.Hide)
    }

    var headerHeight by remember { mutableIntStateOf(0) }
    val shared = game.players.size > 1
    RunFrame(Theme.spacing.lg) {
        RunTopBar(model, game.progress, { model.closeMemory() }, remaining = game.cards.size / 2 - game.found.size)
        BoxWithConstraints(Modifier.weight(1f)) {
            val header = if (shared) with(LocalDensity.current) { headerHeight.toDp() } + Theme.spacing.md else 0.dp
            val grid = boardGrid(game, maxWidth, maxHeight - header)
            val card = grid.card.dp
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
                if (shared) Box(Modifier.onSizeChanged { headerHeight = it.height }) { MemoryHeader(chrome, game) }
                val columns = grid.columns
                for (row in game.cards.indices.chunked(columns)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                        for (slot in row) {
                            val index = grid.slots[slot]
                            MemoryCell(chrome, game, index, grid.row(slot), grid.column(slot), Modifier.width(card), pops[index] ?: 0, shakes[index] ?: 0) {
                                reduce(MemoryIntent.Flip(index, model.now()))
                            }
                        }
                    }
                }
                result?.let {
                    val reveal = remember { BringIntoViewRequester() }
                    // why: a board sized to the screen leaves the result below it; the cleared board scrolls it into view.
                    LaunchedEffect(Unit) { reveal.bringIntoView() }
                    Box(
                        Modifier.bringIntoViewRequester(reveal).clickable(interactionSource = null, indication = null) {
                            confetti += 1
                            model.cues.cheer()
                        },
                    ) { MemoryResultPanel(chrome, game, it, record, again) }
                }
            }
            MemoryRunBanner(chrome, runCall, game, Modifier.align(Alignment.Center))
            if (result != null) Confetti(confetti, Modifier.matchParentSize())
        }
    }
}

/** A run of pairs called out over the board for a moment ([MemoryEffect.Matched.run]). */
@Composable
private fun MemoryRunBanner(chrome: Chrome, run: Int?, game: MemoryGame, modifier: Modifier) {
    AnimatedVisibility(run != null, modifier, enter = scaleIn(initialScale = 0.5f) + fadeIn(), exit = fadeOut()) {
        var shown by remember { mutableIntStateOf(0) }
        if (run != null) shown = run
        Text(
            chrome.memoryRun.format(shown),
            style = MaterialTheme.typography.headlineSmall,
            color = Palette.labelOn(MemoryGame.ink(game.turn)).tint(),
            modifier = Modifier.clip(CircleShape).background(color(MemoryGame.ink(game.turn), Theme.colors))
                .padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.sm)
                .clearAndSetSemantics { },
        )
    }
}

/** The grid that fits the whole board in [width] × [height], laid wide or upright ([MemoryGrid]), so no board scrolls while it is played. */
private fun boardGrid(game: MemoryGame, width: Dp, height: Dp): MemoryGrid =
    MemoryGrid.of(game.cards.size, width.value.toDouble(), height.value.toDouble(), Theme.spacing.sm.value.toDouble())

/** The players' scores and whose turn it is, on a shared board. */
@Composable
private fun MemoryHeader(chrome: Chrome, game: MemoryGame) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            for (index in game.players.indices) {
                val current = index == game.turn && !game.finished
                val tint = color(MemoryGame.ink(index), Theme.colors)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                        .background(if (current) Theme.colors.wash(tint) else Color.Transparent)
                        .border(if (current) 2.dp else 0.dp, tint, MaterialTheme.shapes.medium)
                        .padding(vertical = Theme.spacing.xs)
                        .semantics(mergeDescendants = true) { },
                ) {
                    val crowned = game.players.size > 1 && index in game.winners
                    val name = chrome.memoryName(game, index)
                    Text(if (crowned) "👑 $name" else name, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    AnimatedContent(game.scores[index], transitionSpec = { slideInVertically { it } togetherWith slideOutVertically { -it } }, label = "memoryScore") {
                        Text("$it", style = MaterialTheme.typography.titleMedium, color = tint)
                    }
                }
            }
        }
        if (!game.finished) {
            AnimatedContent(game.turn, transitionSpec = { slideInHorizontally { it } + fadeIn() togetherWith slideOutHorizontally { -it } + fadeOut() }, label = "memoryTurn") {
                Text(chrome.memoryTurn.format(chrome.memoryName(game, it)), style = MaterialTheme.typography.titleMedium, color = color(MemoryGame.ink(it), Theme.colors))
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

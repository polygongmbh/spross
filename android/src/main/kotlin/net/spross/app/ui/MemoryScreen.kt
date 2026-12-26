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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlinx.coroutines.delay
import net.spross.app.AppModel
import net.spross.app.Chrome
import net.spross.app.closeMemory
import net.spross.app.counted
import net.spross.app.finishMemory
import net.spross.app.offers
import net.spross.app.speakMemoryFace
import net.spross.kern.design.Palette
import net.spross.kern.memory.MemoryCardState
import net.spross.kern.memory.MemoryDeck
import net.spross.kern.memory.MemoryEffect
import net.spross.kern.memory.MemoryFace
import net.spross.kern.memory.MemoryGame
import net.spross.kern.memory.MemoryGames
import net.spross.kern.memory.MemoryGrid
import net.spross.kern.memory.MemoryIntent
import net.spross.kern.memory.MemoryPool
import net.spross.kern.memory.MemoryResult
import net.spross.kern.memory.MemorySetup
import net.spross.kern.memory.MemorySize
import net.spross.kern.memory.MemoryTopic
import net.spross.kern.memory.NextStep
import net.spross.kern.session.Cue
import net.spross.kern.trainer.Drill

/**
 * The memory game, opened from its Home card: the setup first, then the board, then the board again.
 * Which words lie on it, what a flip does and who wins are kern's ([MemoryPool], [MemoryGames]);
 * this draws the setup, the grid and the flips, and books what a cleared board leaves ([finishMemory]).
 */
@Composable
fun MemoryScreen(model: AppModel, topic: MemoryTopic? = null) {
    val box = model.box ?: return
    val pool = remember(box.joinStamp) { MemoryPool.of(model.catalog, box, model.trainer.store) }
    var setup by remember { mutableStateOf(MemorySetup.opening(pool, model.memoryRecords.table()).let { if (topic == null) it else pool.dealing(it, MemoryDeck.Topic(topic)) }) }
    var game by remember { mutableStateOf<MemoryGame?>(null) }
    var deals by remember { mutableIntStateOf(0) }
    var titleHeight by remember { mutableIntStateOf(0) }
    BackHandler { model.closeMemory() }

    val dealt = game
    if (dealt != null) {
        key(deals) {
            val next = remember { NextStep.afterBoard(pool, dealt.setup, Drill.entries.filter { model.offers(it) }) }
            MemoryBoard(model, dealt, next, again = {
                game = pool.deal(dealt.setup, model.now())
                deals += 1
            }, change = {
                setup = dealt.setup
                game = null
            })
        }
        return
    }
    // why: the whole window, since the setup's keyboard shrinks the space this screen is laid out in.
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density
    val offered = MemorySize.offered((window.width / density).toDouble(), (window.height / density).toDouble(), Theme.spacing.sm.value.toDouble())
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
        MemorySetupPane(model, pool, setup, offered, onChange = { setup = it }) { picked ->
            model.memoryRecords.keepTable(picked)
            game = pool.deal(picked, model.now())
            deals += 1
        }
    }
}

/** How far a cleared board fades under its result. */
private const val DIMMED_BOARD = 0.35f

private val RESULT_WIDTH = 420.dp

/** A player's typed name, or "Player 2". */
internal fun Chrome.memoryName(game: MemoryGame, index: Int): String =
    game.players[index].name?.takeIf { it.isNotBlank() } ?: memoryPlayerDefault.format(index + 1)

/** Whose turn it is, and whether a found pair gives them another go ([MemoryGame.goesAgain]). */
private fun Chrome.memoryTurnLine(game: MemoryGame): String =
    (if (game.goesAgain) memoryTurnAgain else memoryTurn).format(memoryName(game, game.turn))

internal fun MemoryFace.said(): String = text ?: emoji.orEmpty()

/** A board's time as "1:23". */
internal fun memoryTime(ms: Long): String {
    val seconds = ms / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
private fun MemoryBoard(model: AppModel, dealt: MemoryGame, next: NextStep.Practice?, again: () -> Unit, change: () -> Unit) {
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
                val said = if (game.players.size > 1) chrome.a11yMemoryFoundBy.format(chrome.memoryName(game, effect.player), halves)
                else chrome.a11yMemoryFound.format(halves)
                // why: one announcement, as a second would cut the first off.
                view.announceForAccessibility(listOfNotNull(said, chrome.memoryTurnLine(game).takeIf { game.goesAgain }).joinToString(". "))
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
        RunTopBar(model, game.progress, { model.closeMemory() }, remaining = game.cards.size / 2 - game.found.size, showsMuteButton = true)
        BoxWithConstraints(Modifier.weight(1f)) {
            val header = if (shared) with(LocalDensity.current) { headerHeight.toDp() } + Theme.spacing.md else 0.dp
            val density = LocalDensity.current
            // why: layout rounds every gap and card to whole pixels, and rounding up would make a board that fits scroll.
            val gap = with(density) { Theme.spacing.sm.roundToPx().toDp() }
            val grid = boardGrid(game, maxWidth, maxHeight - header, gap)
            val faceScale = LocalWindowTypeScale.current?.let { grid.faceScale(it).toFloat() } ?: 1f
            val card = with(density) { DpSize(floor(grid.card.dp.toPx()).toDp(), floor(grid.cardHeight.dp.toPx()).toDp()) }
            Column(Modifier.fillMaxSize().alpha(if (result == null) 1f else DIMMED_BOARD).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
                if (shared) Box(Modifier.onSizeChanged { headerHeight = it.height }) { MemoryHeader(chrome, game) }
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (row in game.cards.indices.chunked(grid.columns)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                            for (slot in row) {
                                val index = grid.slots[slot]
                                MemoryCell(chrome, game, index, grid.row(slot), grid.column(slot), card, faceScale, pops[index] ?: 0, shakes[index] ?: 0) {
                                    reduce(MemoryIntent.Flip(index, model.now()))
                                }
                            }
                        }
                    }
                }
            }
            MemoryRunBanner(chrome, runCall, game, Modifier.align(Alignment.Center))
            result?.let {
                // why: the board fills the window, so the result lies over it rather than under it.
                Box(Modifier.matchParentSize().clickable(interactionSource = null, indication = null) {}, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.widthIn(max = RESULT_WIDTH).padding(Theme.spacing.lg)
                            .clickable(interactionSource = null, indication = null) {
                                confetti += 1
                                model.cues.cheer()
                            },
                    ) { MemoryResultPanel(chrome, game, it, record, next, model::open, again, change) }
                }
                Confetti(confetti, Modifier.matchParentSize())
            }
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
private fun boardGrid(game: MemoryGame, width: Dp, height: Dp, gap: Dp): MemoryGrid =
    MemoryGrid.of(game.cards.size, width.value.toDouble(), height.value.toDouble(), gap.value.toDouble())

/** The players' scores and whose turn it is, on a shared board. */
@Composable
private fun MemoryHeader(chrome: Chrome, game: MemoryGame) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            for (index in game.players.indices) {
                val current = index == game.turn && !game.finished
                val fill = color(MemoryGame.ink(index), Theme.colors)
                val tint = if (current) Palette.labelOn(MemoryGame.ink(index)).tint() else fill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                        .background(if (current) fill else Color.Transparent)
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
            AnimatedContent(game.turn to chrome.memoryTurnLine(game), transitionSpec = { slideInHorizontally { it } + fadeIn() togetherWith slideOutHorizontally { -it } + fadeOut() }, label = "memoryTurn") { (player, line) ->
                Text(line, style = MaterialTheme.typography.titleMedium, color = color(MemoryGame.ink(player), Theme.colors))
            }
        }
    }
}

@Composable
private fun MemoryResultPanel(chrome: Chrome, game: MemoryGame, result: MemoryResult, record: Boolean, next: NextStep.Practice?, practice: (Drill) -> Unit, again: () -> Unit, change: () -> Unit) {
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
        next?.let { step ->
            NextStepButton("${step.drill.emoji} ${step.drill.title(chrome)} · ${chrome.trainerSprosse.format(chrome.counted(step.sprosse))}", step.opens, chrome) { practice(step.drill) }
        }
        TextButton(onClick = change, modifier = Modifier.fillMaxWidth()) { Text(chrome.memoryResultChange) }
    }
}

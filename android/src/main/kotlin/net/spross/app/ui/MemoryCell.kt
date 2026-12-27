package net.spross.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.coroutines.delay
import net.spross.app.Chrome
import net.spross.kern.design.Palette
import net.spross.kern.memory.MemoryCardState
import net.spross.kern.memory.MemoryGame

/**
 * One card of the memory grid: its back while face down, its word or picture on the shared [AnswerTile] once turned ([CardTurn]).
 * On a shared board a found card wears its finder's ink and name ([MemoryGame.finderInk]).
 */
@Composable
internal fun MemoryCell(chrome: Chrome, game: MemoryGame, index: Int, row: Int, column: Int, size: DpSize, faceScale: Float, pop: Int, shake: Int, onFlip: () -> Unit) {
    val face = game.cards[index].face
    val state = game.state(index)
    val angle = CardTurn.angle(game.faceUp(index), label = "memoryFlip")
    val picked = game.setup.open && (state == MemoryCardState.Up || state == MemoryCardState.Missed)
    val position = chrome.a11yMemoryCell.format(row, column)
    // Springs up as its pair is found, shakes as half of a miss, each once the flip has shown the face.
    val scale = remember { Animatable(1f) }
    val nudge = remember { Animatable(0f) }
    LaunchedEffect(pop) {
        if (pop == 0) return@LaunchedEffect
        delay(TURNED_MS)
        scale.animateTo(1.14f, spring(stiffness = Spring.StiffnessMedium))
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    LaunchedEffect(shake) {
        if (shake == 0) return@LaunchedEffect
        delay(TURNED_MS)
        nudge.animateTo(0f, keyframes { durationMillis = 280; -6f at 60; 6f at 140; -4f at 220 })
    }
    val finderInk = game.finderInk(index)
    val finder = finderInk?.let { color(it, Theme.colors) }
    val finderName = game.foundBy(index)?.let { chrome.memoryName(game, it) }
    val word = MaterialTheme.typography.titleSmall.scaled(faceScale)
    val picture = (if (face.text == null) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall).scaled(faceScale)
    val gap = Theme.spacing.xs
    // The finder's name takes the card's foot, and the face lies above it.
    val foot = if (finder != null) with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() } else 0.dp
    // A picture over a word on a low card: the word keeps one line, and the picture shrinks into what is left.
    val left = with(LocalDensity.current) { (size.height - foot - gap).toPx() - word.lineHeight.toPx() }
    val low = face.emoji != null && face.text != null &&
        with(LocalDensity.current) { left < picture.lineHeight.toPx() + word.lineHeight.toPx() + 2 * gap.toPx() }
    // why: over the finder's name a low card has no room for both, so the word takes the picture's place.
    val named = low && finder != null
    AnswerTile(
        look = game.look(index),
        enabled = (state == MemoryCardState.Down || picked) && !game.finished,
        onClick = onFlip,
        angle = angle,
        ink = finder,
        back = game.turnInk?.let { color(it, Theme.colors) },
        // why: the finder's name says the pair is found, and the mark would cover a long word.
        marked = finder == null,
        modifier = Modifier.size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                translationX = nudge.value * density
            }
            .semantics {
                when (state) {
                    MemoryCardState.Down -> if (game.setup.open) {
                        contentDescription = face.said()
                        stateDescription = position
                    } else {
                        contentDescription = position
                        stateDescription = chrome.a11yMemoryDown
                    }
                    MemoryCardState.Found -> {
                        contentDescription = if (finder != null && finderName != null) {
                            chrome.a11yMemoryFoundBy.format(finderName, face.said())
                        } else {
                            chrome.a11yMemoryFound.format(face.said())
                        }
                        stateDescription = position
                    }
                    else -> stateDescription = position
                }
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (low) 0.dp else gap),
            modifier = Modifier.padding(bottom = foot).then(if (low) Modifier.padding(horizontal = gap) else Modifier.padding(gap)),
        ) {
            face.emoji?.takeIf { !named }?.let {
                val fitted = with(LocalDensity.current) { (left / EMOJI_LINE).toSp() }
                val style = if (low && fitted < picture.fontSize) picture.copy(fontSize = fitted, lineHeight = EMOJI_LINE.em) else picture
                Text(it, style = style, maxLines = 1, autoSize = digitsAutoSize(it, style.fontSize), modifier = Modifier.clearAndSetSemantics { })
            }
            val text = face.text
            val lang = face.lang
            if (text != null && lang != null) {
                Text(
                    localizedTarget(text, lang),
                    style = word,
                    textAlign = TextAlign.Center,
                    maxLines = if (low && !named) 1 else 2,
                    autoSize = WholeWordsAutoSize(min = word.fontSize * 0.6f, max = word.fontSize),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (finder != null && finderName != null) {
            Text(
                finderName,
                style = MaterialTheme.typography.labelSmall,
                color = Palette.labelOn(finderInk).tint(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(finder)
                    .padding(horizontal = Theme.spacing.xs).clearAndSetSemantics { },
            )
        }
    }
}

private fun TextStyle.scaled(by: Float): TextStyle = copy(fontSize = fontSize * by, lineHeight = lineHeight * by)

/** Shrinks a [picture] of digits to its card's width: a million is far wider than an emoji, which keeps its size. */
internal fun digitsAutoSize(picture: String, size: TextUnit): TextAutoSize? =
    if (picture.any(Char::isDigit)) WholeWordsAutoSize(min = size * 0.3f, max = size) else null

/** An emoji's line over its font size. */
private const val EMOJI_LINE = 1.2f

/** How long the flip takes before a pop or shake starts, so it lands on the face. */
private const val TURNED_MS = 300L

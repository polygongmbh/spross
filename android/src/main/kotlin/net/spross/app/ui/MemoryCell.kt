package net.spross.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.spross.app.Chrome
import net.spross.kern.design.Palette
import net.spross.kern.memory.MemoryCardState
import net.spross.kern.memory.MemoryGame

/**
 * One card of the memory grid: its back while face down, its word or picture once turned ([CardTurn]).
 * On a shared board a found card wears its finder's ink and name ([MemoryGame.finderInk]).
 */
@Composable
internal fun MemoryCell(chrome: Chrome, game: MemoryGame, index: Int, row: Int, column: Int, modifier: Modifier, pop: Int, shake: Int, onFlip: () -> Unit) {
    val face = game.cards[index].face
    val state = game.state(index)
    val angle = CardTurn.angle(game.faceUp(index), label = "memoryFlip")
    val picked = game.setup.open && (state == MemoryCardState.Up || state == MemoryCardState.Missed)
    val position = chrome.a11yMemoryCell.format(row, column)
    val palette = Theme.colors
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
    val finder = finderInk?.let { color(it, palette) }
    val finderName = game.foundBy(index)?.let { chrome.memoryName(game, it) }
    Box(
        modifier = modifier
            .aspectRatio(0.75f)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                translationX = nudge.value * density
            }
            .cardTurn(angle)
            .clip(MaterialTheme.shapes.medium)
            .background(
                when {
                    !CardTurn.faceShows(angle) -> CardTurn.back
                    finder != null -> palette.wash(finder)
                    state == MemoryCardState.Found -> palette.wash(palette.success)
                    else -> palette.wash(palette.accent, Palette.FACE_WASH)
                },
            )
            .then(
                when {
                    finder != null && CardTurn.faceShows(angle) -> Modifier.border(2.dp, finder, MaterialTheme.shapes.medium)
                    picked -> Modifier.border(2.dp, palette.accent, MaterialTheme.shapes.medium)
                    else -> Modifier
                },
            )
            .semantics(mergeDescendants = true) {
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
            }
            .clickable(enabled = (state == MemoryCardState.Down || picked) && !game.finished, role = Role.Button, onClick = onFlip),
        contentAlignment = Alignment.Center,
    ) {
        if (CardTurn.faceShows(angle)) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
                modifier = Modifier.padding(Theme.spacing.xs),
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
            if (finder != null && finderName != null) {
                Text(
                    finderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = finderInk?.let { Palette.labelOn(it).tint() } ?: palette.onColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(finder)
                        .padding(horizontal = Theme.spacing.xs).clearAndSetSemantics { },
                )
            }
        } else {
            CardTurn.BackMark()
        }
    }
}

/** How long the flip takes before a pop or shake starts, so it lands on the face. */
private const val TURNED_MS = 300L

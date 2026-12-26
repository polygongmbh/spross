package net.spross.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.spross.app.Chrome
import net.spross.kern.design.ChoiceVerdict
import net.spross.kern.design.Palette
import net.spross.kern.design.TileLook

/**
 * The one tile an answer is tapped on, whichever surface asks: a choice, a face of a pairs board, a memory card.
 * It draws kern's [TileLook] around [content], which brings its own padding; [modifier] sizes it.
 */
@Composable
fun AnswerTile(
    look: TileLook,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The least a tile sized by its text stands tall; one sized by [modifier] leaves it. */
    minHeight: Dp = Dp.Unspecified,
    /** Where a tile with a back stands in its turn ([CardTurn.angle]). */
    angle: Float = 0f,
    /** Whose found pair this is on a shared memory board: their ink in place of the verdict's green. */
    ink: Color? = null,
    /** The color of the back of a tile that has one; null the accent. */
    back: Color? = null,
    /** Whether the verdict's mark shows; a tile that says the verdict another way leaves it out. */
    marked: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = Theme.colors
    val verdictInk = when (look) {
        TileLook.Right -> ink ?: palette.success
        TileLook.Wrong -> palette.wrong
        TileLook.Resting, TileLook.Selected -> null
    }
    val target = verdictInk?.let { palette.wash(it, Palette.TILE_WASH) } ?: palette.surfaceTint
    // why: fill and mark ease into the verdict instead of snapping the instant a tap lands.
    val fill by animateColorAsState(target, turnTween(), label = "tileFill")
    val markAlpha by animateFloatAsState(if (look.mark != null) 1f else 0f, turnTween(), label = "tileMark")
    val faceShows = CardTurn.faceShows(angle)
    val backInk by animateColorAsState(back ?: palette.accent, turnTween(), label = "tileBack")
    val container = if (faceShows) fill else palette.wash(backInk)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(0.dp),
        border = when {
            !faceShows || look == TileLook.Resting -> ButtonDefaults.outlinedButtonBorder()
            else -> BorderStroke(2.dp, verdictInk?.copy(alpha = Palette.EDGE.toFloat()) ?: palette.accent)
        },
        modifier = modifier.cardTurn(angle).heightIn(min = minHeight),
        // why: a tile goes dead once judged, and a disabled button must not fade the verdict.
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = container,
            disabledContainerColor = container,
            disabledContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        // why: a button passes its own least height on to nothing inside, and the mark belongs in the tile's corner, clear of the text.
        Box(Modifier.fillMaxSize().heightIn(min = minHeight), contentAlignment = Alignment.Center) {
            // why: a hidden face keeps its size, so nothing reflows as it turns up, and says nothing.
            Box(
                Modifier.fillMaxSize().heightIn(min = minHeight).then(if (faceShows) Modifier else Modifier.alpha(0f).clearAndSetSemantics {}),
                contentAlignment = Alignment.Center,
                content = content,
            )
            if (faceShows) {
                look.mark?.takeIf { marked }?.let { MarkIcon(it, Modifier.align(Alignment.TopEnd).padding(Theme.spacing.sm).size(20.dp).alpha(markAlpha)) }
            } else {
                CardTurn.BackMark(backInk)
            }
        }
    }
}

/** The look's verdict in words, as the tile's state. */
fun SemanticsPropertyReceiver.tileVerdict(look: TileLook, chrome: Chrome) {
    when (look.verdict) {
        ChoiceVerdict.Correct -> stateDescription = chrome.a11yVerdictCorrect
        ChoiceVerdict.Wrong -> stateDescription = chrome.a11yVerdictWrong
        null -> {}
    }
}

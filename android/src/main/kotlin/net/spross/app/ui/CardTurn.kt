package net.spross.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * A card turning about its vertical axis between its back and its face:
 * the memory game's cards, and the choice tiles while they wait out the recall pause.
 * A face-up card rests unturned and a face-down one half a turn round,
 * so a card that is never turned is drawn plainly and its face never needs turning back to read.
 */
object CardTurn {

    /** The angle the card stands at, eased toward [faceUp]. */
    // why: Compose scales this by the system's animator setting, so "Remove animations" turns the card at once.
    @Composable
    fun angle(faceUp: Boolean, label: String): Float =
        animateFloatAsState(if (faceUp) 0f else -180f, turnTween(), label = label).value

    /** Whether the face is the side showing at [angle]: short of edge-on. */
    fun faceShows(angle: Float): Boolean = angle > -90f

    /** What a face-down card is filled with: the accent's wash. */
    val back: Color
        @Composable get() = Theme.colors.wash(Theme.colors.accent)

    /** The leaf a face-down card carries on [back], centered by its card. */
    @Composable
    fun BackMark(modifier: Modifier = Modifier) {
        Icon(
            SprossIcons.Leaf,
            contentDescription = null,
            tint = Theme.colors.accent,
            // why: the back is the side turned round, so the leaf is turned once more to read the right way.
            modifier = modifier.graphicsLayer { rotationY = 180f }.size(28.dp),
        )
    }
}

/** Stands the card at [angle] ([CardTurn.angle]). */
fun Modifier.cardTurn(angle: Float): Modifier = graphicsLayer { rotationY = angle; cameraDistance = 12 * density }

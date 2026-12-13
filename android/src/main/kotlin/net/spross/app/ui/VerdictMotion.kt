package net.spross.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import net.spross.kern.design.VerdictMotion

/**
 * Springs or shakes the element once as [motion] turns to Pop or Shake (kern's [VerdictMotion]);
 * with the system's animations off the animator scale settles both at once.
 */
@Composable
fun Modifier.verdictMotion(motion: VerdictMotion): Modifier {
    val scale = remember { Animatable(1f) }
    val nudge = remember { Animatable(0f) }
    LaunchedEffect(motion) {
        when (motion) {
            VerdictMotion.Pop -> {
                scale.animateTo(1.08f, spring(stiffness = Spring.StiffnessMedium))
                scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            }
            VerdictMotion.Shake -> nudge.animateTo(0f, keyframes { durationMillis = 280; -8f at 60; 8f at 140; -5f at 220 })
            VerdictMotion.None -> {}
        }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        translationX = nudge.value * density
    }
}

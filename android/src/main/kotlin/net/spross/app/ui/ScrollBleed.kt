package net.spross.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset

/**
 * A vertical scroll whose clip reaches [bleed] past each side of the column it sits in, the screen's margin:
 * the scroll container clips to its own bounds, and a field that pops or shakes there was cut at its edge.
 * The content keeps the column's own width.
 */
fun Modifier.verticalScrollBleeding(state: ScrollState, bleed: Dp = Theme.spacing.lg): Modifier =
    layout { measurable, constraints ->
        val extra = bleed.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = 2 * extra))
        layout(placeable.width - 2 * extra, placeable.height) { placeable.place(-extra, 0) }
    }
        .verticalScroll(state)
        .padding(horizontal = bleed)

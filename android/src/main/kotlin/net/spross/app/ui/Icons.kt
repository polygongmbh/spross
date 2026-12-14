package net.spross.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The app's affordances, drawn.
 *
 * Everything a learner is meant to ACT on — close, go deeper, hear it, the three verdicts —
 * is a vector here, never a character in a `Text`: a symbol glyph is not in Nunito (the
 * theme's own note says so for `♀` and `✔`) and falls to the platform symbol font at a
 * different optical weight from the words around it, and an emoji is multi-color artwork
 * that cannot take a tint.
 *
 * They are cut to one system: a 24 unit box, a 2 unit stroke, round caps and joins.
 * They are drawn in black and TINTED — `Icon` color-filters the whole vector:
 * a status mark in its one color through [MarkIcon], every other glyph at the call site
 * in `Theme.colors` like the text it sits with.
 *
 * PICTURES are not affordances and stay emoji: the card's own illustration, the sprout, the
 * Workshop's 🔢 and 🔤. Those carry the app's warmth and the iOS cut keeps them too — it
 * spends SF Symbols on exactly the same set as this file.
 */
object SprossIcons {

    /** Dismiss — the session's corner, a sheet, a search field. Also the "missed it" verdict. */
    val Close = stroked("Close") {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }

    /** A settled word or shelf: a scalloped seal with a check cut out (Material's "verified"). */
    val Seal: ImageVector = ImageVector.Builder(
        name = "Seal", defaultWidth = SIZE.dp, defaultHeight = SIZE.dp, viewportWidth = SIZE, viewportHeight = SIZE,
    ).addPath(
        addPathNodes(
            "M23,12l-2.44,-2.79l0.34,-3.69l-3.61,-0.82L15.4,1.5L12,2.96L8.6,1.5L6.71,4.69L3.1,5.5L3.44,9.2L1,12" +
                "l2.44,2.79l-0.34,3.7l3.61,0.82L8.6,22.5l3.4,-1.47l3.4,1.46l1.89,-3.19l3.61,-0.82l-0.34,-3.69L23,12z" +
                "M10.09,16.72l-3.8,-3.81l1.48,-1.48l2.32,2.33l5.85,-5.87l1.48,1.48L10.09,16.72z",
        ),
        fill = SolidColor(Color.Black),
    ).build()

    /** The back of a face-down card. */
    val Leaf = stroked("Leaf") {
        moveTo(5f, 19f)
        curveTo(4f, 10f, 10f, 4f, 20f, 4f)
        curveTo(20f, 14f, 14f, 20f, 5f, 19f)
        close()
        moveTo(5f, 19f); lineTo(13f, 11f)
        moveTo(5f, 19f); lineTo(3f, 21f)
    }

    /** Confirmed — a right answer, the verdict that says it came. */
    val Check = stroked("Check") {
        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 6.5f)
    }

    /** The middle verdict: it came, but it cost something. A mark with no direction to it. */
    val Dot = filled("Dot") {
        moveTo(12f, 7f)
        arcToRelative(5f, 5f, 0f, true, false, 0f, 10f)
        arcToRelative(5f, 5f, 0f, true, false, 0f, -10f)
        close()
    }

    /** This row opens something. */
    val ChevronRight = stroked("ChevronRight") {
        moveTo(9.5f, 5f); lineTo(16.5f, 12f); lineTo(9.5f, 19f)
    }

    /** Back out of a screen the run pushed. The bar's own way out, where a ✕ would be a blob. */
    val ArrowLeft = stroked("ArrowLeft") {
        moveTo(19f, 12f); lineTo(5f, 12f)
        moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
    }

    /** Go on — a finished round carried on into more. Material's `double_arrow`, stroked. */
    val DoubleArrow = stroked("DoubleArrow") {
        moveTo(5.5f, 6f); lineTo(11.5f, 12f); lineTo(5.5f, 18f)
        moveTo(12.5f, 6f); lineTo(18.5f, 12f); lineTo(12.5f, 18f)
    }

    /** This block folds open. */
    val ChevronDown = stroked("ChevronDown") {
        moveTo(5f, 9.5f); lineTo(12f, 16.5f); lineTo(19f, 9.5f)
    }

    /** Add a word of the learner's own. */
    val Plus = stroked("Plus") {
        moveTo(12f, 5f); lineTo(12f, 19f)
        moveTo(5f, 12f); lineTo(19f, 12f)
    }

    /** Something brought in from outside: a backup imported. */
    val Import = stroked("Import") {
        moveTo(5f, 14f); lineTo(5f, 19f); lineTo(19f, 19f); lineTo(19f, 14f)
        moveTo(12f, 4f); lineTo(12f, 14f)
        moveTo(8f, 10f); lineTo(12f, 14f); lineTo(16f, 10f)
    }

    /** Something sent out: a backup exported. [Import]'s tray with the arrow leaving it. */
    val Export = stroked("Export") {
        moveTo(5f, 14f); lineTo(5f, 19f); lineTo(19f, 19f); lineTo(19f, 14f)
        moveTo(12f, 15f); lineTo(12f, 4f)
        moveTo(8f, 8f); lineTo(12f, 4f); lineTo(16f, 8f)
    }

    /** Back to the start: a counterclockwise turn, for a reset. */
    val Reset = stroked("Reset") {
        moveTo(12f, 4f); arcTo(8f, 8f, 0f, true, true, 4f, 12f)
        moveTo(15f, 1f); lineTo(12f, 4f); lineTo(15f, 7f)
    }

    /** Reminders: a bell. */
    val Bell = stroked("Bell") {
        moveTo(6f, 16f); lineTo(6f, 11f); quadTo(6f, 5f, 12f, 5f); quadTo(18f, 5f, 18f, 11f)
        lineTo(18f, 16f); lineTo(20f, 18f); lineTo(4f, 18f); close()
        moveTo(10f, 21f); lineTo(14f, 21f)
        moveTo(12f, 3f); lineTo(12f, 5f)
    }

    /** The learner: a head and shoulders. */
    val Person = stroked("Person") {
        moveTo(12f, 4f); arcTo(4f, 4f, 0f, true, true, 12f, 12f); arcTo(4f, 4f, 0f, true, true, 12f, 4f)
        moveTo(4.5f, 20f); quadTo(5f, 14.5f, 12f, 14.5f); quadTo(19f, 14.5f, 19.5f, 20f)
    }

    /** Kept for later: an archive box, for the backup. */
    val Archive = stroked("Archive") {
        moveTo(3f, 5f); lineTo(21f, 5f); lineTo(21f, 9f); lineTo(3f, 9f); close()
        moveTo(4.5f, 9f); lineTo(4.5f, 19f); lineTo(19.5f, 19f); lineTo(19.5f, 9f)
        moveTo(10f, 13f); lineTo(14f, 13f)
    }

    /** Sync: two arrows chasing each other round a circle. */
    val Sync = stroked("Sync") {
        moveTo(5f, 12f); arcTo(7f, 7f, 0f, false, true, 19f, 12f)
        moveTo(16.5f, 9.5f); lineTo(19f, 12f); lineTo(21.5f, 9.5f)
        moveTo(19f, 12f); arcTo(7f, 7f, 0f, false, true, 5f, 12f)
        moveTo(2.5f, 14.5f); lineTo(5f, 12f); lineTo(7.5f, 14.5f)
    }

    /**
     * A word queued for a round: an inbox, and the arrow dropping into its tray. The closed
     * box is what keeps it from reading as [Import]'s download.
     */
    val QueueIn = stroked("QueueIn") {
        inbox()
        moveTo(12f, 6.5f); lineTo(12f, 12f)
        moveTo(9.5f, 9.5f); lineTo(12f, 12f); lineTo(14.5f, 9.5f)
    }

    /** Take a word back out — [QueueIn] run in reverse. */
    val QueueOut = stroked("QueueOut") {
        inbox()
        moveTo(12f, 12f); lineTo(12f, 6.5f)
        moveTo(9.5f, 9f); lineTo(12f, 6.5f); lineTo(14.5f, 9f)
    }

    /** What the answer owes back: the turn from what was written down to the form beside it. */
    val CornerDownRight = stroked("CornerDownRight") {
        moveTo(6f, 5f); lineTo(6f, 15f); lineTo(18f, 15f)
        moveTo(14f, 11f); lineTo(18f, 15f); lineTo(14f, 19f)
    }

    /** Write to the address the app answers on. The iOS cut spends `envelope` here. */
    val Envelope = stroked("Envelope") {
        moveTo(3.5f, 6f); lineTo(20.5f, 6f); lineTo(20.5f, 18f); lineTo(3.5f, 18f); close()
        moveTo(3.5f, 6.5f); lineTo(12f, 13f); lineTo(20.5f, 6.5f)
    }

    /** A page outside the app: a credit row's file on Commons. `arrow.up.right.square` on iOS. */
    val ExternalLink = stroked("ExternalLink") {
        moveTo(18f, 13.5f); lineTo(18f, 19f); lineTo(5f, 19f); lineTo(5f, 6f); lineTo(10.5f, 6f)
        moveTo(13f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 11f)
        moveTo(19.5f, 4.5f); lineTo(11f, 13f)
    }

    /**
     * What this build is made of — the voices, their licenses, the Impressum.
     * `info.circle` on the other phone. The tittle is a capped hair of a stroke, which the
     * round cap renders as the dot; a filled one would need a second path.
     */
    val Info = stroked("Info") {
        moveTo(12f, 3.5f)
        arcToRelative(8.5f, 8.5f, 0f, true, false, 0f, 17f)
        arcToRelative(8.5f, 8.5f, 0f, true, false, 0f, -17f)
        close()
        moveTo(12f, 11f); lineTo(12f, 16.5f)
        moveTo(12f, 7.6f); lineTo(12f, 7.7f)
    }

    /** Let it run on. A transport control, so it is a shape rather than a stroke. */
    val Play = filled("Play") {
        moveTo(7.5f, 4.5f); lineTo(19f, 12f); lineTo(7.5f, 19.5f); close()
    }

    /** Hold it where it is. */
    val Pause = filled("Pause") {
        moveTo(7.5f, 5f); lineTo(10.5f, 5f); lineTo(10.5f, 19f); lineTo(7.5f, 19f); close()
        moveTo(13.5f, 5f); lineTo(16.5f, 5f); lineTo(16.5f, 19f); lineTo(13.5f, 19f); close()
    }

    /** The next word, asked for. */
    val SkipNext = filled("SkipNext") {
        moveTo(5.5f, 5f); lineTo(15f, 12f); lineTo(5.5f, 19f); close()
        moveTo(16.5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(16.5f, 19f); close()
    }

    /** Back: the word on air from its start, then the one before. [SkipNext], mirrored. */
    val SkipPrevious = filled("SkipPrevious") {
        moveTo(18.5f, 5f); lineTo(9f, 12f); lineTo(18.5f, 19f); close()
        moveTo(7.5f, 5f); lineTo(5f, 5f); lineTo(5f, 19f); lineTo(7.5f, 19f); close()
    }

    /** The learned language's rules sheet: an open book. `book` on iOS. */
    val Book = stroked("Book") {
        moveTo(12f, 6.5f); quadTo(8f, 4.5f, 3f, 5f); lineTo(3f, 18.5f); quadTo(8f, 18f, 12f, 20f)
        quadTo(16f, 18f, 21f, 18.5f); lineTo(21f, 5f); quadTo(16f, 4.5f, 12f, 6.5f); close()
        moveTo(12f, 6.5f); lineTo(12f, 20f)
    }

    /** Search the orchard: a lens and its handle. `magnifyingglass` on iOS. */
    val Search = stroked("Search") {
        moveTo(10.5f, 3.5f); arcTo(7f, 7f, 0f, true, true, 10.5f, 17.5f); arcTo(7f, 7f, 0f, true, true, 10.5f, 3.5f); close()
        moveTo(15.5f, 15.5f); lineTo(20.5f, 20.5f)
    }

    /** Talk it over — the words a round just left warm. `bubble.left.and.bubble.right` on iOS. */
    val Chat = stroked("Chat") {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(10f, 16f)
        lineTo(6f, 19.5f); lineTo(6f, 16f); lineTo(4f, 16f); close()
    }

    /**
     * The bedtime. A crescent rather than 🌙: an affordance is a tintable vector here, and
     * the emoji it replaces was multi-color artwork that took no tint at all.
     */
    val Moon = stroked("Moon") {
        moveTo(21f, 12.79f)
        arcTo(9f, 9f, 0f, true, true, 11.21f, 3f)
        arcTo(7f, 7f, 0f, false, false, 21f, 12.79f)
        close()
    }

    /** Something to say about the word on air — `flag` on iOS. */
    val Flag = stroked("Flag") {
        moveTo(5f, 21f); lineTo(5f, 4f)
        lineTo(19f, 4f); lineTo(16f, 8.5f); lineTo(19f, 13f); lineTo(5f, 13f)
    }

    /** The same flag once the word carries a report — `flag.fill` on iOS. */
    val FlagFilled = filled("FlagFilled") {
        moveTo(4f, 3f); lineTo(20.5f, 3f); lineTo(17.2f, 8.5f); lineTo(20.5f, 14f)
        lineTo(6f, 14f); lineTo(6f, 21f); lineTo(4f, 21f); close()
    }

    /** Hear it. The cone is filled and the waves are stroked, as one glyph. */
    val Speaker = ImageVector.Builder(
        name = "Speaker",
        defaultWidth = SIZE.dp,
        defaultHeight = SIZE.dp,
        viewportWidth = SIZE,
        viewportHeight = SIZE,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 4.5f); lineTo(12f, 19.5f)
            lineTo(7f, 15f); lineTo(3f, 15f); close()
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(15.5f, 9f); quadTo(17.5f, 12f, 15.5f, 15f)
            moveTo(18.5f, 6.5f); quadTo(22f, 12f, 18.5f, 17.5f)
        }
    }.build()

    /** Silenced — the same cone, with the waves struck out rather than absent. */
    val SpeakerOff = ImageVector.Builder(
        name = "SpeakerOff",
        defaultWidth = SIZE.dp,
        defaultHeight = SIZE.dp,
        viewportWidth = SIZE,
        viewportHeight = SIZE,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 4.5f); lineTo(12f, 19.5f)
            lineTo(7f, 15f); lineTo(3f, 15f); close()
        }
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(16f, 9.5f); lineTo(21.5f, 14.5f)
            moveTo(21.5f, 9.5f); lineTo(16f, 14.5f)
        }
    }.build()
}

private const val SIZE = 24f
private const val STROKE = 2f

/** One stroked glyph on the shared grid — the weight and the caps are not per-icon choices. */
private fun stroked(name: String, path: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = SIZE.dp,
        defaultHeight = SIZE.dp,
        viewportWidth = SIZE,
        viewportHeight = SIZE,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = path,
        )
    }.build()

/** …and one solid glyph, for the marks that are a shape rather than a stroke. */
private fun filled(name: String, path: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = SIZE.dp,
        defaultHeight = SIZE.dp,
        viewportWidth = SIZE,
        viewportHeight = SIZE,
    ).apply {
        path(fill = SolidColor(Color.Black), pathBuilder = path)
    }.build()

/** The box [SprossIcons.QueueIn] and [SprossIcons.QueueOut] share, with its tray dipped in. */
private fun PathBuilder.inbox() {
    moveTo(4f, 4f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(4f, 20f); close()
    moveTo(4f, 14f); lineTo(8.5f, 14f)
    quadTo(9f, 17f, 12f, 17f); quadTo(15f, 17f, 15.5f, 14f)
    lineTo(20f, 14f)
}

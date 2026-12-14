package net.spross.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import net.spross.app.R

/**
 * The app's affordances, drawn.
 *
 * Everything a learner is meant to ACT on — close, go deeper, hear it, the three verdicts —
 * is a vector here, never a character in a `Text`: a symbol glyph is not in Nunito (the
 * theme's own note says so for `♀` and `✔`) and falls to the platform symbol font at a
 * different optical weight from the words around it, and an emoji is multi-color artwork
 * that cannot take a tint.
 *
 * They are Material Symbols Rounded (Apache 2.0) — weight 400, grade 0, 24 dp optical size,
 * the set [SectionIcons] is cut from too — as the vector drawables Google hands out,
 * unedited in `res/drawable` under their own file names so they can be fetched again.
 * They are TINTED: `Icon` color-filters the whole vector, a status mark in its one color
 * through [MarkIcon], every other glyph at the call site in `Theme.colors` like the text it sits with.
 * The shade's transport actions take the same drawables by resource id.
 *
 * PICTURES are not affordances and stay emoji: the card's own illustration, the sprout, the
 * Workshop's 🔢 and 🔤. Those carry the app's warmth and the iOS cut keeps them too — it
 * spends SF Symbols on exactly the same set as this file.
 */
object SprossIcons {

    /** Dismiss — the session's corner, a sheet, a search field. Also the "missed it" verdict. */
    val Close: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.close_24px)

    /** A settled word or shelf: a scalloped seal with a check cut out. */
    val Seal: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.verified_fill1_24px)

    /** The back of a face-down card. */
    val Leaf: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.eco_24px)

    /** Confirmed — a right answer, the verdict that says it came. */
    val Check: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.check_24px)

    /** This row opens something. */
    val ChevronRight: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.chevron_right_24px)

    /** Back out of a screen the run pushed. The bar's own way out, where a ✕ would be a blob. */
    val ArrowLeft: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.arrow_back_24px)

    /** Go on — a finished round carried on into more. */
    val DoubleArrow: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.keyboard_double_arrow_right_24px)

    /** This block folds open. */
    val ChevronDown: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.expand_more_24px)

    /** Add a word of the learner's own. */
    val Plus: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.add_24px)

    /** Something brought in from outside: a backup imported. */
    val Import: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.download_24px)

    /** Something sent out: a backup exported. */
    val Export: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.upload_24px)

    /** Back to the start, for a reset. */
    val Reset: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.restart_alt_24px)

    /** Reminders: a bell. */
    val Bell: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.notifications_24px)

    /** The learner: a head and shoulders. */
    val Person: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.person_24px)

    /** Kept for later: an archive box, for the backup. */
    val Archive: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.archive_24px)

    /** Sync: two arrows chasing each other round a circle. */
    val Sync: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.sync_24px)

    /** A word queued for a round: an inbox with the arrow dropping in, which keeps it from reading as [Import]'s download. */
    val QueueIn: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.move_to_inbox_24px)

    /** Take a word back out — [QueueIn] run in reverse. */
    val QueueOut: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.outbox_24px)

    /** What the answer owes back: the turn from what was written down to the form beside it. */
    val CornerDownRight: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.subdirectory_arrow_right_24px)

    /** Write to the address the app answers on. The iOS cut spends `envelope` here. */
    val Envelope: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.mail_24px)

    /** A page outside the app: a credit row's file on Commons. `arrow.up.right.square` on iOS. */
    val ExternalLink: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.open_in_new_24px)

    /** What this build is made of — the voices, their licenses, the Impressum. `info.circle` on the other phone. */
    val Info: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.info_24px)

    /** Let it run on. */
    val Play: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.play_arrow_24px)

    /** Hold it where it is. */
    val Pause: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.pause_24px)

    /** The next word, asked for. */
    val SkipNext: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.skip_next_24px)

    /** Back: the word on air from its start, then the one before. */
    val SkipPrevious: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.skip_previous_24px)

    /** The learned language's rules sheet: an open book. `book` on iOS. */
    val Book: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.menu_book_24px)

    /** Search the orchard: a lens and its handle. `magnifyingglass` on iOS. */
    val Search: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.search_24px)

    /** Talk it over — the words a round just left warm. `bubble.left.and.bubble.right` on iOS. */
    val Chat: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.forum_24px)

    /** The bedtime. A crescent rather than 🌙, since the emoji is multi-color artwork that takes no tint. */
    val Moon: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.bedtime_24px)

    /** Something to say about the word on air — `flag` on iOS. */
    val Flag: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.flag_24px)

    /** The same flag once the word carries a report — `flag.fill` on iOS. */
    val FlagFilled: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.flag_fill1_24px)

    /** Hear it. */
    val Speaker: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.volume_up_24px)

    /** Silenced — the same speaker, with the waves struck out. */
    val SpeakerOff: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.volume_off_24px)
}

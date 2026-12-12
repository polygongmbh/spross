package net.spross.app

import net.spross.kern.box.BoxBrowser
import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState

/**
 * What a learner chose as a language was set up: the area its words are placed through ([BoxEngine.place]),
 * and an area to start with, null for the box's own order.
 * A caller that asked nothing — a launch, a sync, a backup import, a restarted tour — hands none.
 */
data class PlacementPick(val throughArea: String?, val startArea: String? = null)

/** A box this device has never held, grown by [pick], with the picked area queued first. */
internal fun BoxState.placed(pick: PlacementPick, nowEpochMillis: Long): BoxState {
    val grown = BoxEngine.place(this, pick.throughArea, nowEpochMillis)
    val area = pick.startArea ?: return grown
    return BoxEngine.queue(grown, BoxBrowser.queueableCardIds(grown, area))
}

/** Whether the device holds a box for [target]; a target without one asks how much of it the learner knows first. */
internal fun AppModel.holdsBox(target: String): Boolean =
    target in store.boxes.boxes || store.files.fileFor(target).isFile

package net.spross.app

import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState

/**
 * What a learner chose as a language was set up: the area its words are placed through ([BoxEngine.place]),
 * and the areas to start with, in the list's order — none for the box's own order.
 * A caller that asked nothing — a launch, a sync, a backup import, a restarted tour — hands none.
 */
data class PlacementPick(val throughArea: String?, val startAreas: List<String> = emptyList())

/** A box this device has never held, grown by [pick], with the picked areas queued first ([BoxEngine.start]). */
internal fun BoxState.placed(pick: PlacementPick, nowEpochMillis: Long): BoxState =
    BoxEngine.start(this, pick.throughArea, pick.startAreas, nowEpochMillis)

/** Whether the device holds a box for [target]; a target without one asks how much of it the learner knows first. */
internal fun AppModel.holdsBox(target: String): Boolean =
    target in store.boxes.boxes || store.files.fileFor(target).isFile

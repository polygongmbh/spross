package net.spross.app

import java.io.File
import java.io.FileOutputStream

/**
 * One JSON document per target language, `box-<target>.json` (docs/snapshots.md):
 * only one language is ever active, so a save touches only what moved. Android has no App
 * Group; the app-private files dir is the single owner.
 */
class BoxFiles(private val dir: File) {

    fun fileFor(target: String): File = File(dir, "box-$target.json")

    fun read(target: String): String? = fileFor(target).takeIf { it.isFile }?.readText()

    fun write(target: String, json: String) = writeAtomically(fileFor(target), json)

    /** Every target the device holds a document for. */
    fun targets(): List<String> = dir
        .listFiles { file -> file.isFile && file.name.startsWith("box-") && file.name.endsWith(".json") }
        .orEmpty()
        .map { it.name.removePrefix("box-").removeSuffix(".json") }

    /**
     * The home-screen widget's pre-resolved read model, one file for the whole app rather
     * than one per target: the widget draws the box the learner is IN, and the app rewrites
     * this whenever that box changes ([net.spross.kern.snapshot.WidgetSnapshotBuilder]).
     */
    fun readWidgetSnapshot(): String? = widgetSnapshot.takeIf { it.isFile }?.readText()

    fun writeWidgetSnapshot(json: String) = writeAtomically(widgetSnapshot, json)

    private val widgetSnapshot: File get() = File(dir, "widget-snapshot.json")

    // why: temp-then-rename keeps a crash mid-write from corrupting the only copy,
    // and the sync before the rename keeps a power loss from leaving the renamed file
    // empty (an emulator killed after a save read back a 0-byte box);
    // one write at a time, since two saves in flight share the temp file and the
    // second rename found it gone, deleted the box and crashed.
    @Synchronized
    private fun writeAtomically(destination: File, json: String) {
        dir.mkdirs()
        val temp = File(dir, "${destination.name}.tmp")
        FileOutputStream(temp).use { out ->
            out.write(json.toByteArray())
            out.fd.sync()
        }
        if (!temp.renameTo(destination)) {
            destination.delete()
            check(temp.renameTo(destination)) { "cannot replace ${destination.name}" }
        }
    }
}

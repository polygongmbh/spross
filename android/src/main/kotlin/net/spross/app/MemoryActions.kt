package net.spross.app

import android.content.SharedPreferences
import net.spross.kern.box.BoxEngine
import net.spross.kern.catalog.PronounceTrigger
import net.spross.kern.memory.MemoryResult
import net.spross.kern.model.Language

/**
 * The memory game's solo best times, keyed by kern ([MemoryResult.recordKey]).
 * A game touches no card, so a best time is a number on this device, not box state.
 */
class MemoryRecords(private val prefs: SharedPreferences) {
    /** The best time kept under [key], in milliseconds; null before the first cleared board. */
    fun best(key: String): Long? = if (prefs.contains(key)) prefs.getLong(key, 0) else null

    internal fun keep(key: String, ms: Long) = prefs.edit().putLong(key, ms).apply()
}

fun AppModel.startMemory() {
    pronouncer.stop()
    navigate(Screen.Memory)
}

/** The ✕ and Back: a game left unfinished books nothing. */
fun AppModel.closeMemory() {
    pronouncer.stop()
    navigate(Screen.Home)
}

/** A face turned up says its word, where the read-aloud switch and TalkBack let it. */
fun AppModel.speakMemoryFace(text: String, lang: Language) {
    formPronunciation(text, lang)?.let { pronouncer.pronounce(it, PronounceTrigger.Auto) }
}

/**
 * Books a cleared board: its pairs to today's streak ([MemoryResult.dayAnswers]), and its time where it beats the best.
 * Returns whether the time is a new best.
 */
fun AppModel.finishMemory(result: MemoryResult): Boolean {
    if (result.dayAnswers > 0) updateBox { BoxEngine.bookDrillAnswers(it, result.dayAnswers, now(), tz()) }
    val key = result.recordKey ?: return false
    if (!result.beats(memoryRecords.best(key))) return false
    memoryRecords.keep(key, result.elapsedMs)
    return true
}

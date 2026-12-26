package net.spross.app

import android.content.SharedPreferences
import net.spross.kern.catalog.PronounceTrigger
import net.spross.kern.memory.MemoryGames
import net.spross.kern.memory.MemoryResult
import net.spross.kern.memory.MemorySetup
import net.spross.kern.memory.MemoryTopic
import net.spross.kern.model.Language

/**
 * The memory game's solo best times and its last dealt table, keyed by kern ([MemoryResult.recordKey], [MemorySetup.TABLE_KEY]).
 * A game touches no card, so both belong to this device, not box state.
 */
class MemoryRecords(private val prefs: SharedPreferences) {
    /** The best time kept under [key], in milliseconds; null before the first cleared board. */
    fun best(key: String): Long? = if (prefs.contains(key)) prefs.getLong(key, 0) else null

    internal fun keep(key: String, ms: Long) = prefs.edit().putLong(key, ms).apply()

    /** The last dealt table ([MemorySetup.remembered]); null before the first game. */
    fun table(): String? = prefs.getString(MemorySetup.TABLE_KEY, null)

    /** Keeps the table of a board just dealt, for the next setup to open on. */
    fun keepTable(setup: MemorySetup) = prefs.edit().putString(MemorySetup.TABLE_KEY, setup.remembered).apply()
}

/** The setup, on [topic] where a drill's result leads here. */
fun AppModel.startMemory(topic: MemoryTopic? = null) {
    pronouncer.stop()
    navigate(Screen.Memory(topic))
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
 * Books a cleared board: its words as reviews ([MemoryGames.book]), and its time where it beats the best.
 * Returns whether the time is a new best.
 */
fun AppModel.finishMemory(result: MemoryResult): Boolean {
    updateBox { MemoryGames.book(it, result, now(), tz()) }
    val key = result.recordKey ?: return false
    if (!result.beats(memoryRecords.best(key))) return false
    memoryRecords.keep(key, result.elapsedMs)
    return true
}

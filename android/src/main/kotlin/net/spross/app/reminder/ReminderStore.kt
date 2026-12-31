package net.spross.app.reminder

import android.content.SharedPreferences
import net.spross.kern.reminder.ReminderFire
import net.spross.kern.reminder.ReminderTone
import net.spross.kern.reminder.ReminderMode

/**
 * The learner's reminder choice, and the reminders last armed —
 * kept so a reboot, which clears every alarm, can arm them again without the box.
 */
class ReminderStore(private val prefs: SharedPreferences) {

    val mode: ReminderMode
        get() = prefs.getString(KEY_MODE, null)?.let { runCatching { ReminderMode.valueOf(it) }.getOrNull() }
            ?: ReminderMode.Off

    /** The set times, as minutes after local midnight. */
    val setMinutes: List<Int>
        get() = prefs.getString(KEY_TIMES, null)?.split(',')?.mapNotNull { it.toIntOrNull() }
            ?: listOf(DEFAULT_MINUTE)

    /** When reminders were last turned on; what counts as ignoring them starts here. */
    val enabledAt: Long get() = prefs.getLong(KEY_ENABLED_AT, 0L)

    fun set(mode: ReminderMode, setMinutes: List<Int>, nowEpochMillis: Long) {
        val editor = prefs.edit()
            .putString(KEY_MODE, mode.name)
            .putString(KEY_TIMES, setMinutes.joinToString(","))
        if (this.mode == ReminderMode.Off && mode != ReminderMode.Off) editor.putLong(KEY_ENABLED_AT, nowEpochMillis)
        editor.apply()
    }

    var armed: List<ReminderFire>
        get() = prefs.getString(KEY_ARMED, null).orEmpty().split(';').mapNotNull { entry ->
            val parts = entry.split(':').takeIf { it.size >= 2 } ?: return@mapNotNull null
            ReminderFire(
                atEpochMillis = parts[0].toLongOrNull() ?: return@mapNotNull null,
                dueCount = parts[1].toIntOrNull() ?: 0,
                tone = parts.getOrNull(2)?.let { runCatching { ReminderTone.valueOf(it) }.getOrNull() } ?: ReminderTone.Practice,
                variant = parts.getOrNull(3)?.toIntOrNull() ?: 0,
            )
        }
        set(value) {
            prefs.edit().putString(KEY_ARMED, value.joinToString(";") { "${it.atEpochMillis}:${it.dueCount}:${it.tone.name}:${it.variant}" }).apply()
        }

    var targetName: String?
        get() = prefs.getString(KEY_TARGET_NAME, null)
        set(value) { prefs.edit().putString(KEY_TARGET_NAME, value).apply() }

    var bannerDismissed: Boolean
        get() = prefs.getBoolean(KEY_BANNER_DISMISSED, false)
        set(value) { prefs.edit().putBoolean(KEY_BANNER_DISMISSED, value).apply() }

    private companion object {
        const val KEY_MODE = "reminder.mode"
        const val KEY_TIMES = "reminder.times"
        const val KEY_ENABLED_AT = "reminder.enabledAt"
        const val KEY_ARMED = "reminder.armed"
        const val KEY_TARGET_NAME = "reminder.targetName"
        const val KEY_BANNER_DISMISSED = "reminder.bannerDismissed"
        const val DEFAULT_MINUTE = 19 * 60
    }
}

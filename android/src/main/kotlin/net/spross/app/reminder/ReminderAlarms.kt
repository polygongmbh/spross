package net.spross.app.reminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import net.spross.app.Chrome
import net.spross.app.ProfileStore
import net.spross.app.R
import net.spross.app.SprossActivity
import net.spross.kern.reminder.ReminderFire
import net.spross.kern.reminder.ReminderTone

/**
 * Kern's reminder plan as alarms: each one posts a notification when it goes off.
 * Inexact on purpose — a reminder minutes late is still on time, and an exact alarm costs the learner a permission.
 */
object ReminderAlarms {

    private const val ACTION_FIRE = "net.spross.app.reminder.FIRE"
    private const val EXTRA_DUE = "due"
    private const val EXTRA_TONE = "tone"
    private const val EXTRA_VARIANT = "variant"
    private const val EXTRA_TARGET = "target"
    private const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_ID = 2
    private const val WINDOW_MILLIS = 10 * 60 * 1000L

    /** Arms [fires] in place of every reminder armed before. */
    fun arm(context: Context, store: ReminderStore, fires: List<ReminderFire>, targetName: String) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        store.armed.indices.drop(fires.size).forEach { alarms.cancel(pending(context, it, null, "")) }
        fires.forEachIndexed { index, fire ->
            alarms.setWindow(AlarmManager.RTC_WAKEUP, fire.atEpochMillis, WINDOW_MILLIS, pending(context, index, fire, targetName))
        }
        store.armed = fires
    }

    /** Takes the posted reminder, if any, off the shade. */
    fun dismissPosted(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    private fun pending(context: Context, index: Int, fire: ReminderFire?, targetName: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        index,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
            .putExtra(EXTRA_DUE, fire?.dueCount ?: 0)
            .putExtra(EXTRA_TONE, fire?.tone?.name)
            .putExtra(EXTRA_VARIANT, fire?.variant ?: 0)
            .putExtra(EXTRA_TARGET, targetName),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    internal fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(ProfileStore.PREFS_NAME, Context.MODE_PRIVATE)
        val store = ReminderStore(prefs)
        val profile = ProfileStore(prefs)
        when (intent.action) {
            ACTION_FIRE -> post(
                context,
                profile.source,
                intent.getStringExtra(EXTRA_TARGET) ?: store.targetName ?: profile.target?.uppercase().orEmpty(),
                ReminderFire(
                    atEpochMillis = System.currentTimeMillis(),
                    dueCount = intent.getIntExtra(EXTRA_DUE, 0),
                    tone = intent.getStringExtra(EXTRA_TONE)
                        ?.let { runCatching { ReminderTone.valueOf(it) }.getOrNull() } ?: ReminderTone.Practice,
                    variant = intent.getIntExtra(EXTRA_VARIANT, 0),
                ),
            )
            // why: a reboot clears every alarm, and the box is not read until the app opens.
            Intent.ACTION_BOOT_COMPLETED ->
                arm(
                    context,
                    store,
                    store.armed.filter { it.atEpochMillis > System.currentTimeMillis() },
                    store.targetName ?: profile.target?.uppercase().orEmpty(),
                )
        }
    }

    private fun post(context: Context, source: String?, targetName: String, fire: ReminderFire) {
        val due = fire.dueCount
        val chrome = Chrome.forSource(source ?: "en")
        val manager = context.getSystemService(NotificationManager::class.java)
        // why: re-declared on every post, so a switched known language renames the channel in the system settings.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, chrome.reminderChannel, NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, SprossActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val body = if (due > 0) chrome.reminderBodyDue.format(due) else chrome.reminderBodyFresh.format(targetName)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_sprout)
            .setContentTitle(title(chrome, fire, targetName))
            .setContentText(body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        if (manager.areNotificationsEnabled()) manager.notify(NOTIFICATION_ID, notification)
    }
}

/** A reminder's title in kern's tone and variant. */
internal fun title(chrome: Chrome, fire: ReminderFire, targetName: String): String {
    val lines = when (fire.tone) {
        ReminderTone.Practice -> return chrome.reminderTitle.format(targetName)
        ReminderTone.Streak -> chrome.headlineStreak
        ReminderTone.LastCall -> chrome.reminderTitleLastCall
    }
    return lines[fire.variant % lines.size].format(targetName)
}

/** Where an armed reminder goes off, and where a reboot arms them again. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = ReminderAlarms.onReceive(context, intent)
}

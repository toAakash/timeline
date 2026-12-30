package io.github.toaakash.timeline.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.content.edit
import io.github.toaakash.timeline.AppServices
import io.github.toaakash.timeline.MainActivity
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.lock.AppLockStore
import io.github.toaakash.timeline.timeline.SyncReminder
import io.github.toaakash.timeline.timeline.syncReminders
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** "12 new cards with Priya since 3 Dec" (F153): looked for once a day, and off until the user turns it on. */
object ShareReminders {
    private const val ON = "on"
    private const val CHECKED_DAY = "checked_day"
    private const val REMINDED = "reminded/"
    private const val TAG = "share"
    private val TIME = LocalTime.of(10, 0)

    private fun prefs(context: Context) = context.getSharedPreferences("share_reminders", Context.MODE_PRIVATE)

    fun isOn(context: Context): Boolean = prefs(context).getBoolean(ON, false)

    fun setOn(context: Context, on: Boolean) = prefs(context).edit { putBoolean(ON, on) }

    /** Looks for something to remind of if it hasn't today, and returns when to look again. Null while it is off. */
    suspend fun sync(context: Context, now: LocalDateTime): LocalDateTime? {
        if (!isOn(context)) return null
        val prefs = prefs(context)
        val today = now.toLocalDate()
        val checked = prefs.getLong(CHECKED_DAY, 0L) == today.toEpochDay()
        if (now.toLocalTime() < TIME) return today.atTime(TIME)
        if (!checked && Reminders.canNotify(context)) {
            val repository = AppServices.get(context).repository
            val reminded = prefs.all.entries.filter { it.key.startsWith(REMINDED) }
                .associate { it.key.removePrefix(REMINDED) to (it.value as? Long ?: 0L) }
            val millis = System.currentTimeMillis()
            val due = syncReminders(
                people = repository.peopleNow(),
                cards = repository.activeCards(),
                shared = repository.sharedCardsNow(),
                history = repository.shareHistoryNow(),
                reminded = reminded,
                now = millis,
            )
            due.forEach { show(context, it) }
            prefs.edit {
                putLong(CHECKED_DAY, today.toEpochDay())
                due.forEach { putLong(REMINDED + it.person.uid, millis) }
            }
        }
        return today.plusDays(1).atTime(TIME)
    }

    private fun show(context: Context, reminder: SyncReminder) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(Reminders.CHANNEL, context.getString(R.string.reminders), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val id = reminder.person.uid.hashCode()
        val open = PendingIntent.getActivity(
            context,
            id,
            MainActivity.openPerson(context, reminder.person.uid),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun base() = Notification.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_share)
            .setContentIntent(open)
            .setAutoCancel(true)
        val hidden = base().setContentTitle(context.getString(R.string.reminder_hidden)).build()
        // With the app lock on, names stay behind the lock too (F111).
        val notification = if (AppLockStore(context).isOn) {
            hidden
        } else {
            val since = Instant.ofEpochMilli(reminder.since).atZone(ZoneId.systemDefault()).toLocalDate()
                .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            base()
                .setContentTitle(
                    context.resources.getQuantityString(R.plurals.new_cards_with, reminder.cards, reminder.cards, reminder.person.name, since),
                )
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(hidden)
                .build()
        }
        manager.notify(TAG, id, notification)
    }
}

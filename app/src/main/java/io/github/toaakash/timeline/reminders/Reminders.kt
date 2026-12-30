package io.github.toaakash.timeline.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import io.github.toaakash.timeline.AppServices
import io.github.toaakash.timeline.MainActivity
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.lock.AppLockStore
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DueReminder
import io.github.toaakash.timeline.timeline.dueReminders
import io.github.toaakash.timeline.timeline.nextReminder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shows reminders that are due and sets one alarm for the next (F35). Everything is worked out again from
 * the cards each time, so a deleted card or a reminder that was turned off is simply not there (F37).
 */
object Reminders {
    const val CHANNEL = "reminders"
    private const val CHECKED_UNTIL = "checked_until"
    private const val ALARM_REQUEST = 1

    /** After a long time off, reminders older than this are no use any more. */
    private val MAX_LATE = TimeUnit.DAYS.toMillis(3)
    private val mutex = Mutex()

    /** Call after any change to the cards, when the alarm goes off, and after a restart or a clock change. */
    suspend fun sync(context: Context) = mutex.withLock {
        val preferences = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val checked = preferences.getLong(CHECKED_UNTIL, now).coerceIn(now - MAX_LATE, now)
        val cards = AppServices.get(context).repository.activeCards().filter { it.reminder != null }

        // A card added after its own reminder time isn't late, it just has nothing to remind of.
        dueReminders(cards, checked.toLocal(zone), now.toLocal(zone))
            .filter { it.at.atZone(zone).toInstant().toEpochMilli() > it.card.createdAt }
            .forEach { show(context, it) }
        preferences.edit { putLong(CHECKED_UNTIL, now) }

        val alarms = context.getSystemService(AlarmManager::class.java)
        val alarm = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val next = listOfNotNull(nextReminder(cards, now.toLocal(zone)), ShareReminders.sync(context, now.toLocal(zone))).minOrNull()
        if (next == null) {
            alarms.cancel(alarm)
        } else {
            // Not an exact alarm, which needs a special permission. It can be a few minutes late (F36).
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.atZone(zone).toInstant().toEpochMilli(), alarm)
        }
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun show(context: Context, due: DueReminder) {
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminders), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val card = due.card
        val open = PendingIntent.getActivity(
            context,
            card.id.toInt(),
            MainActivity.openCard(context, card.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun base() = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_event)
            .setContentIntent(open)
            .setAutoCancel(true)
        val hidden = base().setContentTitle(context.getString(R.string.reminder_hidden)).build()
        // With the app lock on, a card's words stay behind the lock (F111).
        val notification = if (AppLockStore(context).isOn) {
            hidden
        } else {
            base()
                .setContentTitle(listOfNotNull(card.emoji, card.title).joinToString(" "))
                .setContentText(description(context, due))
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(hidden)
                .build()
        }
        manager.notify(card.id.toInt(), notification)
    }

    private fun description(context: Context, due: DueReminder): String {
        val days = due.card.start.date.toEpochDay() - due.at.toLocalDate().toEpochDay()
        val time = when (days) {
            0L -> context.getString(R.string.today)
            1L -> context.getString(R.string.tomorrow)
            else -> context.resources.getQuantityString(R.plurals.in_days, days.toInt(), days.toInt())
        }
        return listOfNotNull(time, returnText(context, due.card, past = false)).joinToString(" · ")
    }

    private fun Long.toLocal(zone: ZoneId): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone)
}

/** What a yearly return marks, such as "Turns 30" or "10 years" (F29). Null for the card itself. */
fun returnText(context: Context, card: Card, past: Boolean): String? = when {
    card.occurrence == 0 -> null
    card.type == CardType.Birthday ->
        context.getString(if (past) R.string.turned_age else R.string.turns_age, card.occurrence)
    else -> context.resources.getQuantityString(R.plurals.relative_years, card.occurrence, card.occurrence)
}

/** The alarm, a restart, an app update, and a changed clock or time zone all lead here (F38). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                Reminders.sync(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}

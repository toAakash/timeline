package io.github.toaakash.timeline.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import io.github.toaakash.timeline.AppServices
import io.github.toaakash.timeline.MainActivity
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.data.SelectionStore
import io.github.toaakash.timeline.lock.AppLockStore
import io.github.toaakash.timeline.reminders.returnText
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.IndiaTimeline
import io.github.toaakash.timeline.timeline.memoryOfTheDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Today's memory and a button to add a card, on the home screen (F121). */
class MemoryWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                update(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val PHOTO_EDGE = 320
        private const val OPEN_REQUEST = 100
        private const val ADD_REQUEST = 101

        /** Draws every widget again. Call it after a change to the cards or to the app lock. */
        suspend fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MemoryWidget::class.java)
            if (manager.getAppWidgetIds(component).isEmpty()) return
            val services = AppServices.get(context)
            val timelineId = SelectionStore(context).load() ?: IndiaTimeline.ID
            // With the app lock on, the widget must not give away what is behind it (F111).
            val locked = AppLockStore(context).isOn
            val today = LocalDate.now()
            val card = if (locked) null else {
                memoryOfTheDay(services.repository.activeCards().filter { it.timelineId == timelineId }, today)
            }

            val views = RemoteViews(context.packageName, R.layout.widget_memory)
            val title = when {
                locked -> context.getString(R.string.widget_locked)
                card == null -> context.getString(R.string.widget_empty)
                else -> listOfNotNull(card.emoji, card.title).joinToString(" ")
            }
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_detail, card?.let { detail(context, it, today) }.orEmpty())
            val photo = card?.previewImage?.let { services.images.load(it, PHOTO_EDGE) }
                // Decoding only goes down in halves, so shrink the rest of the way to stay within the limit.
                ?.let { android.media.ThumbnailUtils.extractThumbnail(it, PHOTO_EDGE, PHOTO_EDGE) }
            views.setViewVisibility(R.id.widget_photo, if (photo == null) View.GONE else View.VISIBLE)
            photo?.let { views.setImageViewBitmap(R.id.widget_photo, it) }

            val open = if (card == null) MainActivity.open(context) else MainActivity.openCard(context, card.id)
            views.setOnClickPendingIntent(R.id.widget_root, activity(context, OPEN_REQUEST, open))
            views.setOnClickPendingIntent(R.id.widget_add, activity(context, ADD_REQUEST, MainActivity.addCard(context)))
            manager.updateAppWidget(component, views)
        }

        private fun activity(context: Context, request: Int, intent: Intent): PendingIntent = PendingIntent.getActivity(
            context, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private fun detail(context: Context, card: Card, today: LocalDate): String {
            val locale = context.resources.configuration.locales[0]
            val skeleton = when (card.start.precision) {
                DatePrecision.Year -> "yyyy"
                DatePrecision.Month -> "MMMyyyy"
                else -> "dMMMyyyy"
            }
            val date = card.start.date
                .format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
            val years = today.year - card.start.date.year
            val ago = context.resources.getQuantityString(R.plurals.relative_years, years.coerceAtLeast(0), years)
                .takeIf { card.occurrence == 0 && years > 0 }
                ?.let { context.getString(R.string.relative_past, it) }
            return listOfNotNull(date, returnText(context, card, past = false) ?: ago).joinToString(" · ")
        }
    }
}

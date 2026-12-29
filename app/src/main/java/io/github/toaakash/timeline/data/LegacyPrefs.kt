package io.github.toaakash.timeline.data

import android.content.Context
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Timeline
import java.time.LocalDate

/**
 * Reads the app's earlier SharedPreferences-based storage so that timelines and cards created
 * before the move to Room are carried over on first launch (N3). The old format stored user
 * timelines one per line and events under an `events_<id>` key per timeline.
 *
 * Everything here is one-shot migration code; once data is in Room it is never read again.
 */
object LegacyPrefs {
    private const val FILE = "timelines"
    private const val KEY_TIMELINES = "user_timelines"
    private const val KEY_SELECTED = "selected_id"
    private const val EVENTS_PREFIX = "events_"
    private const val FIELD = '\t'
    private const val UNIT = '\u001F'

    data class Snapshot(
        val userTimelines: List<Timeline>,
        val cardsByTimelineId: Map<String, List<Card>>,
        val selectedId: String?,
    ) {
        val isEmpty: Boolean get() = userTimelines.isEmpty() && cardsByTimelineId.isEmpty()
    }

    fun read(context: Context): Snapshot {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val timelines = decodeTimelines(prefs.getString(KEY_TIMELINES, "").orEmpty())
        val cards = prefs.all.keys
            .filter { it.startsWith(EVENTS_PREFIX) }
            .associate { key ->
                val timelineId = key.removePrefix(EVENTS_PREFIX)
                timelineId to decodeCards(timelineId, prefs.getString(key, "").orEmpty())
            }
            .filterValues { it.isNotEmpty() }
        return Snapshot(timelines, cards, prefs.getString(KEY_SELECTED, null))
    }

    private fun decodeTimelines(text: String): List<Timeline> =
        text.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val fields = line.split(FIELD, limit = 3)
            val id = fields.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val epochDay = fields.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
            val name = fields.getOrNull(2)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Timeline(id = id, name = name, start = LocalDate.ofEpochDay(epochDay))
        }.toList()

    private fun decodeCards(timelineId: String, text: String): List<Card> =
        text.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val fields = line.split(UNIT)
            val startDay = fields.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            val endDay = fields.getOrNull(1)?.toLongOrNull()
            val title = fields.getOrNull(4)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Card(
                timelineId = timelineId,
                title = title,
                start = DatePoint(LocalDate.ofEpochDay(startDay), DatePrecision.Day),
                end = endDay?.let { DatePoint(LocalDate.ofEpochDay(it), DatePrecision.Day) },
                type = mapKind(fields.getOrNull(2)),
                importance = mapImportance(fields.getOrNull(3)),
                notes = fields.getOrNull(5)?.takeIf { it.isNotBlank() },
            )
        }.toList()

    private fun mapKind(kind: String?): CardType = when (kind) {
        "Milestone" -> CardType.Milestone
        "Phase" -> CardType.Phase
        else -> CardType.Event // Birth, Demise and Event all become Event now.
    }

    private fun mapImportance(importance: String?): Int = when (importance) {
        "High" -> 4
        "Low" -> 1
        else -> Card.DEFAULT_IMPORTANCE
    }
}

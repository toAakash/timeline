package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.clampImportance
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The export/import bundle (F22–F27). A bundle is a single JSON document holding whole timelines
 * and their cards. The format is deliberately plain and documented (see docs/bundle-format.md,
 * D5/F27) so other tools can read it. Dates are stored as epoch days with their precision, and
 * enums as their names, matching the rest of the app.
 */
@Serializable
data class BundleFile(
    val format: String = TimelineBundle.FORMAT,
    val version: Int = TimelineBundle.VERSION,
    val exportedAt: Long = 0L,
    val timelines: List<BundleTimeline> = emptyList(),
)

@Serializable
data class BundleTimeline(
    val id: String,
    val name: String,
    val startEpochDay: Long,
    val position: Int = 0,
    val cards: List<BundleCard> = emptyList(),
)

@Serializable
data class BundleCard(
    val title: String,
    val startEpochDay: Long,
    val startPrecision: String,
    val endEpochDay: Long? = null,
    val endPrecision: String? = null,
    val type: String,
    val importance: Int,
    val notes: String? = null,
    val color: String,
    val tags: List<String> = emptyList(),
    val emoji: String? = null,
    val timeMinuteOfDay: Int? = null,
    val createdAt: Long = 0L,
)

/** A summary shown before an import is committed (F23). */
data class BundlePreview(
    val timelineNames: List<String>,
    val cardCount: Int,
    val earliest: LocalDate?,
    val latest: LocalDate?,
)

object TimelineBundle {
    const val FORMAT = "timeline-bundle"
    const val VERSION = 1

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /** Serialises [timelines] and their cards into bundle JSON. */
    fun encode(
        timelines: List<Timeline>,
        cardsByTimelineId: Map<String, List<Card>>,
        exportedAt: Long,
    ): String {
        val bundle = BundleFile(
            exportedAt = exportedAt,
            timelines = timelines.map { timeline ->
                BundleTimeline(
                    id = timeline.id,
                    name = timeline.name,
                    startEpochDay = timeline.start.toEpochDay(),
                    position = timeline.position,
                    cards = cardsByTimelineId[timeline.id].orEmpty().map { it.toBundle() },
                )
            },
        )
        return json.encodeToString(BundleFile.serializer(), bundle)
    }

    /**
     * Parses bundle JSON, throwing if it is not a readable Timeline bundle. Callers catch the
     * exception and leave the app unchanged (F25).
     */
    fun decode(text: String): BundleFile {
        val file = json.decodeFromString(BundleFile.serializer(), text)
        require(file.format == FORMAT) { "Not a Timeline bundle" }
        require(file.version <= VERSION) { "Bundle is from a newer version of the app" }
        return file
    }

    fun preview(file: BundleFile): BundlePreview {
        val cards = file.timelines.flatMap { it.cards }
        val days = cards.flatMap { listOfNotNull(it.startEpochDay, it.endEpochDay) }
        return BundlePreview(
            timelineNames = file.timelines.map { it.name },
            cardCount = cards.size,
            earliest = days.minOrNull()?.let { LocalDate.ofEpochDay(it) },
            latest = days.maxOrNull()?.let { LocalDate.ofEpochDay(it) },
        )
    }
}

internal fun Card.toBundle(): BundleCard = BundleCard(
    title = title,
    startEpochDay = start.date.toEpochDay(),
    startPrecision = start.precision.name,
    endEpochDay = end?.date?.toEpochDay(),
    endPrecision = end?.precision?.name,
    type = type.name,
    importance = importance,
    notes = notes,
    color = color.name,
    tags = tags,
    emoji = emoji,
    timeMinuteOfDay = time?.let { it.hour * 60 + it.minute },
    createdAt = createdAt,
)

internal fun BundleCard.toCard(timelineId: String): Card = Card(
    timelineId = timelineId,
    title = title,
    start = DatePoint(LocalDate.ofEpochDay(startEpochDay), parsePrecision(startPrecision)),
    end = endEpochDay?.let { DatePoint(LocalDate.ofEpochDay(it), parsePrecision(endPrecision)) },
    type = parseType(type),
    importance = clampImportance(importance),
    notes = notes,
    color = parseColor(color),
    tags = tags,
    emoji = emoji,
    time = timeMinuteOfDay?.let { java.time.LocalTime.of(it / 60, it % 60) },
    createdAt = createdAt,
)

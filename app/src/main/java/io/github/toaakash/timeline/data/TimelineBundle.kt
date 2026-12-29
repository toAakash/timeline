package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BackgroundMode
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.encode
import io.github.toaakash.timeline.timeline.parseBackground
import io.github.toaakash.timeline.timeline.parseCardWeather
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
    // Added in version 2 (F71). The defaults let version 1 bundles import unchanged.
    val backgroundMode: String = BackgroundMode.OnePhoto.name,
    val background: String = "default",
    val backgroundRanges: List<BundleBackgroundRange> = emptyList(),
    val homes: List<BundleHome> = emptyList(),
)

/** A photo for a range of dates. Later entries win where ranges overlap. */
@Serializable
data class BundleBackgroundRange(
    val startEpochDay: Long,
    val endEpochDay: Long,
    val background: String,
)

/** A home, by ISO 3166 two-letter country code. */
@Serializable
data class BundleHome(
    val country: String,
    val startEpochDay: Long,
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
    // Added in version 2.
    val weather: String? = null,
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
    const val VERSION = 2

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
        homesByTimelineId: Map<String, List<Home>> = emptyMap(),
        rangesByTimelineId: Map<String, List<BackgroundRange>> = emptyMap(),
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
                    backgroundMode = timeline.backgroundMode.name,
                    background = timeline.background.encode(),
                    backgroundRanges = rangesByTimelineId[timeline.id].orEmpty().sortedBy { it.rank }.map {
                        BundleBackgroundRange(it.start.toEpochDay(), it.end.toEpochDay(), it.background.encode())
                    },
                    homes = homesByTimelineId[timeline.id].orEmpty().map {
                        BundleHome(it.country, it.start.toEpochDay())
                    },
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

    /** Uploaded photos that [file] uses. Bundles name them but don't carry them (F72). */
    fun uploadedPhotos(file: BundleFile): Set<String> = file.timelines
        .flatMap { timeline -> timeline.backgroundRanges.map { it.background } + timeline.background }
        .mapNotNull { (parseBackground(it) as? TimelineBackground.Custom)?.file }
        .toSet()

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
    weather = weather?.name,
)

internal fun BundleHome.toHome(timelineId: String): Home =
    Home(timelineId = timelineId, country = country, start = LocalDate.ofEpochDay(startEpochDay))

internal fun BundleBackgroundRange.toRange(timelineId: String): BackgroundRange = BackgroundRange(
    timelineId = timelineId,
    start = LocalDate.ofEpochDay(startEpochDay),
    end = LocalDate.ofEpochDay(endEpochDay),
    background = parseBackground(background),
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
    weather = parseCardWeather(weather),
).withValidWeather()

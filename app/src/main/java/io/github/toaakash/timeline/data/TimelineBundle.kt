package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BackgroundMode
import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardSide
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.PersonRelation
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.encode
import io.github.toaakash.timeline.timeline.parseBackground
import io.github.toaakash.timeline.timeline.parseCardWeather
import io.github.toaakash.timeline.timeline.parseKind
import io.github.toaakash.timeline.timeline.clampImportance
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The export/import bundle (F22–F27). A bundle is a zip with one JSON document, described here, and the
 * photos and voice notes it names (F104). Versions 1 and 2 were the JSON document alone. The format is
 * deliberately plain and documented (see docs/bundle-format.md, D5/F27) so other tools can read it. Dates
 * are stored as epoch days with their precision, and enums as their names, matching the rest of the app.
 */
@Serializable
data class BundleFile(
    val format: String = TimelineBundle.FORMAT,
    val version: Int = TimelineBundle.VERSION,
    val exportedAt: Long = 0L,
    val timelines: List<BundleTimeline> = emptyList(),
    // Added in version 3 (F104). The journal and filters only come with an export of everything.
    val people: List<BundlePerson> = emptyList(),
    val journal: List<BundleJournalEntry> = emptyList(),
    val savedFilters: List<BundleFilter> = emptyList(),
    val backgroundPhotos: List<BundleBackgroundPhoto> = emptyList(),
)

@Serializable
data class BundlePerson(
    val uid: String,
    val name: String,
    val emoji: String? = null,
    val note: String? = null,
    // Added by 1.0.4 (F141).
    val profileId: String? = null,
    val key: String? = null,
    val keyVerified: Boolean = false,
    val kind: String = ProfileKind.Person.name,
    val birthdayEpochDay: Long? = null,
    val photo: String? = null,
)

/** What a person is to the owner of the timeline that lists it. */
@Serializable
data class BundleRelation(val person: String, val relation: String)

@Serializable
data class BundleJournalEntry(
    val uid: String,
    val epochDay: Long,
    val text: String = "",
    val mood: String? = null,
    val prompt: String? = null,
    val images: List<String> = emptyList(),
    val voiceNotes: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

/** A named filter. [filter] stays raw JSON, so one from a newer app can't spoil the whole bundle. */
@Serializable
data class BundleFilter(val name: String, val filter: String)

/** An uploaded background photo, with the colours worked out from it. */
@Serializable
data class BundleBackgroundPhoto(val file: String, val light: Boolean, val panel: Int, val accent: Int)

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
    // Added by 1.0.4 (F139, F140, F145).
    val kind: String = ProfileKind.Person.name,
    val profileId: String = "",
    val about: String? = null,
    val photo: String? = null,
    val relations: List<BundleRelation> = emptyList(),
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
    // Added in version 3.
    val uid: String = "",
    val repeatsYearly: Boolean = false,
    val reminderDaysBefore: Int? = null,
    val reminderMinuteOfDay: Int? = null,
    val links: List<String> = emptyList(),
    val people: List<String> = emptyList(),
    val images: List<String> = emptyList(),
    val voiceNotes: List<String> = emptyList(),
    val favourite: Boolean = false,
    // Added by 1.0.4 (F148, F149, F156).
    val isPrivate: Boolean = false,
    val origin: String? = null,
    val place: String? = null,
    val sides: List<CardSide> = emptyList(),
)

/** A summary shown before an import is committed (F23). */
data class BundlePreview(
    val timelineNames: List<String>,
    val cardCount: Int,
    val earliest: LocalDate?,
    val latest: LocalDate?,
    val photoCount: Int = 0,
    val voiceCount: Int = 0,
    val journalCount: Int = 0,
)

object TimelineBundle {
    const val FORMAT = "timeline-bundle"
    const val VERSION = 3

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
        people: List<Person> = emptyList(),
        journal: List<JournalEntry> = emptyList(),
        savedFilters: List<SavedFilter> = emptyList(),
        backgroundPhotos: List<BackgroundPhoto> = emptyList(),
        relations: List<PersonRelation> = emptyList(),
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
                    kind = timeline.kind.name,
                    profileId = timeline.profileId,
                    about = timeline.about,
                    photo = timeline.photo,
                    relations = relations.filter { it.timelineId == timeline.id }
                        .map { BundleRelation(it.personUid, it.relation.name) },
                )
            },
            people = people.map { it.toBundle() },
            journal = journal.map { it.toBundle() },
            savedFilters = savedFilters.map { BundleFilter(it.name, it.filter.encode()) },
            backgroundPhotos = backgroundPhotos.map {
                BundleBackgroundPhoto(it.file, it.tint.light, it.tint.panel, it.tint.accent)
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

    /** Every photo that [file] names: on cards, in the journal and as backgrounds. */
    fun images(file: BundleFile): Set<String> =
        (file.timelines.flatMap { it.cards }.flatMap { card -> card.images + card.sides.flatMap { it.images } } +
            file.journal.flatMap { it.images } + file.timelines.mapNotNull { it.photo } +
            file.people.mapNotNull { it.photo }).toSet() + uploadedPhotos(file)

    /** Every voice note that [file] names. */
    fun voiceNotes(file: BundleFile): Set<String> =
        (file.timelines.flatMap { it.cards }.flatMap { it.voiceNotes } + file.journal.flatMap { it.voiceNotes }).toSet()

    /** Uploaded background photos that [file] uses. */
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
            photoCount = images(file).size,
            voiceCount = voiceNotes(file).size,
            journalCount = file.journal.size,
        )
    }
}

internal fun Person.toBundle(): BundlePerson = BundlePerson(
    uid = uid,
    name = name,
    emoji = emoji,
    note = note,
    profileId = profileId,
    key = key,
    keyVerified = keyVerified,
    kind = kind.name,
    birthdayEpochDay = birthday?.toEpochDay(),
    photo = photo,
)

internal fun BundlePerson.toPerson(): Person = Person(
    uid = uid,
    name = name,
    emoji = emoji,
    note = note,
    profileId = profileId,
    key = key,
    keyVerified = keyVerified,
    kind = parseKind(kind),
    birthday = birthdayEpochDay?.let(LocalDate::ofEpochDay),
    photo = photo,
)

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
    timeMinuteOfDay = time?.minuteOfDay,
    createdAt = createdAt,
    weather = weather?.name,
    uid = uid,
    repeatsYearly = repeatsYearly,
    reminderDaysBefore = reminder?.daysBefore,
    reminderMinuteOfDay = reminder?.time?.minuteOfDay,
    links = links,
    people = people,
    images = images,
    voiceNotes = voiceNotes,
    favourite = favourite,
    isPrivate = isPrivate,
    origin = origin,
    place = place,
    sides = sides,
)

internal fun JournalEntry.toBundle(): BundleJournalEntry = BundleJournalEntry(
    uid = uid,
    epochDay = date.toEpochDay(),
    text = text,
    mood = mood?.name,
    prompt = prompt,
    images = images,
    voiceNotes = voiceNotes,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun BundleJournalEntry.toEntry(): JournalEntry = JournalEntry(
    uid = uid,
    date = LocalDate.ofEpochDay(epochDay),
    text = text,
    mood = parseMood(mood),
    prompt = prompt,
    images = images,
    voiceNotes = voiceNotes,
    createdAt = createdAt,
    updatedAt = updatedAt,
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
    time = timeMinuteOfDay?.toTime(),
    createdAt = createdAt,
    weather = parseCardWeather(weather),
    uid = uid,
    repeatsYearly = repeatsYearly,
    reminder = reminderOf(reminderDaysBefore, reminderMinuteOfDay),
    links = links,
    people = people,
    images = images,
    voiceNotes = voiceNotes,
    favourite = favourite,
    isPrivate = isPrivate,
    origin = origin,
    place = place,
    sides = sides,
).withValidFields()

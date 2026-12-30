package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardFilter
import io.github.toaakash.timeline.timeline.CardSide
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Mood
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.PersonRelation
import io.github.toaakash.timeline.timeline.PhotoTint
import io.github.toaakash.timeline.timeline.Relation
import io.github.toaakash.timeline.timeline.Reminder
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.ShareEvent
import io.github.toaakash.timeline.timeline.SharedCard
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.clampImportance
import io.github.toaakash.timeline.timeline.encode
import io.github.toaakash.timeline.timeline.parseBackground
import io.github.toaakash.timeline.timeline.parseBackgroundMode
import io.github.toaakash.timeline.timeline.parseCardWeather
import io.github.toaakash.timeline.timeline.parseKind
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val TAG_SEPARATOR = "\u001F"

internal fun TimelineEntity.toDomain(): Timeline =
    Timeline(
        id = id,
        name = name,
        start = LocalDate.ofEpochDay(startEpochDay),
        position = position,
        backgroundMode = parseBackgroundMode(backgroundMode),
        background = parseBackground(background),
        kind = parseKind(kind),
        profileId = profileId,
        about = about,
        photo = photo,
    )

internal fun Timeline.toEntity(): TimelineEntity =
    TimelineEntity(
        id = id,
        name = name,
        startEpochDay = start.toEpochDay(),
        position = position,
        backgroundMode = backgroundMode.name,
        background = background.encode(),
        kind = kind.name,
        profileId = profileId,
        about = about,
        photo = photo,
    )

internal fun HomeEntity.toDomain(): Home =
    Home(id = id, timelineId = timelineId, country = country, start = LocalDate.ofEpochDay(startEpochDay))

internal fun Home.toEntity(): HomeEntity =
    HomeEntity(id = id, timelineId = timelineId, country = country, startEpochDay = start.toEpochDay())

internal fun BackgroundRangeEntity.toDomain(): BackgroundRange = BackgroundRange(
    id = id,
    timelineId = timelineId,
    start = LocalDate.ofEpochDay(startEpochDay),
    end = LocalDate.ofEpochDay(endEpochDay),
    background = parseBackground(background),
    rank = rank,
)

internal fun BackgroundRange.toEntity(): BackgroundRangeEntity = BackgroundRangeEntity(
    id = id,
    timelineId = timelineId,
    startEpochDay = start.toEpochDay(),
    endEpochDay = end.toEpochDay(),
    background = background.encode(),
    rank = rank,
)

internal fun BackgroundPhotoEntity.toDomain(): BackgroundPhoto =
    BackgroundPhoto(file = file, addedAt = addedAt, tint = PhotoTint(light = light, panel = panel, accent = accent))

internal fun BackgroundPhoto.toEntity(): BackgroundPhotoEntity = BackgroundPhotoEntity(
    file = file,
    addedAt = addedAt,
    light = tint.light,
    panel = tint.panel,
    accent = tint.accent,
)

internal fun CardEntity.toDomain(): Card = Card(
    id = id,
    timelineId = timelineId,
    title = title,
    start = DatePoint(LocalDate.ofEpochDay(startEpochDay), parsePrecision(startPrecision)),
    end = endEpochDay?.let { DatePoint(LocalDate.ofEpochDay(it), parsePrecision(endPrecision)) },
    type = parseType(type),
    importance = clampImportance(importance),
    notes = notes,
    color = parseColor(color),
    tags = tags.toItems(),
    emoji = emoji,
    time = timeMinuteOfDay?.toTime(),
    images = images.toItems(),
    createdAt = createdAt,
    weather = parseCardWeather(weather),
    uid = uid,
    repeatsYearly = repeatsYearly,
    reminder = reminderOf(reminderDaysBefore, reminderMinuteOfDay),
    links = links.toItems(),
    people = people.toItems(),
    voiceNotes = voiceNotes.toItems(),
    deletedAt = deletedAt,
    favourite = favourite,
    isPrivate = isPrivate,
    origin = origin,
    place = place,
    sides = parseSides(sides),
)

internal fun Card.toEntity(): CardEntity = CardEntity(
    id = id,
    timelineId = timelineId,
    title = title,
    startEpochDay = start.date.toEpochDay(),
    startPrecision = start.precision.name,
    endEpochDay = end?.date?.toEpochDay(),
    endPrecision = end?.precision?.name,
    type = type.name,
    importance = clampImportance(importance),
    notes = notes,
    color = color.name,
    tags = tags.toColumn(),
    emoji = emoji,
    timeMinuteOfDay = time?.minuteOfDay,
    images = images.toColumn(),
    createdAt = createdAt,
    weather = weather?.name,
    uid = uid,
    repeatsYearly = repeatsYearly,
    reminderDaysBefore = reminder?.daysBefore,
    reminderMinuteOfDay = reminder?.time?.minuteOfDay,
    links = links.toColumn(),
    people = people.toColumn(),
    voiceNotes = voiceNotes.toColumn(),
    deletedAt = deletedAt,
    favourite = favourite,
    isPrivate = isPrivate,
    origin = origin,
    place = place,
    sides = encodeSides(sides),
)

internal fun JournalEntryEntity.toDomain(): JournalEntry = JournalEntry(
    id = id,
    uid = uid,
    date = LocalDate.ofEpochDay(epochDay),
    text = text,
    mood = parseMood(mood),
    prompt = prompt,
    images = images.toItems(),
    voiceNotes = voiceNotes.toItems(),
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

internal fun JournalEntry.toEntity(): JournalEntryEntity = JournalEntryEntity(
    id = id,
    uid = uid,
    epochDay = date.toEpochDay(),
    text = text,
    mood = mood?.name,
    prompt = prompt,
    images = images.toColumn(),
    voiceNotes = voiceNotes.toColumn(),
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

internal fun PersonEntity.toDomain(): Person = Person(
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

internal fun Person.toEntity(): PersonEntity = PersonEntity(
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

/** Null for a relation that only a newer version knows. */
internal fun RelationEntity.toDomain(): PersonRelation? =
    Relation.entries.firstOrNull { it.name == relation }?.let { PersonRelation(timelineId, personUid, it) }

internal fun PersonRelation.toEntity(): RelationEntity = RelationEntity(timelineId, personUid, relation.name)

internal fun SharedCardEntity.toDomain(): SharedCard =
    SharedCard(personUid, cardUid, localHash, wireHash, omitted.split(',').filter { it.isNotEmpty() }.toSet())

internal fun ShareHistoryEntity.toDomain(): ShareEvent = ShareEvent(personUid, sent, cards, at)

private val sidesJson = Json { ignoreUnknownKeys = true }
private val sidesSerializer = ListSerializer(CardSide.serializer())

internal fun encodeSides(sides: List<CardSide>): String =
    if (sides.isEmpty()) "" else sidesJson.encodeToString(sidesSerializer, sides)

internal fun parseSides(text: String): List<CardSide> =
    if (text.isEmpty()) emptyList() else runCatching { sidesJson.decodeFromString(sidesSerializer, text) }.getOrDefault(emptyList())

private val filterJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}

internal fun CardFilter.encode(): String = filterJson.encodeToString(CardFilter.serializer(), this)

/** Null if the text isn't a filter, such as one from a newer version with a card type this one lacks. */
internal fun parseFilter(text: String): CardFilter? =
    runCatching { filterJson.decodeFromString(CardFilter.serializer(), text) }.getOrNull()

internal fun SavedFilterEntity.toDomain(): SavedFilter? = parseFilter(filter)?.let { SavedFilter(id, name, it) }

internal fun SavedFilter.toEntity(): SavedFilterEntity = SavedFilterEntity(id, name, filter.encode())

private fun String.toItems(): List<String> = if (isEmpty()) emptyList() else split(TAG_SEPARATOR)

private fun List<String>.toColumn(): String = joinToString(TAG_SEPARATOR)

internal val LocalTime.minuteOfDay: Int get() = hour * 60 + minute

internal fun Int.toTime(): LocalTime = coerceIn(0, 24 * 60 - 1).let { LocalTime.of(it / 60, it % 60) }

/** A reminder needs both of its parts. */
internal fun reminderOf(daysBefore: Int?, minuteOfDay: Int?): Reminder? =
    if (daysBefore == null || minuteOfDay == null) null
    else Reminder(daysBefore.coerceIn(0, Reminder.MAX_DAYS_BEFORE), minuteOfDay.toTime())

internal fun parseMood(name: String?): Mood? = Mood.entries.firstOrNull { it.name == name }

internal fun parsePrecision(name: String?): DatePrecision =
    DatePrecision.entries.firstOrNull { it.name == name } ?: DatePrecision.Day

internal fun parseType(name: String?): CardType =
    CardType.entries.firstOrNull { it.name == name } ?: CardType.Event

internal fun parseColor(name: String?): CardColor =
    CardColor.entries.firstOrNull { it.name == name } ?: CardColor.Default

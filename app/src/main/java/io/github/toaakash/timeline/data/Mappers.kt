package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.PhotoTint
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.clampImportance
import io.github.toaakash.timeline.timeline.encode
import io.github.toaakash.timeline.timeline.parseBackground
import io.github.toaakash.timeline.timeline.parseBackgroundMode
import io.github.toaakash.timeline.timeline.parseCardWeather
import java.time.LocalDate
import java.time.LocalTime

private const val TAG_SEPARATOR = "\u001F"

internal fun TimelineEntity.toDomain(): Timeline =
    Timeline(
        id = id,
        name = name,
        start = LocalDate.ofEpochDay(startEpochDay),
        position = position,
        backgroundMode = parseBackgroundMode(backgroundMode),
        background = parseBackground(background),
    )

internal fun Timeline.toEntity(): TimelineEntity =
    TimelineEntity(
        id = id,
        name = name,
        startEpochDay = start.toEpochDay(),
        position = position,
        backgroundMode = backgroundMode.name,
        background = background.encode(),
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
    tags = if (tags.isEmpty()) emptyList() else tags.split(TAG_SEPARATOR),
    emoji = emoji,
    time = timeMinuteOfDay?.let { LocalTime.of(it / 60, it % 60) },
    images = if (images.isEmpty()) emptyList() else images.split(TAG_SEPARATOR),
    createdAt = createdAt,
    weather = parseCardWeather(weather),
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
    tags = tags.joinToString(TAG_SEPARATOR),
    emoji = emoji,
    timeMinuteOfDay = time?.let { it.hour * 60 + it.minute },
    images = images.joinToString(TAG_SEPARATOR),
    createdAt = createdAt,
    weather = weather?.name,
)

internal fun parsePrecision(name: String?): DatePrecision =
    DatePrecision.entries.firstOrNull { it.name == name } ?: DatePrecision.Day

internal fun parseType(name: String?): CardType =
    CardType.entries.firstOrNull { it.name == name } ?: CardType.Event

internal fun parseColor(name: String?): CardColor =
    CardColor.entries.firstOrNull { it.name == name } ?: CardColor.Default

package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardColor
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.clampImportance
import java.time.LocalDate
import java.time.LocalTime

private const val TAG_SEPARATOR = "\u001F"

internal fun TimelineEntity.toDomain(): Timeline =
    Timeline(id = id, name = name, start = LocalDate.ofEpochDay(startEpochDay), position = position)

internal fun Timeline.toEntity(): TimelineEntity =
    TimelineEntity(id = id, name = name, startEpochDay = start.toEpochDay(), position = position)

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
)

internal fun parsePrecision(name: String?): DatePrecision =
    DatePrecision.entries.firstOrNull { it.name == name } ?: DatePrecision.Day

internal fun parseType(name: String?): CardType =
    CardType.entries.firstOrNull { it.name == name } ?: CardType.Event

internal fun parseColor(name: String?): CardColor =
    CardColor.entries.firstOrNull { it.name == name } ?: CardColor.Default

package io.github.toaakash.timeline.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A timeline row. See [io.github.toaakash.timeline.timeline.Timeline] for the domain model. */
@Entity(tableName = "timelines")
data class TimelineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val startEpochDay: Long,
    val position: Int,
)

/**
 * A card row, owned by a timeline. Enums are stored as their names and tags as a single
 * separator-joined string, so no type converters are needed; mapping happens in Mappers.kt.
 * Deleting a timeline cascades to its cards.
 */
@Entity(
    tableName = "cards",
    foreignKeys = [
        ForeignKey(
            entity = TimelineEntity::class,
            parentColumns = ["id"],
            childColumns = ["timelineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("timelineId")],
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timelineId: String,
    val title: String,
    val startEpochDay: Long,
    val startPrecision: String,
    val endEpochDay: Long?,
    val endPrecision: String?,
    val type: String,
    val importance: Int,
    val notes: String?,
    val color: String,
    val tags: String,
    val emoji: String?,
    val timeMinuteOfDay: Int?,
    @ColumnInfo(defaultValue = "''") val images: String = "",
    val createdAt: Long,
)

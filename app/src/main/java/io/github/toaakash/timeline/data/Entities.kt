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
    @ColumnInfo(defaultValue = "'OnePhoto'") val backgroundMode: String = "OnePhoto",
    @ColumnInfo(defaultValue = "'default'") val background: String = "default",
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
    val weather: String? = null,
)

/** Where the user lived from a date on (F58). Deleting a timeline cascades to its homes. */
@Entity(
    tableName = "homes",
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
data class HomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timelineId: String,
    val country: String,
    val startEpochDay: Long,
)

/** A photo for a range of dates (F46). Deleting a timeline cascades to its ranges. */
@Entity(
    tableName = "background_ranges",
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
data class BackgroundRangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timelineId: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val background: String,
    val rank: Long,
)

/**
 * An uploaded background photo (F51), shared by all timelines, with the colours worked out from it
 * when it was added (F56). [file] is a name in the app's private image store.
 */
@Entity(tableName = "background_photos")
data class BackgroundPhotoEntity(
    @PrimaryKey val file: String,
    val addedAt: Long,
    val light: Boolean,
    val panel: Int,
    val accent: Int,
)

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
    // Added in version 4. Lists are separator-joined like tags.
    @ColumnInfo(defaultValue = "''") val uid: String = "",
    @ColumnInfo(defaultValue = "0") val repeatsYearly: Boolean = false,
    val reminderDaysBefore: Int? = null,
    val reminderMinuteOfDay: Int? = null,
    @ColumnInfo(defaultValue = "''") val links: String = "",
    @ColumnInfo(defaultValue = "''") val people: String = "",
    @ColumnInfo(defaultValue = "''") val voiceNotes: String = "",
    val deletedAt: Long? = null,
    // Added in version 5 (F131).
    @ColumnInfo(defaultValue = "0") val favourite: Boolean = false,
)

/** A journal entry (F94). The journal is one for the whole app, so it belongs to no timeline. */
@Entity(tableName = "journal_entries", indices = [Index("epochDay")])
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uid: String,
    val epochDay: Long,
    val text: String,
    val mood: String?,
    val prompt: String?,
    val images: String,
    val voiceNotes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

/** Someone that cards can be linked to (F101), shared by all timelines. */
@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey val uid: String,
    val name: String,
    val emoji: String?,
    val note: String?,
)

/** A named filter (F93). [filter] is the JSON of a CardFilter. */
@Entity(tableName = "saved_filters")
data class SavedFilterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val filter: String,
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

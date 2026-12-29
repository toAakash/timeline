package io.github.toaakash.timeline.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TimelineDao {

    @Query("SELECT * FROM timelines ORDER BY position, name")
    fun observeTimelines(): Flow<List<TimelineEntity>>

    @Query("SELECT * FROM timelines")
    suspend fun allTimelines(): List<TimelineEntity>

    @Query("SELECT COUNT(*) FROM timelines")
    suspend fun timelineCount(): Int

    @Query("SELECT COALESCE(MAX(position), -1) FROM timelines")
    suspend fun maxTimelinePosition(): Int

    @Upsert
    suspend fun upsertTimeline(timeline: TimelineEntity)

    @Query("DELETE FROM timelines WHERE id = :id")
    suspend fun deleteTimeline(id: String)

    @Query("SELECT * FROM cards WHERE timelineId = :timelineId ORDER BY startEpochDay")
    fun observeCards(timelineId: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE timelineId = :timelineId ORDER BY startEpochDay")
    suspend fun cardsOnce(timelineId: String): List<CardEntity>

    @Insert
    suspend fun insertCard(card: CardEntity): Long

    @Insert
    suspend fun insertCards(cards: List<CardEntity>)

    @Update
    suspend fun updateCard(card: CardEntity)

    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun deleteCard(id: Long)

    @Query("UPDATE cards SET timelineId = :newTimelineId WHERE id = :cardId")
    suspend fun moveCard(cardId: Long, newTimelineId: String)

    @Query("SELECT * FROM homes WHERE timelineId = :timelineId ORDER BY startEpochDay, id")
    fun observeHomes(timelineId: String): Flow<List<HomeEntity>>

    @Query("SELECT * FROM homes WHERE timelineId = :timelineId ORDER BY startEpochDay, id")
    suspend fun homesOnce(timelineId: String): List<HomeEntity>

    @Upsert
    suspend fun upsertHome(home: HomeEntity)

    @Insert
    suspend fun insertHomes(homes: List<HomeEntity>)

    @Query("DELETE FROM homes WHERE id = :id")
    suspend fun deleteHome(id: Long)

    @Query("SELECT * FROM background_ranges WHERE timelineId = :timelineId ORDER BY rank")
    fun observeRanges(timelineId: String): Flow<List<BackgroundRangeEntity>>

    @Query("SELECT * FROM background_ranges WHERE timelineId = :timelineId ORDER BY rank")
    suspend fun rangesOnce(timelineId: String): List<BackgroundRangeEntity>

    @Query("SELECT COALESCE(MAX(rank), 0) FROM background_ranges")
    suspend fun maxRangeRank(): Long

    @Upsert
    suspend fun upsertRange(range: BackgroundRangeEntity)

    @Insert
    suspend fun insertRanges(ranges: List<BackgroundRangeEntity>)

    @Query("DELETE FROM background_ranges WHERE id = :id")
    suspend fun deleteRange(id: Long)

    @Query("UPDATE timelines SET backgroundMode = :mode WHERE id = :timelineId")
    suspend fun setBackgroundMode(timelineId: String, mode: String)

    @Query("UPDATE timelines SET background = :background WHERE id = :timelineId")
    suspend fun setBackground(timelineId: String, background: String)

    @Query("UPDATE timelines SET background = :to WHERE background = :from")
    suspend fun replaceBackground(from: String, to: String)

    @Query("UPDATE background_ranges SET background = :to WHERE background = :from")
    suspend fun replaceRangeBackground(from: String, to: String)

    @Query("SELECT * FROM background_photos ORDER BY addedAt")
    fun observePhotos(): Flow<List<BackgroundPhotoEntity>>

    @Upsert
    suspend fun upsertPhoto(photo: BackgroundPhotoEntity)

    @Query("DELETE FROM background_photos WHERE file = :file")
    suspend fun deletePhotoRow(file: String)

    /** Forgets an uploaded photo. Whatever used it goes back to [fallback]. */
    @Transaction
    suspend fun removePhoto(file: String, background: String, fallback: String) {
        replaceBackground(from = background, to = fallback)
        replaceRangeBackground(from = background, to = fallback)
        deletePhotoRow(file)
    }

    /**
     * Applies an import in one transaction so a failure leaves the database untouched (F25).
     * Timelines in [replaceIds] are deleted first (cascading to all they hold), then everything in
     * the import is inserted.
     */
    @Transaction
    suspend fun importAll(
        timelines: List<TimelineEntity>,
        cards: List<CardEntity>,
        homes: List<HomeEntity>,
        ranges: List<BackgroundRangeEntity>,
        replaceIds: List<String>,
    ) {
        replaceIds.forEach { deleteTimeline(it) }
        timelines.forEach { upsertTimeline(it) }
        insertCards(cards)
        insertHomes(homes)
        insertRanges(ranges)
    }
}

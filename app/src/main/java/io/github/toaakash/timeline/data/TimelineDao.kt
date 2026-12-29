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

    @Query("SELECT * FROM cards WHERE timelineId = :timelineId AND deletedAt IS NULL ORDER BY startEpochDay")
    fun observeCards(timelineId: String): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE timelineId = :timelineId AND deletedAt IS NULL ORDER BY startEpochDay")
    suspend fun cardsOnce(timelineId: String): List<CardEntity>

    /** Every card of every timeline, the trash included. */
    @Query("SELECT * FROM cards ORDER BY startEpochDay")
    fun observeEveryCard(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards ORDER BY startEpochDay")
    suspend fun everyCardOnce(): List<CardEntity>

    @Query("UPDATE cards SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setCardDeleted(id: Long, deletedAt: Long?)

    @Query("DELETE FROM cards WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeCards(before: Long)

    @Insert
    suspend fun insertCard(card: CardEntity): Long

    @Insert
    suspend fun insertCards(cards: List<CardEntity>)

    @Update
    suspend fun updateCard(card: CardEntity)

    @Update
    suspend fun updateCards(cards: List<CardEntity>)

    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun deleteCard(id: Long)

    @Query("UPDATE cards SET timelineId = :newTimelineId WHERE id = :cardId")
    suspend fun moveCard(cardId: Long, newTimelineId: String)

    /** Every journal entry, the trash included, newest day first. */
    @Query("SELECT * FROM journal_entries ORDER BY epochDay DESC, createdAt DESC")
    fun observeEveryEntry(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY epochDay DESC, createdAt DESC")
    suspend fun everyEntryOnce(): List<JournalEntryEntity>

    @Upsert
    suspend fun upsertEntry(entry: JournalEntryEntity)

    @Upsert
    suspend fun upsertEntries(entries: List<JournalEntryEntity>)

    @Query("UPDATE journal_entries SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setEntryDeleted(id: Long, deletedAt: Long?)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteEntry(id: Long)

    @Query("DELETE FROM journal_entries WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeEntries(before: Long)

    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE")
    fun observePeople(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people ORDER BY name COLLATE NOCASE")
    suspend fun peopleOnce(): List<PersonEntity>

    @Upsert
    suspend fun upsertPeople(people: List<PersonEntity>)

    @Query("DELETE FROM people WHERE uid = :uid")
    suspend fun deletePersonRow(uid: String)

    /** Forgets a person and saves the [cards] that no longer mention them. */
    @Transaction
    suspend fun removePerson(uid: String, cards: List<CardEntity>) {
        updateCards(cards)
        deletePersonRow(uid)
    }

    @Query("SELECT * FROM saved_filters ORDER BY id")
    fun observeFilters(): Flow<List<SavedFilterEntity>>

    @Query("SELECT * FROM saved_filters ORDER BY id")
    suspend fun filtersOnce(): List<SavedFilterEntity>

    @Upsert
    suspend fun upsertFilters(filters: List<SavedFilterEntity>)

    @Query("DELETE FROM saved_filters WHERE id = :id")
    suspend fun deleteFilter(id: Long)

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

    @Query("SELECT * FROM background_photos ORDER BY addedAt")
    suspend fun photosOnce(): List<BackgroundPhotoEntity>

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
     * Timelines in [ImportRows.replaceIds] are deleted first (cascading to all they hold), then everything in
     * the import is inserted.
     */
    @Transaction
    suspend fun importAll(rows: ImportRows) {
        rows.replaceIds.forEach { deleteTimeline(it) }
        rows.timelines.forEach { upsertTimeline(it) }
        insertCards(rows.cards)
        insertHomes(rows.homes)
        insertRanges(rows.ranges)
        rows.photos.forEach { upsertPhoto(it) }
        upsertPeople(rows.people)
        upsertEntries(rows.entries)
        upsertFilters(rows.filters)
    }
}

/** Everything an import writes. */
data class ImportRows(
    val replaceIds: List<String> = emptyList(),
    val timelines: List<TimelineEntity> = emptyList(),
    val cards: List<CardEntity> = emptyList(),
    val homes: List<HomeEntity> = emptyList(),
    val ranges: List<BackgroundRangeEntity> = emptyList(),
    val photos: List<BackgroundPhotoEntity> = emptyList(),
    val people: List<PersonEntity> = emptyList(),
    val entries: List<JournalEntryEntity> = emptyList(),
    val filters: List<SavedFilterEntity> = emptyList(),
)

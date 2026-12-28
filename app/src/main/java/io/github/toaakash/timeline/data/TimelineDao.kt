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

    /**
     * Applies an import in one transaction so a failure leaves the database untouched (F25).
     * Timelines in [replaceIds] are deleted first (cascading to their cards), then every timeline
     * and card is inserted.
     */
    @Transaction
    suspend fun importAll(
        timelines: List<TimelineEntity>,
        cards: List<CardEntity>,
        replaceIds: List<String>,
    ) {
        replaceIds.forEach { deleteTimeline(it) }
        timelines.forEach { upsertTimeline(it) }
        insertCards(cards)
    }
}

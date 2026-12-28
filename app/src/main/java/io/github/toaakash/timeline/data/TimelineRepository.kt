package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.IndiaTimeline
import io.github.toaakash.timeline.timeline.Timeline
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The single place the app reads and writes timelines and cards. It exposes the data as cold
 * [Flow]s mapped to domain types, and owns first-run seeding of the built-in India timeline plus
 * the one-time migration of any data from the earlier SharedPreferences storage.
 */
class TimelineRepository(
    private val dao: TimelineDao,
    private val legacy: () -> LegacyPrefs.Snapshot,
    private val now: () -> Long = System::currentTimeMillis,
) {
    val timelines: Flow<List<Timeline>> =
        dao.observeTimelines().map { rows -> rows.map { it.toDomain() } }

    fun cards(timelineId: String): Flow<List<Card>> =
        dao.observeCards(timelineId).map { rows -> rows.map { it.toDomain() } }

    suspend fun addCard(card: Card): Long =
        dao.insertCard(card.copy(createdAt = if (card.createdAt == 0L) now() else card.createdAt).toEntity())

    suspend fun updateCard(card: Card) = dao.updateCard(card.toEntity())

    suspend fun deleteCard(id: Long) = dao.deleteCard(id)

    suspend fun moveCard(cardId: Long, newTimelineId: String) = dao.moveCard(cardId, newTimelineId)

    /** Creates a timeline at the end of the list and returns its new id. */
    suspend fun addTimeline(name: String, start: LocalDate): String {
        val id = UUID.randomUUID().toString()
        dao.upsertTimeline(
            TimelineEntity(id = id, name = name, startEpochDay = start.toEpochDay(), position = dao.maxTimelinePosition() + 1),
        )
        return id
    }

    suspend fun renameTimeline(id: String, name: String) {
        val existing = dao.allTimelines().firstOrNull { it.id == id } ?: return
        dao.upsertTimeline(existing.copy(name = name))
    }

    suspend fun deleteTimeline(id: String) = dao.deleteTimeline(id)

    /** Writes the given order, assigning each timeline its index as its position. */
    suspend fun reorderTimelines(orderedIds: List<String>) {
        val byId = dao.allTimelines().associateBy { it.id }
        orderedIds.forEachIndexed { index, id ->
            byId[id]?.let { dao.upsertTimeline(it.copy(position = index)) }
        }
    }

    /** Builds an export bundle for all timelines, or just those in [timelineIds] (F22). */
    suspend fun exportBundle(timelineIds: List<String>?, exportedAt: Long): String {
        val all = dao.allTimelines().map { it.toDomain() }.sortedBy { it.position }
        val chosen = if (timelineIds == null) all else all.filter { it.id in timelineIds }
        val cardsByTimeline = chosen.associate { timeline ->
            timeline.id to dao.cardsOnce(timeline.id).map { it.toDomain() }
        }
        return TimelineBundle.encode(chosen, cardsByTimeline, exportedAt)
    }

    /**
     * Applies a decoded [file] in one transaction (F25). A timeline whose id already exists is
     * either replaced or, for [ImportConflict.KeepBoth], brought in under a fresh id so the
     * existing one is untouched (F24). Imported timelines are appended after the current ones.
     */
    suspend fun applyImport(file: BundleFile, conflict: ImportConflict) {
        val existingIds = dao.allTimelines().map { it.id }.toSet()
        var nextPosition = dao.maxTimelinePosition() + 1
        val timelineEntities = ArrayList<TimelineEntity>()
        val cardEntities = ArrayList<CardEntity>()
        val replaceIds = ArrayList<String>()

        for (bundleTimeline in file.timelines) {
            val clashes = bundleTimeline.id in existingIds
            val targetId = if (clashes && conflict == ImportConflict.KeepBoth) {
                UUID.randomUUID().toString()
            } else {
                bundleTimeline.id
            }
            if (clashes && conflict == ImportConflict.Replace) replaceIds.add(bundleTimeline.id)

            timelineEntities.add(
                TimelineEntity(
                    id = targetId,
                    name = bundleTimeline.name,
                    startEpochDay = bundleTimeline.startEpochDay,
                    position = nextPosition++,
                ),
            )
            bundleTimeline.cards.forEach { bundleCard ->
                // id 0 lets Room assign a fresh primary key, avoiding any clash.
                cardEntities.add(bundleCard.toCard(targetId).copy(id = 0L).toEntity())
            }
        }
        dao.importAll(timelineEntities, cardEntities, replaceIds)
    }

    /**
     * Seeds the database on first run: migrates anything from the old storage, then makes sure the
     * built-in India timeline and its cards are present. Does nothing once data exists.
     *
     * @return the selected timeline id carried over from the old storage, if any.
     */
    suspend fun seedIfEmpty(): String? {
        if (dao.timelineCount() > 0) return null

        val snapshot = legacy()

        // India is built in: seed its curated cards, plus any the user had added to it before.
        dao.upsertTimeline(IndiaTimeline.timeline().toEntity())
        val indiaLegacy = snapshot.cardsByTimelineId[IndiaTimeline.ID].orEmpty()
        dao.insertCards((IndiaTimeline.cards() + indiaLegacy).map { it.toEntity() })

        // The user's own timelines and their cards.
        snapshot.userTimelines.forEachIndexed { index, timeline ->
            dao.upsertTimeline(timeline.copy(position = index + 1).toEntity())
            snapshot.cardsByTimelineId[timeline.id]?.let { cards ->
                dao.insertCards(cards.map { it.toEntity() })
            }
        }
        return snapshot.selectedId
    }
}

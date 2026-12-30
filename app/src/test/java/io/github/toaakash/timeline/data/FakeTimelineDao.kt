package io.github.toaakash.timeline.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The database as plain lists, so that repository rules can be tested without a phone. */
class FakeTimelineDao : TimelineDao {
    private val timelines = MutableStateFlow(emptyList<TimelineEntity>())
    private val cards = MutableStateFlow(emptyList<CardEntity>())
    private val homes = MutableStateFlow(emptyList<HomeEntity>())
    private val ranges = MutableStateFlow(emptyList<BackgroundRangeEntity>())
    private val photos = MutableStateFlow(emptyList<BackgroundPhotoEntity>())
    private val entries = MutableStateFlow(emptyList<JournalEntryEntity>())
    private val people = MutableStateFlow(emptyList<PersonEntity>())
    private val filters = MutableStateFlow(emptyList<SavedFilterEntity>())
    private val relations = MutableStateFlow(emptyList<RelationEntity>())
    private val shared = MutableStateFlow(emptyList<SharedCardEntity>())
    private val history = MutableStateFlow(emptyList<ShareHistoryEntity>())
    private var lastId = 100L

    private fun idFor(id: Long) = if (id == 0L) ++lastId else id

    override fun observeTimelines() = timelines.map { rows -> rows.sortedWith(compareBy({ it.position }, { it.name })) }
    override suspend fun allTimelines() = timelines.value
    override suspend fun timelineCount() = timelines.value.size
    override suspend fun maxTimelinePosition() = timelines.value.maxOfOrNull { it.position } ?: -1
    override suspend fun upsertTimeline(timeline: TimelineEntity) =
        timelines.update { rows -> rows.filter { it.id != timeline.id } + timeline }

    override suspend fun deleteTimeline(id: String) {
        timelines.update { rows -> rows.filter { it.id != id } }
        cards.update { rows -> rows.filter { it.timelineId != id } }
        homes.update { rows -> rows.filter { it.timelineId != id } }
        ranges.update { rows -> rows.filter { it.timelineId != id } }
        relations.update { rows -> rows.filter { it.timelineId != id } }
    }

    private fun cardsOf(rows: List<CardEntity>, id: String) = rows.filter { it.timelineId == id && it.deletedAt == null }.sortedBy { it.startEpochDay }
    override fun observeCards(timelineId: String): Flow<List<CardEntity>> = cards.map { cardsOf(it, timelineId) }
    override suspend fun cardsOnce(timelineId: String) = cardsOf(cards.value, timelineId)
    override suspend fun insertCard(card: CardEntity): Long {
        val id = idFor(card.id)
        cards.update { it + card.copy(id = id) }
        return id
    }
    override suspend fun insertCards(cards: List<CardEntity>) = cards.forEach { insertCard(it) }
    override suspend fun updateCard(card: CardEntity) =
        cards.update { rows -> rows.map { if (it.id == card.id) card else it } }
    override suspend fun deleteCard(id: Long) = cards.update { rows -> rows.filter { it.id != id } }
    override suspend fun moveCard(cardId: Long, newTimelineId: String) =
        cards.update { rows -> rows.map { if (it.id == cardId) it.copy(timelineId = newTimelineId) else it } }

    override fun observeEveryCard() = cards.map { rows -> rows.sortedBy { it.startEpochDay } }
    override suspend fun everyCardOnce() = cards.value.sortedBy { it.startEpochDay }
    override suspend fun setCardDeleted(id: Long, deletedAt: Long?) =
        cards.update { rows -> rows.map { if (it.id == id) it.copy(deletedAt = deletedAt) else it } }
    override suspend fun purgeCards(before: Long) =
        cards.update { rows -> rows.filterNot { it.deletedAt != null && it.deletedAt < before } }
    override suspend fun updateCards(cards: List<CardEntity>) = cards.forEach { updateCard(it) }

    private fun entriesOf(rows: List<JournalEntryEntity>) =
        rows.sortedWith(compareByDescending<JournalEntryEntity> { it.epochDay }.thenByDescending { it.createdAt })
    override fun observeEveryEntry() = entries.map(::entriesOf)
    override suspend fun everyEntryOnce() = entriesOf(entries.value)
    override suspend fun upsertEntry(entry: JournalEntryEntity) =
        entries.update { rows -> rows.filter { it.id != entry.id } + entry.copy(id = idFor(entry.id)) }
    override suspend fun upsertEntries(entries: List<JournalEntryEntity>) = entries.forEach { upsertEntry(it) }
    override suspend fun setEntryDeleted(id: Long, deletedAt: Long?) =
        entries.update { rows -> rows.map { if (it.id == id) it.copy(deletedAt = deletedAt) else it } }
    override suspend fun deleteEntry(id: Long) = entries.update { rows -> rows.filter { it.id != id } }
    override suspend fun purgeEntries(before: Long) =
        entries.update { rows -> rows.filterNot { it.deletedAt != null && it.deletedAt < before } }

    override fun observePeople(): Flow<List<PersonEntity>> = people.map { rows -> rows.sortedBy { it.name.lowercase() } }
    override suspend fun peopleOnce() = people.value.sortedBy { it.name.lowercase() }
    override suspend fun upsertPeople(people: List<PersonEntity>) = people.forEach { person ->
        this.people.update { rows -> rows.filter { it.uid != person.uid } + person }
    }
    override suspend fun deletePersonRow(uid: String) = people.update { rows -> rows.filter { it.uid != uid } }

    override fun observeRelations(): Flow<List<RelationEntity>> = relations
    override suspend fun relationsOnce() = relations.value
    override suspend fun upsertRelations(relations: List<RelationEntity>) = relations.forEach { row ->
        this.relations.update { rows -> rows.filterNot { it.timelineId == row.timelineId && it.personUid == row.personUid } + row }
    }
    override suspend fun deleteRelation(timelineId: String, personUid: String) =
        relations.update { rows -> rows.filterNot { it.timelineId == timelineId && it.personUid == personUid } }
    override suspend fun deleteRelationsOf(personUid: String) = relations.update { rows -> rows.filter { it.personUid != personUid } }

    override fun observeSharedCards(): Flow<List<SharedCardEntity>> = shared
    override suspend fun sharedCardsOnce() = shared.value
    override suspend fun upsertSharedCards(rows: List<SharedCardEntity>) = rows.forEach { row ->
        shared.update { all -> all.filterNot { it.personUid == row.personUid && it.cardUid == row.cardUid } + row }
    }
    override suspend fun deleteSharedCardsOf(personUid: String) = shared.update { rows -> rows.filter { it.personUid != personUid } }

    override fun observeShareHistory(): Flow<List<ShareHistoryEntity>> = history.map { rows -> rows.sortedByDescending { it.at } }
    override suspend fun shareHistoryOnce() = history.value.sortedByDescending { it.at }
    override suspend fun insertShareHistory(rows: List<ShareHistoryEntity>) = history.update { all -> all + rows.map { it.copy(id = idFor(it.id)) } }
    override suspend fun deleteShareHistoryOf(personUid: String) = history.update { rows -> rows.filter { it.personUid != personUid } }

    override fun observeFilters(): Flow<List<SavedFilterEntity>> = filters
    override suspend fun filtersOnce() = filters.value
    override suspend fun upsertFilters(filters: List<SavedFilterEntity>) = filters.forEach { filter ->
        this.filters.update { rows -> rows.filter { it.id != filter.id } + filter.copy(id = idFor(filter.id)) }
    }
    override suspend fun deleteFilter(id: Long) = filters.update { rows -> rows.filter { it.id != id } }

    private fun homesOf(rows: List<HomeEntity>, id: String) =
        rows.filter { it.timelineId == id }.sortedWith(compareBy({ it.startEpochDay }, { it.id }))
    override fun observeHomes(timelineId: String): Flow<List<HomeEntity>> = homes.map { homesOf(it, timelineId) }
    override suspend fun homesOnce(timelineId: String) = homesOf(homes.value, timelineId)
    override suspend fun upsertHome(home: HomeEntity) =
        homes.update { rows -> rows.filter { it.id != home.id } + home.copy(id = idFor(home.id)) }
    override suspend fun insertHomes(homes: List<HomeEntity>) = homes.forEach { upsertHome(it) }
    override suspend fun deleteHome(id: Long) = homes.update { rows -> rows.filter { it.id != id } }

    private fun rangesOf(rows: List<BackgroundRangeEntity>, id: String) =
        rows.filter { it.timelineId == id }.sortedBy { it.rank }
    override fun observeRanges(timelineId: String): Flow<List<BackgroundRangeEntity>> =
        ranges.map { rangesOf(it, timelineId) }
    override suspend fun rangesOnce(timelineId: String) = rangesOf(ranges.value, timelineId)
    override suspend fun maxRangeRank() = ranges.value.maxOfOrNull { it.rank } ?: 0L
    override suspend fun upsertRange(range: BackgroundRangeEntity) =
        ranges.update { rows -> rows.filter { it.id != range.id } + range.copy(id = idFor(range.id)) }
    override suspend fun insertRanges(ranges: List<BackgroundRangeEntity>) = ranges.forEach { upsertRange(it) }
    override suspend fun deleteRange(id: Long) = ranges.update { rows -> rows.filter { it.id != id } }

    override suspend fun setBackgroundMode(timelineId: String, mode: String) =
        timelines.update { rows -> rows.map { if (it.id == timelineId) it.copy(backgroundMode = mode) else it } }
    override suspend fun setBackground(timelineId: String, background: String) =
        timelines.update { rows -> rows.map { if (it.id == timelineId) it.copy(background = background) else it } }
    override suspend fun replaceBackground(from: String, to: String) =
        timelines.update { rows -> rows.map { if (it.background == from) it.copy(background = to) else it } }
    override suspend fun replaceRangeBackground(from: String, to: String) =
        ranges.update { rows -> rows.map { if (it.background == from) it.copy(background = to) else it } }

    override fun observePhotos(): Flow<List<BackgroundPhotoEntity>> = photos
    override suspend fun photosOnce() = photos.value
    override suspend fun upsertPhoto(photo: BackgroundPhotoEntity) =
        photos.update { rows -> rows.filter { it.file != photo.file } + photo }
    override suspend fun deletePhotoRow(file: String) = photos.update { rows -> rows.filter { it.file != file } }
}

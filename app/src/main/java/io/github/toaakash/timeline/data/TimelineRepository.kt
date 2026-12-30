package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BackgroundMode
import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.BuiltInTimeline
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CricketTimelines
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.IndiaTimeline
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.PersonRelation
import io.github.toaakash.timeline.timeline.PhotoTint
import io.github.toaakash.timeline.timeline.ProfileId
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.Relation
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.ShareEvent
import io.github.toaakash.timeline.timeline.SharedCard
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.cardsToUnlink
import io.github.toaakash.timeline.timeline.encode
import io.github.toaakash.timeline.timeline.parseBackground
import io.github.toaakash.timeline.timeline.parseBackgroundMode
import io.github.toaakash.timeline.timeline.parseKind
import io.github.toaakash.timeline.timeline.trashCutoff
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A new stable id for a card, person or journal entry. */
internal fun newUid(): String = UUID.randomUUID().toString()

/**
 * The single place the app reads and writes timelines and cards. It exposes the data as cold
 * [Flow]s mapped to domain types, and owns first-run seeding of the built-in India timeline plus
 * the one-time migration of any data from the earlier SharedPreferences storage.
 */
class TimelineRepository(
    private val dao: TimelineDao,
    private val legacy: () -> LegacyPrefs.Snapshot,
    private val now: () -> Long = System::currentTimeMillis,
    // The phone's model, which goes into the ID of a new timeline (F140).
    private val phone: String = "",
) {
    val timelines: Flow<List<Timeline>> =
        dao.observeTimelines().map { rows -> rows.map { it.toDomain() } }

    fun cards(timelineId: String): Flow<List<Card>> =
        dao.observeCards(timelineId).map { rows -> rows.map { it.toDomain() } }

    /** The cards of every timeline, without the trash. */
    val allCards: Flow<List<Card>> =
        dao.observeEveryCard().map { rows -> rows.filter { it.deletedAt == null }.map { it.toDomain() } }

    /** Deleted cards that can still be restored, last deleted first (F100). */
    val deletedCards: Flow<List<Card>> = dao.observeEveryCard().map { rows ->
        rows.filter { it.deletedAt != null }.sortedByDescending { it.deletedAt }.map { it.toDomain() }
    }

    /** The journal, newest day first, without the trash. */
    val journal: Flow<List<JournalEntry>> =
        dao.observeEveryEntry().map { rows -> rows.filter { it.deletedAt == null }.map { it.toDomain() } }

    val deletedEntries: Flow<List<JournalEntry>> = dao.observeEveryEntry().map { rows ->
        rows.filter { it.deletedAt != null }.sortedByDescending { it.deletedAt }.map { it.toDomain() }
    }

    val people: Flow<List<Person>> = dao.observePeople().map { rows -> rows.map { it.toDomain() } }

    /** What the people are to the owners of the timelines (F145). */
    val relations: Flow<List<PersonRelation>> = dao.observeRelations().map { rows -> rows.mapNotNull { it.toDomain() } }

    /** What went to or came from each person, and when (F151, F152). */
    val sharedCards: Flow<List<SharedCard>> = dao.observeSharedCards().map { rows -> rows.map { it.toDomain() } }

    val shareHistory: Flow<List<ShareEvent>> = dao.observeShareHistory().map { rows -> rows.map { it.toDomain() } }

    suspend fun peopleNow(): List<Person> = dao.peopleOnce().map { it.toDomain() }

    suspend fun timelinesNow(): List<Timeline> = dao.allTimelines().map { it.toDomain() }

    suspend fun homesNow(timelineId: String): List<Home> = dao.homesOnce(timelineId).map { it.toDomain() }

    suspend fun sharedCardsNow(): List<SharedCard> = dao.sharedCardsOnce().map { it.toDomain() }

    suspend fun shareHistoryNow(): List<ShareEvent> = dao.shareHistoryOnce().map { it.toDomain() }

    /** The cards with these uids, the trash included. */
    suspend fun cardsWithUids(uids: Set<String>): List<Card> = dao.everyCardOnce().filter { it.uid in uids }.map { it.toDomain() }

    /** Saves what a share changes in one go, and remembers it. */
    suspend fun saveShare(people: List<Person>, new: List<Card>, changed: List<Card>, shared: List<SharedCard>, history: List<ShareEvent>) =
        dao.saveShare(
            people = people.map { it.toEntity() },
            new = new.map { it.copy(createdAt = now()).toEntity() },
            changed = changed.map { it.toEntity() },
            rows = shared.map { SharedCardEntity(it.personUid, it.cardUid, it.localHash, it.wireHash, it.omitted.sorted().joinToString(","), now()) },
            history = history.map { ShareHistoryEntity(personUid = it.personUid, sent = it.sent, cards = it.cards, at = it.at) },
        )

    val savedFilters: Flow<List<SavedFilter>> = dao.observeFilters().map { rows -> rows.mapNotNull { it.toDomain() } }

    suspend fun activeCards(): List<Card> = dao.everyCardOnce().filter { it.deletedAt == null }.map { it.toDomain() }

    suspend fun activeEntries(): List<JournalEntry> =
        dao.everyEntryOnce().filter { it.deletedAt == null }.map { it.toDomain() }

    suspend fun saveEntry(entry: JournalEntry) = dao.upsertEntry(
        entry.copy(
            uid = entry.uid.ifEmpty(::newUid),
            createdAt = if (entry.createdAt == 0L) now() else entry.createdAt,
            updatedAt = now(),
        ).toEntity(),
    )

    suspend fun savePerson(person: Person) = dao.upsertPeople(listOf(person.toEntity()))

    /** Removes a person and takes them off every card, the trash included. */
    suspend fun deletePerson(uid: String) = dao.removePerson(
        uid,
        dao.everyCardOnce().map { it.toDomain() }.filter { uid in it.people }
            .map { it.copy(people = it.people - uid).toEntity() },
    )

    /** Sets what a person is to the owner of a timeline, or takes it away with null. */
    suspend fun setRelation(timelineId: String, personUid: String, relation: Relation?) {
        if (relation == null) {
            dao.deleteRelation(timelineId, personUid)
        } else {
            dao.upsertRelations(listOf(PersonRelation(timelineId, personUid, relation).toEntity()))
        }
    }

    suspend fun saveFilter(filter: SavedFilter) = dao.upsertFilters(listOf(filter.toEntity()))

    suspend fun deleteFilter(id: Long) = dao.deleteFilter(id)

    suspend fun trashCard(id: Long) = dao.setCardDeleted(id, now())

    suspend fun restoreCard(id: Long) = dao.setCardDeleted(id, null)

    suspend fun trashEntry(id: Long) = dao.setEntryDeleted(id, now())

    suspend fun restoreEntry(id: Long) = dao.setEntryDeleted(id, null)

    suspend fun deleteEntry(id: Long) = dao.deleteEntry(id)

    suspend fun emptyTrash() {
        dao.purgeCards(Long.MAX_VALUE)
        dao.purgeEntries(Long.MAX_VALUE)
    }

    /** Removes for good whatever has been in the trash for longer than 30 days. */
    suspend fun purgeTrash() {
        dao.purgeCards(trashCutoff(now()))
        dao.purgeEntries(trashCutoff(now()))
    }

    /** Every stored photo that something still uses, the trash included. */
    suspend fun imagesInUse(): Set<String> {
        val backgrounds = dao.allTimelines().flatMap { timeline ->
            dao.rangesOnce(timeline.id).map { it.background } + timeline.background
        }.mapNotNull { (parseBackground(it) as? TimelineBackground.Custom)?.file }
        return (dao.everyCardOnce().map { it.toDomain() }.flatMap { card -> card.images + card.sides.flatMap { it.images } } +
            dao.allTimelines().mapNotNull { it.photo } + dao.peopleOnce().mapNotNull { it.photo } +
            dao.everyEntryOnce().flatMap { it.toDomain().images } +
            dao.photosOnce().map { it.file } + backgrounds).toSet()
    }

    /** Every stored voice note that something still uses, the trash included. */
    suspend fun voiceNotesInUse(): Set<String> =
        (dao.everyCardOnce().flatMap { it.toDomain().voiceNotes } +
            dao.everyEntryOnce().flatMap { it.toDomain().voiceNotes }).toSet()

    fun homes(timelineId: String): Flow<List<Home>> =
        dao.observeHomes(timelineId).map { rows -> rows.map { it.toDomain() } }

    fun backgroundRanges(timelineId: String): Flow<List<BackgroundRange>> =
        dao.observeRanges(timelineId).map { rows -> rows.map { it.toDomain() } }

    /** Uploaded background photos, oldest first. */
    val backgroundPhotos: Flow<List<BackgroundPhoto>> =
        dao.observePhotos().map { rows -> rows.map { it.toDomain() } }

    suspend fun saveHome(home: Home) = dao.upsertHome(home.toEntity())

    suspend fun deleteHome(id: Long) = dao.deleteHome(id)

    suspend fun setBackgroundMode(timelineId: String, mode: BackgroundMode) =
        dao.setBackgroundMode(timelineId, mode.name)

    suspend fun setBackground(timelineId: String, background: TimelineBackground) =
        dao.setBackground(timelineId, background.encode())

    /** Adds or updates [range], ranking it last so that it wins where ranges overlap (F49). */
    suspend fun saveBackgroundRange(range: BackgroundRange) {
        if (!range.isValid) return
        dao.upsertRange(range.copy(rank = dao.maxRangeRank() + 1).toEntity())
    }

    suspend fun deleteBackgroundRange(id: Long) = dao.deleteRange(id)

    suspend fun addBackgroundPhoto(file: String, tint: PhotoTint) =
        dao.upsertPhoto(BackgroundPhoto(file, now(), tint).toEntity())

    suspend fun removeBackgroundPhoto(file: String) =
        dao.removePhoto(file, TimelineBackground.Custom(file).encode(), TimelineBackground.Default.encode())

    /**
     * Carries over the single background that versions before 1.0.2 used for the whole app: it
     * becomes the One photo background of every timeline that has none yet (F53).
     */
    suspend fun adoptAppBackground(background: TimelineBackground) =
        dao.replaceBackground(from = TimelineBackground.Default.encode(), to = background.encode())

    suspend fun addCard(card: Card): Long {
        val new = card.withValidFields().copy(
            uid = card.uid.ifEmpty(::newUid),
            createdAt = if (card.createdAt == 0L) now() else card.createdAt,
        )
        return dao.insertCard(new.toEntity())
    }

    /** Saves [card]. Links that other cards hold to it are dropped if it no longer lists them (F75). */
    suspend fun updateCard(card: Card) {
        val saved = card.withValidFields().copy(uid = card.uid.ifEmpty(::newUid), occurrence = 0)
        val unlinked = cardsToUnlink(saved, dao.everyCardOnce().map { it.toDomain() })
        dao.updateCards((unlinked + saved).map { it.toEntity() })
    }

    suspend fun deleteCard(id: Long) = dao.deleteCard(id)

    suspend fun moveCard(cardId: Long, newTimelineId: String) = dao.moveCard(cardId, newTimelineId)

    /** Creates a timeline at the end of the list and returns its new id. */
    suspend fun addTimeline(name: String, start: LocalDate, kind: ProfileKind = ProfileKind.Person): String {
        val id = UUID.randomUUID().toString()
        dao.upsertTimeline(
            TimelineEntity(
                id = id,
                name = name,
                startEpochDay = start.toEpochDay(),
                position = dao.maxTimelinePosition() + 1,
                kind = kind.name,
                profileId = ProfileId.of(name, now(), phone),
            ),
        )
        return id
    }

    /** Saves the profile of a timeline (F144). Its ID stays as it is, whatever changes. */
    suspend fun saveProfile(timeline: Timeline) {
        val existing = dao.allTimelines().firstOrNull { it.id == timeline.id } ?: return
        dao.upsertTimeline(
            existing.copy(
                name = timeline.name,
                startEpochDay = timeline.start.toEpochDay(),
                kind = timeline.kind.name,
                about = timeline.about,
                photo = timeline.photo,
            ),
        )
    }

    /** Gives an ID to every timeline without one: those from before 1.0.4, or from an old export (F140). */
    suspend fun assignProfileIds() = dao.allTimelines().filter { it.profileId.isEmpty() }.forEach {
        dao.upsertTimeline(it.copy(profileId = newProfileId(it.id, it.name)))
    }

    private fun newProfileId(timelineId: String, name: String): String =
        if (timelineId in BUILT_IN) ProfileId.builtIn(timelineId) else ProfileId.of(name, now(), phone)

    suspend fun deleteTimeline(id: String) = dao.deleteTimeline(id)

    /** Writes the given order, assigning each timeline its index as its position. */
    suspend fun reorderTimelines(orderedIds: List<String>) {
        val byId = dao.allTimelines().associateBy { it.id }
        orderedIds.forEachIndexed { index, id ->
            byId[id]?.let { dao.upsertTimeline(it.copy(position = index)) }
        }
    }

    /**
     * Builds the JSON of an export: everything, or just the timelines in [timelineIds] with the people
     * on their cards (F22). The journal and saved filters only come with everything, so sharing one
     * timeline never gives away a diary (F105). Private cards are left out of it for the same reason (F148).
     */
    suspend fun exportBundle(timelineIds: List<String>?, exportedAt: Long): String {
        val all = dao.allTimelines().map { it.toDomain() }.sortedBy { it.position }
        val chosen = if (timelineIds == null) all else all.filter { it.id in timelineIds }
        val cards = chosen.associate { timeline ->
            timeline.id to dao.cardsOnce(timeline.id).map { it.toDomain() }.filter { timelineIds == null || !it.isPrivate }
        }
        val relations = dao.relationsOnce().mapNotNull { it.toDomain() }.filter { row -> chosen.any { it.id == row.timelineId } }
        val ranges = chosen.associate { timeline -> timeline.id to dao.rangesOnce(timeline.id).map { it.toDomain() } }
        val people = dao.peopleOnce().map { it.toDomain() }
        val peopleOnCards = (cards.values.flatten().flatMap { it.people } + relations.map { it.personUid }).toSet()
        val photos = dao.photosOnce().map { it.toDomain() }
        val photosUsed = (chosen.map { it.background } + ranges.values.flatten().map { it.background })
            .mapNotNull { (it as? TimelineBackground.Custom)?.file }.toSet()
        return TimelineBundle.encode(
            timelines = chosen,
            cardsByTimelineId = cards,
            exportedAt = exportedAt,
            homesByTimelineId = chosen.associate { timeline ->
                timeline.id to dao.homesOnce(timeline.id).map { it.toDomain() }
            },
            rangesByTimelineId = ranges,
            people = if (timelineIds == null) people else people.filter { it.uid in peopleOnCards },
            journal = if (timelineIds == null) activeEntries() else emptyList(),
            savedFilters = if (timelineIds == null) dao.filtersOnce().mapNotNull { it.toDomain() } else emptyList(),
            backgroundPhotos = photos.filter { it.file in photosUsed },
            relations = relations,
        )
    }

    /**
     * Applies a decoded [file] in one transaction (F25). A timeline whose id already exists is
     * either replaced or, for [ImportConflict.KeepBoth], brought in under a fresh id so the
     * existing one is untouched (F24). Imported timelines are appended after the current ones.
     *
     * People and journal entries that are already here stay as they are, except that Replace takes the
     * file's version of an entry unless the one here is newer. [media] gives the new name of each photo and
     * voice note that was copied in; one that is missing from it is left off its card.
     */
    suspend fun applyImport(file: BundleFile, conflict: ImportConflict, media: Map<String, String> = emptyMap()) {
        val here = dao.allTimelines().associateBy { it.id }
        val existingIds = here.keys
        val replaceIds = if (conflict == ImportConflict.Replace) {
            file.timelines.map { it.id }.filter { it in existingIds }
        } else {
            emptyList()
        }
        // An export of one timeline leaves out its private cards, so replacing it must not lose them (F148).
        val uidsInFile = file.timelines.flatMap { timeline -> timeline.cards.map { it.uid } }.toSet()
        val privateCards = dao.everyCardOnce()
            .filter { it.timelineId in replaceIds && it.isPrivate && it.deletedAt == null && it.uid !in uidsInFile }
        val keptUids = (dao.everyCardOnce().filter { it.timelineId !in replaceIds } + privateCards).map { it.uid }.toSet()

        // A card that is already here, or is in the file twice, gets a new uid. Links follow it.
        val newUids = HashMap<String, String>()
        fun uidFor(old: String): String {
            val uid = if (old.isEmpty() || old in keptUids || old in newUids) newUid() else old
            if (old.isNotEmpty()) newUids.putIfAbsent(old, uid)
            return uid
        }

        val peopleHere = dao.peopleOnce().map { it.uid }.toSet()
        val knownPeople = peopleHere + file.people.map { it.uid }
        var nextPosition = dao.maxTimelinePosition() + 1
        var nextRank = dao.maxRangeRank() + 1
        val timelines = ArrayList<TimelineEntity>()
        val cards = ArrayList<Card>()
        val homes = ArrayList<HomeEntity>()
        val ranges = ArrayList<BackgroundRangeEntity>()
        val relations = ArrayList<RelationEntity>()

        fun background(text: String): TimelineBackground = when (val parsed = parseBackground(text)) {
            is TimelineBackground.Custom -> TimelineBackground.Custom(media[parsed.file] ?: parsed.file)
            else -> parsed
        }

        for (bundleTimeline in file.timelines) {
            val clashes = bundleTimeline.id in existingIds
            val targetId = if (clashes && conflict == ImportConflict.KeepBoth) newUid() else bundleTimeline.id
            timelines.add(
                TimelineEntity(
                    id = targetId,
                    name = bundleTimeline.name,
                    startEpochDay = bundleTimeline.startEpochDay,
                    position = nextPosition++,
                    backgroundMode = parseBackgroundMode(bundleTimeline.backgroundMode).name,
                    background = background(bundleTimeline.background).encode(),
                    kind = parseKind(bundleTimeline.kind).name,
                    // An ID that this timeline has here already stays (F140).
                    profileId = here[bundleTimeline.id]?.profileId?.ifEmpty { null }
                        ?: ProfileId.parse(bundleTimeline.profileId)
                        ?: newProfileId(bundleTimeline.id, bundleTimeline.name),
                    about = bundleTimeline.about,
                    photo = bundleTimeline.photo?.let { media[it] },
                ),
            )
            bundleTimeline.relations.filter { it.person in knownPeople }
                .forEach { relations.add(RelationEntity(targetId, it.person, it.relation)) }
            bundleTimeline.homes.forEach { homes.add(it.toHome(targetId).toEntity()) }
            // The file lists ranges in the order they were saved, which decides overlaps.
            bundleTimeline.backgroundRanges
                .map { it.toRange(targetId).copy(background = background(it.background)) }
                .filter { it.isValid }
                .forEach { ranges.add(it.copy(rank = nextRank++).toEntity()) }
            bundleTimeline.cards.forEach { bundleCard ->
                // id 0 lets Room assign a fresh primary key, avoiding any clash.
                val card = bundleCard.toCard(targetId)
                cards.add(
                    card.copy(
                        uid = uidFor(card.uid),
                        images = card.images.mapNotNull { media[it] },
                        voiceNotes = card.voiceNotes.mapNotNull { media[it] },
                        people = card.people.filter { it in knownPeople },
                        sides = card.sides.map { side -> side.copy(images = side.images.mapNotNull { media[it] }) },
                    ),
                )
            }
        }

        val entriesHere = dao.everyEntryOnce().associateBy { it.uid }
        val entries = file.journal.distinctBy { it.uid }.mapNotNull { bundled ->
            val here = entriesHere[bundled.uid]
            // One in the trash comes back. Otherwise Replace only wins with a version that isn't older.
            val keepHere = here != null && here.deletedAt == null &&
                (conflict == ImportConflict.KeepBoth || here.updatedAt > bundled.updatedAt)
            if (keepHere) return@mapNotNull null
            bundled.toEntry().let { entry ->
                entry.copy(
                    id = here?.id ?: 0L,
                    uid = entry.uid.ifEmpty(::newUid),
                    images = entry.images.mapNotNull { media[it] },
                    voiceNotes = entry.voiceNotes.mapNotNull { media[it] },
                ).toEntity()
            }
        }
        val filtersHere = dao.filtersOnce().map { it.name to it.filter }.toSet()

        dao.importAll(
            ImportRows(
                replaceIds = replaceIds,
                timelines = timelines,
                cards = cards.map { card ->
                    // Links to cards that are neither in the file nor already here lead nowhere.
                    card.copy(links = card.links.mapNotNull { newUids[it] ?: it.takeIf { uid -> uid in keptUids } })
                        .toEntity()
                } + privateCards.map { it.copy(id = 0L) },
                homes = homes,
                ranges = ranges,
                photos = file.backgroundPhotos.mapNotNull { photo ->
                    media[photo.file]?.let {
                        BackgroundPhotoEntity(it, now(), photo.light, photo.panel, photo.accent)
                    }
                },
                people = file.people.filter { it.uid !in peopleHere }
                    .map { bundled ->
                        val person = bundled.toPerson()
                        // Someone else's file can't vouch for a key.
                        person.copy(photo = person.photo?.let { media[it] }, keyVerified = false).toEntity()
                    },
                relations = relations.distinctBy { it.timelineId to it.personUid },
                entries = entries,
                filters = file.savedFilters.filter { parseFilter(it.filter) != null }
                    .filter { (it.name to it.filter) !in filtersHere }
                    .map { SavedFilterEntity(name = it.name, filter = it.filter) },
            ),
        )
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
        dao.insertCards((IndiaTimeline.cards() + indiaLegacy).map { it.copy(uid = newUid()).toEntity() })

        // The user's own timelines and their cards.
        snapshot.userTimelines.forEachIndexed { index, timeline ->
            dao.upsertTimeline(timeline.copy(position = index + 1).toEntity())
            snapshot.cardsByTimelineId[timeline.id]?.let { cards ->
                dao.insertCards(cards.map { it.copy(uid = newUid()).toEntity() })
            }
        }
        return snapshot.selectedId
    }

    /**
     * Adds what is new in the [builtIn] timelines: whole ones after the user's own, and for one that is
     * already here the cards, homes and card details that a later version brought (F125, F127).
     *
     * @param added ids of the timelines, uids of the later cards and other keys that were added before. Whatever the user
     *   deleted since is in it too, so it doesn't come back.
     * @return the ids and uids to remember as added.
     */
    suspend fun addBuiltIns(
        added: Set<String>,
        builtIn: List<BuiltInTimeline> = CricketTimelines.all(),
        people: List<Person> = CricketTimelines.people(),
    ): Set<String> {
        val all = added + builtIn.flatMap { entry -> entry.laterCards.map { it.uid } + entry.timeline.id + entry.homesKey + entry.detailsKey } + INDIA_HOME + CONNECTIONS
        if (all.size == added.size) return added
        val timelinesHere = dao.allTimelines().map { it.id }.toSet()
        val allHere = dao.everyCardOnce().map { it.toDomain() }
        val cardsHere = allHere.map { it.uid }.toSet()
        val new = builtIn.filter { it.timeline.id !in added && it.timeline.id !in timelinesHere }
        val open = timelinesHere + new.map { it.timeline.id }
        val first = dao.maxTimelinePosition() + 1
        val later = builtIn.filter { it.timeline.id in open }.flatMap { it.laterCards }
            .filter { it.uid !in added && it.uid !in cardsHere }
        // Homes that the user set up are left as they are.
        val homes = builtIn.filter { it.timeline.id in open && it.homesKey !in added }
            .filter { dao.homesOnce(it.timeline.id).isEmpty() }.flatMap { it.homes }.toMutableList()
        // Without a home the India timeline has no weather at all.
        if (INDIA_HOME !in added && IndiaTimeline.ID in timelinesHere && dao.homesOnce(IndiaTimeline.ID).isEmpty()) {
            homes += IndiaTimeline.home()
        }
        val detailed = builtIn.filter { it.timeline.id in timelinesHere && it.detailsKey !in added }
            .flatMap { entry -> withDetails(entry, allHere.filter { it.timelineId == entry.timeline.id }) }
        dao.importAll(
            ImportRows(
                timelines = new.mapIndexed { index, it -> it.timeline.copy(position = first + index).toEntity() },
                // Links and people are filled in below, once every card is here.
                cards = (new.flatMap { it.cards }.map { if (it.uid.isEmpty() || it.uid in cardsHere) it.copy(uid = newUid()) else it } + later)
                    .map { it.copy(links = emptyList(), people = emptyList()).toEntity() },
                homes = homes.map { it.toEntity() },
            ),
        )
        dao.updateCards(detailed.map { it.toEntity() })
        val fresh = (new.flatMap { it.cards } + later).map { it.uid }.toSet()
        connect(builtIn.filter { it.timeline.id in open }, people, fresh.takeIf { CONNECTIONS in added })
        return all
    }

    /**
     * Tags and links the cards of [builtIn] timelines as they come with the app (F157): all of them, or just those
     * in [only]. A phone may have a card under another uid, and may have a person of that name already, who is then
     * connected instead of added twice.
     */
    private suspend fun connect(builtIn: List<BuiltInTimeline>, people: List<Person>, only: Set<String>?) {
        val here = dao.everyCardOnce().map { it.toDomain() }.groupBy { it.timelineId }
        // The card on this phone for each built-in one, by the built-in uid.
        val found = HashMap<String, Card>()
        builtIn.forEach { entry ->
            val cards = here[entry.timeline.id].orEmpty()
            val byUid = cards.associateBy { it.uid }
            val byTitle = cards.associateBy { it.title to it.start }
            (entry.cards + entry.laterCards).forEach { card ->
                (byUid[card.uid] ?: byTitle[card.title to card.start])?.let { found[card.uid] = it }
            }
        }
        val shipped = builtIn.flatMap { it.cards + it.laterCards }.filter { it.uid in found && (only == null || it.uid in only) }
        val peopleHere = dao.peopleOnce().map { it.toDomain() }
        val wanted = (shipped.flatMap { it.people } + builtIn.flatMap { it.relations }.map { it.personUid }).toSet()
        val persons = HashMap<String, Person>()
        people.filter { it.uid in wanted }.forEach { person ->
            val match = peopleHere.firstOrNull { it.uid == person.uid }
                ?: peopleHere.firstOrNull { it.profileId == null && it.name.equals(person.name, ignoreCase = true) }
            when {
                match != null -> persons[person.uid] = if (match.profileId == null) match.copy(profileId = person.profileId) else match
                // Someone the user removed stays away.
                only == null -> persons[person.uid] = person
            }
        }
        dao.upsertPeople(persons.values.filter { it !in peopleHere }.map { it.toEntity() })
        if (only == null) {
            val known = dao.relationsOnce().map { it.timelineId to it.personUid }.toSet()
            val relations = builtIn.flatMap { it.relations }
                .mapNotNull { row -> persons[row.personUid]?.let { row.copy(personUid = it.uid) } }
                .filter { (it.timelineId to it.personUid) !in known }
            dao.upsertRelations(relations.map { it.toEntity() })
        }
        val changed = shipped.mapNotNull { card ->
            val mine = found.getValue(card.uid)
            mine.copy(
                people = (mine.people + card.people.mapNotNull { persons[it]?.uid }).distinct(),
                links = (mine.links + card.links.mapNotNull { found[it]?.uid }).distinct(),
            ).takeIf { it != mine }
        }
        dao.updateCards(changed.map { it.toEntity() })
    }

    /**
     * The cards of a built-in timeline that are [here] already, with the tags, photos and details that they
     * lack. What the user wrote or picked stays. A card with another title or date is taken as theirs.
     */
    private fun withDetails(entry: BuiltInTimeline, here: List<Card>): List<Card> {
        val byUid = entry.laterCards.associateBy { it.uid }
        val byTitle = entry.cards.associateBy { it.title to it.start }
        return here.mapNotNull { card ->
            val latest = byUid[card.uid] ?: byTitle[card.title to card.start] ?: return@mapNotNull null
            val missing = latest.notes.orEmpty().split("\n\n").drop(1).filter { it !in card.notes.orEmpty() }
            card.copy(
                notes = if (missing.isEmpty()) card.notes else (listOfNotNull(card.notes) + missing).joinToString("\n\n"),
                tags = (card.tags + latest.tags).distinct(),
                images = card.images.ifEmpty { latest.images },
            ).takeIf { it != card }
        }
    }

    private val BuiltInTimeline.homesKey get() = "${timeline.id}/homes"

    /** Goes up when built-in cards get more details, so that phones which have them catch up. */
    private val BuiltInTimeline.detailsKey get() = "${timeline.id}/details-1"

    private companion object {
        const val INDIA_HOME = "india/homes"
        const val CONNECTIONS = "cricket/connections-1"
        val BUILT_IN = setOf(IndiaTimeline.ID, CricketTimelines.KOHLI, CricketTimelines.DHONI, CricketTimelines.TEAM)
    }
}

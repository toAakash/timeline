package io.github.toaakash.timeline

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.toaakash.timeline.data.AudioStore
import io.github.toaakash.timeline.data.BackupService
import io.github.toaakash.timeline.data.BuiltInStore
import io.github.toaakash.timeline.data.ImageStore
import io.github.toaakash.timeline.data.ImportConflict
import io.github.toaakash.timeline.data.LegacyBackground
import io.github.toaakash.timeline.data.OpenResult
import io.github.toaakash.timeline.data.OpenedBundle
import io.github.toaakash.timeline.data.SelectionStore
import io.github.toaakash.timeline.data.TimelineRepository
import io.github.toaakash.timeline.reminders.Reminders
import io.github.toaakash.timeline.timeline.BackgroundMode
import io.github.toaakash.timeline.timeline.BackgroundPhoto
import io.github.toaakash.timeline.timeline.BackgroundRange
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.IndiaTimeline
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.PersonRelation
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.Relation
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.ShareEvent
import io.github.toaakash.timeline.timeline.SharedCard
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.cardFrom
import io.github.toaakash.timeline.widget.MemoryWidget
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds the app's timeline state: the list of timelines, which one is open, and that timeline's
 * cards. Reads and writes go through the [TimelineRepository]; the UI only sees state flows and
 * calls intent functions.
 */
class TimelineViewModel(
    private val repository: TimelineRepository,
    private val selectionStore: SelectionStore,
    private val builtInStore: BuiltInStore,
    private val legacyBackground: LegacyBackground,
    private val imageStore: ImageStore,
    private val audioStore: AudioStore,
    private val backups: BackupService,
    private val resolver: ContentResolver,
    // Lets the reminders and the widget catch up with the cards.
    private val onCardsChanged: suspend () -> Unit,
) : ViewModel() {

    private val selectedIdState = MutableStateFlow(selectionStore.load())

    val timelines: StateFlow<List<Timeline>> =
        repository.timelines.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The open timeline: the selected one if it still exists, otherwise the first available. */
    val selected: StateFlow<Timeline?> =
        combine(timelines, selectedIdState) { list, id ->
            list.firstOrNull { it.id == id } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val cards: StateFlow<List<Card>> =
        selected.flatMapLatest { timeline ->
            if (timeline == null) flowOf(emptyList()) else repository.cards(timeline.id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Everything outside the open timeline that the screens need. */
    val library: StateFlow<Library> = combine(
        repository.allCards,
        repository.journal,
        repository.people,
        repository.savedFilters,
        combine(
            repository.deletedCards,
            repository.deletedEntries,
            repository.relations,
            repository.sharedCards,
            repository.shareHistory,
        ) { cards, entries, relations, shared, history ->
            Library(deletedCards = cards, deletedEntries = entries, relations = relations, shared = shared, shareHistory = history)
        },
    ) { cards, journal, people, filters, rest ->
        rest.copy(cards = cards, journal = journal, people = people, savedFilters = filters)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Library())

    val homes: StateFlow<List<Home>> = ofSelected { repository.homes(it) }

    val backgroundRanges: StateFlow<List<BackgroundRange>> = ofSelected { repository.backgroundRanges(it) }

    /** Null until the photos have loaded, so that colours don't flash while the app opens. */
    val backgroundPhotos: StateFlow<List<BackgroundPhoto>?> =
        repository.backgroundPhotos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> ofSelected(load: (String) -> Flow<List<T>>): StateFlow<List<T>> =
        selected.map { it?.id }.distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else load(id) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val migratedSelection = repository.seedIfEmpty()
            if (selectedIdState.value == null) {
                selectedIdState.value = migratedSelection ?: IndiaTimeline.ID
            }
            builtInStore.save(repository.addBuiltIns(builtInStore.load()))
            repository.assignProfileIds()
            adoptLegacyBackground()
            tidyUp()
        }
        viewModelScope.launch {
            // Wait for a pause, so that a run of changes counts as one.
            repository.allCards.distinctUntilChanged().collectLatest {
                delay(CATCH_UP_MILLIS)
                onCardsChanged()
            }
        }
    }

    /** Empties what is past its 30 days from the trash, then deletes files that nothing uses any more. */
    private suspend fun tidyUp() = withContext(Dispatchers.IO) {
        repository.purgeTrash()
        val dayAgo = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        imageStore.removeUnused(repository.imagesInUse(), dayAgo)
        audioStore.removeUnused(repository.voiceNotesInUse(), dayAgo)
    }

    /** Hands the background of versions before 1.0.2 to the timelines (F53). Safe to repeat if interrupted. */
    private suspend fun adoptLegacyBackground() {
        val photo = legacyBackground.uploadedPhoto()
        if (photo != null) imageStore.tint(photo)?.let { repository.addBackgroundPhoto(photo, it) }
        val active = legacyBackground.active()
        if (active != null && active != TimelineBackground.Default) repository.adoptAppBackground(active)
        if (photo != null || active != null) legacyBackground.clear()
    }

    fun saveHome(home: Home) = viewModelScope.launch { repository.saveHome(home) }

    fun deleteHome(id: Long) = viewModelScope.launch { repository.deleteHome(id) }

    fun setBackgroundMode(timelineId: String, mode: BackgroundMode) = viewModelScope.launch {
        repository.setBackgroundMode(timelineId, mode)
    }

    fun setBackground(timelineId: String, background: TimelineBackground) = viewModelScope.launch {
        repository.setBackground(timelineId, background)
    }

    fun saveBackgroundRange(range: BackgroundRange) = viewModelScope.launch {
        repository.saveBackgroundRange(range)
    }

    fun deleteBackgroundRange(id: Long) = viewModelScope.launch { repository.deleteBackgroundRange(id) }

    /** Keeps a photo already saved in the image store, with the colours worked out from it. */
    fun addBackgroundPhoto(file: String) = viewModelScope.launch {
        imageStore.tint(file)?.let { repository.addBackgroundPhoto(file, it) }
    }

    fun removeBackgroundPhoto(file: String) = viewModelScope.launch {
        repository.removeBackgroundPhoto(file)
        imageStore.delete(file)
    }

    fun selectTimeline(id: String) {
        selectedIdState.value = id
        selectionStore.save(id)
    }

    fun addTimeline(name: String, start: LocalDate, kind: ProfileKind) = viewModelScope.launch {
        selectTimeline(repository.addTimeline(name, start, kind))
    }

    fun saveProfile(timeline: Timeline) = viewModelScope.launch { repository.saveProfile(timeline) }

    fun setRelation(timelineId: String, personUid: String, relation: Relation?) = viewModelScope.launch {
        repository.setRelation(timelineId, personUid, relation)
    }

    fun deleteTimeline(id: String) = viewModelScope.launch {
        repository.deleteTimeline(id)
        if (selectedIdState.value == id) selectedIdState.value = IndiaTimeline.ID
    }

    fun reorderTimelines(orderedIds: List<String>) = viewModelScope.launch {
        repository.reorderTimelines(orderedIds)
    }

    fun addCard(card: Card) = viewModelScope.launch { repository.addCard(card) }

    fun updateCard(card: Card) = viewModelScope.launch { repository.updateCard(card) }

    fun trashCard(id: Long) = viewModelScope.launch { repository.trashCard(id) }

    fun restoreCard(id: Long) = viewModelScope.launch { repository.restoreCard(id) }

    /** Deletes a card for good. Its files go the next time the app tidies up. */
    fun deleteCard(id: Long) = viewModelScope.launch { repository.deleteCard(id) }

    fun saveEntry(entry: JournalEntry) = viewModelScope.launch { repository.saveEntry(entry) }

    fun trashEntry(id: Long) = viewModelScope.launch { repository.trashEntry(id) }

    fun restoreEntry(id: Long) = viewModelScope.launch { repository.restoreEntry(id) }

    fun deleteEntry(id: Long) = viewModelScope.launch { repository.deleteEntry(id) }

    fun emptyTrash() = viewModelScope.launch { repository.emptyTrash() }

    fun savePerson(person: Person) = viewModelScope.launch { repository.savePerson(person) }

    fun deletePerson(uid: String) = viewModelScope.launch { repository.deletePerson(uid) }

    fun saveFilter(filter: SavedFilter) = viewModelScope.launch { repository.saveFilter(filter) }

    fun deleteFilter(id: Long) = viewModelScope.launch { repository.deleteFilter(id) }

    /** A card made from a journal entry, with its own copies of the photos and voice notes (F98). */
    suspend fun cardDraft(entry: JournalEntry, timelineId: String): Card = withContext(Dispatchers.IO) {
        cardFrom(entry, timelineId).copy(
            images = entry.images.mapNotNull(imageStore::duplicate),
            voiceNotes = entry.voiceNotes.mapNotNull(audioStore::duplicate),
        )
    }

    fun moveCard(cardId: Long, newTimelineId: String) = viewModelScope.launch {
        repository.moveCard(cardId, newTimelineId)
    }

    /** Writes an export of all timelines, or just [timelineIds], to [uri] (F22). Leaving the screen doesn't stop it. */
    suspend fun export(timelineIds: List<String>?, password: CharArray?, uri: Uri): Boolean = viewModelScope.async {
        withContext(Dispatchers.IO) {
            runCatching {
                val out = resolver.openOutputStream(uri, "wt") ?: throw IOException("Could not open the file")
                backups.export(timelineIds, password, out)
            }.isSuccess
        }
    }.await()

    suspend fun openBundle(uri: Uri, password: CharArray?): OpenResult =
        viewModelScope.async { backups.open(uri, password) }.await()

    suspend fun importBundle(bundle: OpenedBundle, conflict: ImportConflict): ImportResult = viewModelScope.async {
        when {
            !backups.import(bundle, conflict) -> ImportResult.Failed
            backups.missesBackgrounds(bundle) -> ImportResult.DoneWithoutPhotos
            else -> ImportResult.Done
        }
    }.await()

    companion object {
        private const val CATCH_UP_MILLIS = 1_000L

        /** Builds the view model on the app's shared services. */
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val services = AppServices.get(appContext)
                    return TimelineViewModel(
                        repository = services.repository,
                        selectionStore = SelectionStore(appContext),
                        builtInStore = BuiltInStore(appContext),
                        legacyBackground = LegacyBackground(appContext),
                        imageStore = services.images,
                        audioStore = services.audio,
                        backups = services.backups,
                        resolver = appContext.contentResolver,
                        onCardsChanged = {
                            Reminders.sync(appContext)
                            MemoryWidget.update(appContext)
                        },
                    ) as T
                }
            }
        }
    }
}

enum class ImportResult { Done, DoneWithoutPhotos, Failed }

/** Cards of every timeline, the journal, people, saved filters, the trash and what was shared. */
data class Library(
    val cards: List<Card> = emptyList(),
    val journal: List<JournalEntry> = emptyList(),
    val people: List<Person> = emptyList(),
    val savedFilters: List<SavedFilter> = emptyList(),
    val deletedCards: List<Card> = emptyList(),
    val deletedEntries: List<JournalEntry> = emptyList(),
    val relations: List<PersonRelation> = emptyList(),
    val shared: List<SharedCard> = emptyList(),
    val shareHistory: List<ShareEvent> = emptyList(),
)

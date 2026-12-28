package io.github.toaakash.timeline

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.toaakash.timeline.data.BundleFile
import io.github.toaakash.timeline.data.ImportConflict
import io.github.toaakash.timeline.data.LegacyPrefs
import io.github.toaakash.timeline.data.SelectionStore
import io.github.toaakash.timeline.data.TimelineDatabase
import io.github.toaakash.timeline.data.TimelineRepository
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.IndiaTimeline
import io.github.toaakash.timeline.timeline.Timeline
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Holds the app's timeline state: the list of timelines, which one is open, and that timeline's
 * cards. Reads and writes go through the [TimelineRepository]; the UI only sees state flows and
 * calls intent functions.
 */
class TimelineViewModel(
    private val repository: TimelineRepository,
    private val selectionStore: SelectionStore,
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

    init {
        viewModelScope.launch {
            val migratedSelection = repository.seedIfEmpty()
            if (selectedIdState.value == null) {
                selectedIdState.value = migratedSelection ?: IndiaTimeline.ID
            }
        }
    }

    fun selectTimeline(id: String) {
        selectedIdState.value = id
        selectionStore.save(id)
    }

    fun addTimeline(name: String, start: LocalDate) = viewModelScope.launch {
        selectTimeline(repository.addTimeline(name, start))
    }

    fun renameTimeline(id: String, name: String) = viewModelScope.launch {
        repository.renameTimeline(id, name)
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

    fun deleteCard(id: Long) = viewModelScope.launch { repository.deleteCard(id) }

    fun moveCard(cardId: Long, newTimelineId: String) = viewModelScope.launch {
        repository.moveCard(cardId, newTimelineId)
    }

    /** Builds export JSON for all timelines, or just [timelineIds] (F22). */
    suspend fun buildBundle(timelineIds: List<String>?): String =
        repository.exportBundle(timelineIds, System.currentTimeMillis())

    fun applyImport(file: BundleFile, conflict: ImportConflict) = viewModelScope.launch {
        repository.applyImport(file, conflict)
    }

    companion object {
        /** Builds the view model with a repository backed by the Room database. */
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val dao = TimelineDatabase.get(appContext).timelineDao()
                    val repository = TimelineRepository(
                        dao = dao,
                        legacy = { LegacyPrefs.read(appContext) },
                    )
                    return TimelineViewModel(repository, SelectionStore(appContext)) as T
                }
            }
        }
    }
}

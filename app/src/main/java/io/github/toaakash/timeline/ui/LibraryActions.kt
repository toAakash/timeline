package io.github.toaakash.timeline.ui

import android.net.Uri
import io.github.toaakash.timeline.ImportResult
import io.github.toaakash.timeline.data.ImportConflict
import io.github.toaakash.timeline.data.OpenResult
import io.github.toaakash.timeline.data.OpenedBundle
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.cardFrom

/** The screens that open over the tabs from the side panel. */
enum class Screen { People, Trash, YearReview, Moods, AutoBackup, AppLock }

/** What the app was opened for from outside: the widget's add button, or a card from a reminder. */
sealed interface LaunchRequest {
    data object AddCard : LaunchRequest
    data class OpenCard(val id: Long) : LaunchRequest
}

/** Everything the screens can do beyond the open timeline. The defaults do nothing, for previews. */
class LibraryActions(
    val onTrashCard: (Long) -> Unit = {},
    val onRestoreCard: (Long) -> Unit = {},
    val onDeleteCard: (Long) -> Unit = {},
    val onSaveEntry: (JournalEntry) -> Unit = {},
    val onTrashEntry: (Long) -> Unit = {},
    val onRestoreEntry: (Long) -> Unit = {},
    val onDeleteEntry: (Long) -> Unit = {},
    val onEmptyTrash: () -> Unit = {},
    val onSavePerson: (Person) -> Unit = {},
    val onDeletePerson: (String) -> Unit = {},
    val onSaveFilter: (SavedFilter) -> Unit = {},
    val onDeleteFilter: (Long) -> Unit = {},
    val onCardDraft: suspend (JournalEntry, String) -> Card = { entry, timelineId -> cardFrom(entry, timelineId) },
    val onExport: suspend (List<String>?, CharArray?, Uri) -> Boolean = { _, _, _ -> false },
    val onOpenBundle: suspend (Uri, CharArray?) -> OpenResult = { _, _ -> OpenResult.Invalid },
    val onImport: suspend (OpenedBundle, ImportConflict) -> ImportResult = { _, _ -> ImportResult.Failed },
    val onLockChanged: () -> Unit = {},
)

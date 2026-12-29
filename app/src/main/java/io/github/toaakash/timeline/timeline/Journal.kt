package io.github.toaakash.timeline.timeline

import androidx.annotation.StringRes
import io.github.toaakash.timeline.R
import java.time.LocalDate
import java.time.YearMonth

/** How a day felt, best first (F96). The face and the name both show, so colour is never the only sign. */
enum class Mood(@param:StringRes val label: Int, val emoji: String) {
    Great(R.string.mood_great, "\uD83D\uDE04"),
    Good(R.string.mood_good, "\uD83D\uDE42"),
    Okay(R.string.mood_okay, "\uD83D\uDE10"),
    Low(R.string.mood_low, "\uD83D\uDE41"),
    Awful(R.string.mood_awful, "\uD83D\uDE22"),
}

/** One journal entry (F94). The journal belongs to the user and not to a timeline. */
data class JournalEntry(
    val id: Long = 0L,
    val uid: String = "",
    val date: LocalDate,
    val text: String = "",
    val mood: Mood? = null,
    // The question the user answered, kept as text so that it survives changes to the list.
    val prompt: String? = null,
    val images: List<String> = emptyList(),
    val voiceNotes: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
) {
    /** Nothing worth saving. */
    val isBlank: Boolean get() = text.isBlank() && mood == null && images.isEmpty() && voiceNotes.isEmpty()
}

/** Which of [count] questions to ask on [date]: a new one each day, and [skip] more when the user asks (F95). */
fun promptIndex(date: LocalDate, count: Int, skip: Int = 0): Int = Math.floorMod(date.toEpochDay() + skip, count)

/** The mood of each day in [year]. With several entries on a day, the latest one with a mood counts (F97). */
fun moodsIn(year: Int, entries: List<JournalEntry>): Map<LocalDate, Mood> =
    entries.filter { it.date.year == year && it.mood != null }
        .sortedBy { it.createdAt }
        .associate { it.date to it.mood!! }

/** How often each mood came up in [month]. */
fun moodCounts(moods: Map<LocalDate, Mood>, month: YearMonth): Map<Mood, Int> =
    moods.filterKeys { YearMonth.from(it) == month }.values.groupingBy { it }.eachCount()

/** A new card filled in from [entry] (F98). Photos and voice notes are copied separately. */
fun cardFrom(entry: JournalEntry, timelineId: String): Card {
    val lines = entry.text.trim().lines()
    val first = lines.first().trim()
    val title = if (first.length <= MAX_TITLE) first else first.take(MAX_TITLE).substringBeforeLast(' ').trimEnd() + "…"
    // Keep the whole text unless the title already says all of it.
    val notes = entry.text.trim().takeIf { it != title }?.ifBlank { null }
    return Card(
        timelineId = timelineId,
        title = title,
        start = DatePoint(entry.date, DatePrecision.Day),
        type = CardType.Thought,
        notes = notes,
        emoji = entry.mood?.emoji,
    )
}

private const val MAX_TITLE = 60

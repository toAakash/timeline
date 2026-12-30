package io.github.toaakash.timeline.ui

import androidx.annotation.PluralsRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.RelativeTime
import io.github.toaakash.timeline.timeline.RelativeUnit
import io.github.toaakash.timeline.timeline.Story
import io.github.toaakash.timeline.timeline.buildMemories
import io.github.toaakash.timeline.timeline.firstDay
import io.github.toaakash.timeline.timeline.lastDay
import io.github.toaakash.timeline.timeline.onThisDay
import io.github.toaakash.timeline.timeline.relativeTime
import io.github.toaakash.timeline.timeline.returnsBetween
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.launch

private enum class When { Now, Past, Future }

/**
 * The Memories tab. Slides at the top tell [stories] made from what is already there (F135). Below them
 * are the lists: this day in earlier years (F82), what is happening now, the cards coming up next and the
 * ones just gone by, and a few random ones from further back.
 */
@Composable
internal fun MemoriesScreen(
    cards: List<Card>,
    today: LocalDate,
    onCardClick: (Card) -> Unit,
    modifier: Modifier = Modifier,
    entries: List<JournalEntry> = emptyList(),
    onEntryClick: (JournalEntry) -> Unit = {},
    stories: List<Story> = emptyList(),
    // False while something covers the tab, so that the slides wait.
    playing: Boolean = true,
    onOpenStory: (Story) -> Unit = {},
    onShuffleStories: () -> Unit = {},
) {
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    val memories = remember(cards, today, seed) {
        // Birthdays and other yearly cards count on their next and latest return, not only the first day.
        val around = cards.flatMap { listOf(it) + it.returnsBetween(today.minusYears(1).plusDays(1), today.plusYears(1)) }
        buildMemories(around, today, Random(seed))
    }
    val onThisDay = remember(cards, entries, today) { onThisDay(cards, entries, today) }

    if (cards.isEmpty() && onThisDay.isEmpty && stories.isEmpty()) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.memories_empty), textAlign = TextAlign.Center)
        }
        return
    }

    val pager = rememberPagerState { stories.size }
    val scope = rememberCoroutineScope()
    val side = Modifier.padding(horizontal = 16.dp)

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Leaves a look at the list below, except on a phone held sideways.
        val slides = (maxHeight * 0.66f).coerceIn(230.dp, 470.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (stories.isNotEmpty()) {
                item(key = "stories-header") {
                    SectionHeader(stringResource(R.string.stories), side) {
                        ShuffleButton {
                            onShuffleStories()
                            scope.launch { pager.scrollToPage(0) }
                        }
                    }
                }
                item(key = "stories") {
                    StorySlides(
                        stories = stories,
                        pager = pager,
                        today = today,
                        playing = playing,
                        onOpen = onOpenStory,
                        modifier = Modifier.height(slides),
                    )
                }
            }

            if (!onThisDay.isEmpty) {
                item(key = "day-header") { SectionHeader(stringResource(R.string.on_this_day), side) }
                items(onThisDay.cards, key = { "day-${it.key}" }) { MemoryItem(it, today, When.Past, onCardClick, side) }
                items(onThisDay.entries, key = { "entry-${it.id}" }) { entry ->
                    Box(side) { EntryRow(entry, onClick = { onEntryClick(entry) }) }
                }
            }

            if (memories.happeningNow.isNotEmpty()) {
                item(key = "now-header") { SectionHeader(stringResource(R.string.memories_now), side) }
                items(memories.happeningNow, key = { "now-${it.key}" }) { MemoryItem(it, today, When.Now, onCardClick, side) }
            }

            item(key = "upcoming-header") { SectionHeader(stringResource(R.string.memories_upcoming), side) }
            if (memories.upcoming.isEmpty()) {
                item(key = "upcoming-empty") { EmptyNote(stringResource(R.string.memories_nothing_upcoming), side) }
            }
            items(memories.upcoming, key = { "upcoming-${it.key}" }) { MemoryItem(it, today, When.Future, onCardClick, side) }

            item(key = "recent-header") { SectionHeader(stringResource(R.string.memories_recent), side) }
            if (memories.recent.isEmpty()) {
                item(key = "recent-empty") { EmptyNote(stringResource(R.string.memories_nothing_recent), side) }
            }
            items(memories.recent, key = { "recent-${it.key}" }) { MemoryItem(it, today, When.Past, onCardClick, side) }

            if (memories.random.isNotEmpty()) {
                item(key = "random-header") {
                    SectionHeader(stringResource(R.string.memories_random), side) { ShuffleButton { seed = Random.nextInt() } }
                }
                items(memories.random, key = { "random-${it.key}" }) { MemoryItem(it, today, When.Past, onCardClick, side) }
            }
        }
    }
}

@Composable
private fun ShuffleButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_shuffle),
            contentDescription = null,
            modifier = Modifier.padding(end = 6.dp),
        )
        Text(stringResource(R.string.memories_shuffle))
    }
}

@Composable
private fun SectionHeader(title: String, modifier: Modifier, action: @Composable (() -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        action?.invoke()
    }
}

@Composable
private fun EmptyNote(text: String, modifier: Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MemoryItem(card: Card, today: LocalDate, timing: When, onClick: (Card) -> Unit, modifier: Modifier) {
    val accent = card.color.accent()
    val relative = when (timing) {
        When.Now ->
            if (card.firstDay == today && card.lastDay == today) stringResource(R.string.relative_today)
            else stringResource(R.string.memory_ongoing)
        When.Past -> relativeText(relativeTime(today, card.lastDay))
        When.Future -> relativeText(relativeTime(today, card.firstDay))
    }
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = { onClick(card) },
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box {
            // Without a photo or an emoji, the first letter stands in for one.
            FadingPicture(card.previewImage, card.emoji ?: card.title.take(1).uppercase(), accent, ROW_EDGE_PX, emojiSize = 32)
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                modifier = Modifier.heightIn(min = 88.dp).pictureGap().padding(start = 2.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = card.dateText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = listOfNotNull(card.returnLabel(today), relative).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
            }
        }
    }
}

/** How far off a date is, in words. */
@Composable
internal fun relativeText(relative: RelativeTime?): String {
    if (relative == null) return stringResource(R.string.relative_today)
    @PluralsRes val plural = when (relative.unit) {
        RelativeUnit.Days -> R.plurals.relative_days
        RelativeUnit.Weeks -> R.plurals.relative_weeks
        RelativeUnit.Months -> R.plurals.relative_months
        RelativeUnit.Years -> R.plurals.relative_years
    }
    val amount = LocalContext.current.resources.getQuantityString(plural, relative.amount, relative.amount)
    return stringResource(if (relative.future) R.string.relative_future else R.string.relative_past, amount)
}

private const val ROW_EDGE_PX = 480

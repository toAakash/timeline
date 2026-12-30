package io.github.toaakash.timeline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Moment
import io.github.toaakash.timeline.timeline.Recap
import io.github.toaakash.timeline.timeline.Story
import io.github.toaakash.timeline.timeline.WeatherLevels
import io.github.toaakash.timeline.timeline.lastDay
import io.github.toaakash.timeline.timeline.relativeTime
import java.time.LocalDate
import kotlin.math.abs

/** A page of an open story. Null stands for the recap's numbers, which come first. */
private typealias Page = Moment?

private fun Story.pages(): List<Page> = (if (recap != null) listOf<Page>(null) else emptyList()) + moments

/**
 * Plays [stories] over the whole screen, starting with the one called [startId] (F137). A tap on the
 * right goes on and a tap on the left goes back. Holding pauses, a swipe to the side changes story, and a
 * swipe down closes. It also waits while [covered] by an open card.
 */
@Composable
internal fun StoryViewer(
    stories: List<Story>,
    startId: String,
    today: LocalDate,
    covered: Boolean,
    movingWeather: Boolean,
    onOpenCard: (Card) -> Unit,
    onOpenEntry: (JournalEntry) -> Unit,
    onClose: () -> Unit,
) {
    var storyId by rememberSaveable { mutableStateOf(startId) }
    var pageIndex by rememberSaveable { mutableIntStateOf(0) }
    val at = stories.indexOfFirst { it.id == storyId }
    if (at < 0) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val story = stories[at]
    val pages = remember(story) { story.pages() }
    val index = pageIndex.coerceIn(pages.indices)

    fun open(next: Int, page: Int = 0) {
        val to = stories.getOrNull(next) ?: return onClose()
        storyId = to.id
        pageIndex = page
    }
    fun forward() = if (index < pages.lastIndex) pageIndex = index + 1 else open(at + 1)
    fun back() = when {
        index > 0 -> pageIndex = index - 1
        at > 0 -> open(at - 1, stories[at - 1].pages().lastIndex)
        else -> Unit
    }

    BackHandler(enabled = !covered, onBack = onClose)
    val auto = rememberAutoPlay()
    var held by remember { mutableStateOf(false) }
    val playing = auto && !held && !covered
    val progress = remember(storyId, index) { Animatable(0f) }
    if (playing) {
        LaunchedEffect(progress, stories) {
            // Recaps and long notes take longer to read.
            val left = pages[index].readingMillis() * (1 - progress.value)
            progress.animateTo(1f, tween(left.toInt(), easing = LinearEasing))
            forward()
        }
    }

    PhotoTheme(tint = null, dark = true) {
        val store = rememberImageStore()
        LaunchedEffect(story, index) {
            // So that the next photo is there when its turn comes.
            pages.getOrNull(index + 1)?.images?.firstOrNull()?.let { store.load(it, PAGE_EDGE_PX) }
        }
        val goOn = stringResource(R.string.story_next)
        val goBack = stringResource(R.string.story_previous)
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Crossfade(story to index, animationSpec = tween(320), label = "page") { (shown, page) ->
                val shownPages = remember(shown) { shown.pages() }
                val current = shown == story && page == index
                StoryPage(
                    story = shown,
                    page = shownPages[page.coerceIn(shownPages.indices)],
                    today = today,
                    moving = playing && current,
                    movingWeather = movingWeather && current && !covered,
                    onOpenCard = onOpenCard,
                    onOpenEntry = onOpenEntry,
                    gestures = Modifier
                        .semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(goOn) { forward(); true },
                                CustomAccessibilityAction(goBack) { back(); true },
                            )
                        }
                        .pointerInput(shown, page) {
                            detectTapGestures(
                                onPress = {
                                    held = true
                                    try { tryAwaitRelease() } finally { held = false }
                                },
                                // Letting go after a long look should not move on.
                                onLongPress = {},
                                onTap = { if (it.x < size.width * 0.3f) back() else forward() },
                            )
                        }
                        .pointerInput(shown, page) {
                            var moved = Offset.Zero
                            detectDragGestures(
                                onDragStart = { moved = Offset.Zero },
                                onDragEnd = {
                                    val far = 56.dp.toPx()
                                    when {
                                        moved.y > far * 1.5f && moved.y > abs(moved.x) -> onClose()
                                        moved.x < -far && -moved.x > abs(moved.y) -> open(at + 1)
                                        moved.x > far && at > 0 && moved.x > abs(moved.y) -> open(at - 1)
                                    }
                                },
                            ) { change, amount ->
                                change.consume()
                                moved += amount
                            }
                        },
                )
            }
            Column(Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Segments(pages.size, index, progress = { if (auto) progress.value else 1f })
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    StoryLabel(story)
                    Box(Modifier.weight(1f))
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close), tint = Color.White)
                    }
                }
            }
        }
    }
}

/** How far the story is: one bar for each page, the current one filling up. */
@Composable
private fun Segments(count: Int, index: Int, progress: () -> Float) {
    val place = stringResource(R.string.story_page, index + 1, count)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = place },
    ) {
        repeat(count) { segment ->
            Box(
                Modifier.weight(1f).height(3.dp).drawBehind {
                    val round = CornerRadius(size.height / 2)
                    drawRoundRect(Color.White.copy(alpha = 0.34f), cornerRadius = round)
                    val part = if (segment < index) 1f else if (segment == index) progress() else 0f
                    drawRoundRect(Color.White, size = Size(size.width * part, size.height), cornerRadius = round)
                },
            )
        }
    }
}

@Composable
private fun StoryPage(
    story: Story,
    page: Page,
    today: LocalDate,
    moving: Boolean,
    movingWeather: Boolean,
    onOpenCard: (Card) -> Unit,
    onOpenEntry: (JournalEntry) -> Unit,
    gestures: Modifier,
) {
    val names = if (page == null) story.cover else page.images.take(1)
    val photos = names.map { rememberStoredImage(it, PAGE_EDGE_PX) }
    val look = remember(story, page) { page?.look() ?: story.look() }
    val zoom = slowZoom(moving)
    val weather = (page as? Moment.OfCard)?.card?.weather
    val motion = rememberWeatherMotion(target = weather?.levels ?: WeatherLevels.None, enabled = movingWeather && weather != null)
    OverPicture(
        photos = photos,
        picture = {
            val grow = Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom()
                scaleY = zoom()
            }
            val photo = photos.singleOrNull()
            if (photo != null && photo.width > photo.height) {
                WidePhoto(names.first(), photo, grow)
            } else {
                StoryPicture(photos, look, grow)
            }
            WeatherLayer(motion, light = false, modifier = Modifier.fillMaxSize())
            // Keeps the bars and the close button readable over a bright sky.
            Box(
                Modifier.fillMaxWidth().height(150.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent))),
            )
        },
        modifier = Modifier.fillMaxSize().then(gestures),
    ) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(14.dp)) {
            StoryGlass(look.color(), Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (page) {
                        null -> RecapWords(story, story.recap!!, today)
                        is Moment.OfCard -> CardWords(page.card, today, onOpenCard)
                        is Moment.OfEntry -> EntryWords(page.entry, today, onOpenEntry)
                    }
                }
            }
        }
    }
}

/** A photo that is wider than it is tall, whole, over a soft copy of itself that fills the screen. */
@Composable
private fun WidePhoto(name: String, photo: ImageBitmap, modifier: Modifier) {
    // A tiny copy already looks soft when it is this large, also on phones that can't blur.
    val soft = rememberStoredImage(name, SOFT_EDGE_PX)
    Box(modifier) {
        soft?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, alpha = 0.6f, modifier = Modifier.fillMaxSize().blur(24.dp)) }
        Image(
            bitmap = photo,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alignment = BiasAlignment(0f, -0.3f),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ColumnScope.CardWords(card: Card, today: LocalDate, onOpen: (Card) -> Unit) {
    val ago = relativeText(relativeTime(today, minOf(card.lastDay, today)))
    Detail("${card.dateText()} · $ago")
    Headline(card.title)
    card.notes?.let { Body(it) }
    PageButton(stringResource(R.string.story_open_card)) { onOpen(card) }
}

@Composable
private fun ColumnScope.EntryWords(entry: JournalEntry, today: LocalDate, onOpen: (JournalEntry) -> Unit) {
    Detail(entry.date.formatted("dMMMyyyy") + " · " + relativeText(relativeTime(today, entry.date)))
    entry.mood?.let { Headline("${it.emoji} ${stringResource(it.label)}") }
    if (entry.text.isNotBlank()) Body(entry.text)
    PageButton(stringResource(R.string.story_open_entry)) { onOpen(entry) }
}

@Composable
private fun RecapWords(story: Story, recap: Recap, today: LocalDate) {
    Headline(story.title(today), size = 38)
    val numbers = listOfNotNull(
        recap.cards.takeIf { it > 0 }?.let { it to pluralStringResource(R.plurals.story_cards_word, it) },
        recap.photos.takeIf { it > 0 }?.let { it to pluralStringResource(R.plurals.story_photos_word, it) },
        recap.journalDays.takeIf { it > 0 }?.let { it to pluralStringResource(R.plurals.story_journal_word, it) },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        numbers.forEach { (number, word) ->
            Column(Modifier.weight(1f, fill = false).semantics(mergeDescendants = true) {}) {
                Text("$number", fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Detail(word)
            }
        }
    }
    val chips = listOfNotNull(
        recap.topMood?.let { stringResource(R.string.story_mostly, it.emoji, stringResource(it.label)) },
    ) + recap.people.map { listOfNotNull(it.emoji, it.name).joinToString(" ") }
    if (chips.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            chips.forEach {
                Text(
                    text = it,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.28f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun Headline(text: String, size: Int = 27) {
    Text(
        text = text,
        fontSize = size.sp,
        lineHeight = (size * 1.16f).sp,
        fontWeight = FontWeight.Bold,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(shadow = glassTextShadow()),
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun Detail(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = TextStyle(shadow = glassTextShadow()),
    )
}

@Composable
private fun Body(text: String) {
    Text(
        text = text,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        maxLines = 5,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(shadow = glassTextShadow()),
    )
}

@Composable
private fun ColumnScope.PageButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF10172B)),
        modifier = Modifier.align(Alignment.Start).padding(top = 4.dp),
    ) { Text(text) }
}

private fun Page.readingMillis(): Int = when (this) {
    null -> 6500
    is Moment.OfCard -> 5000 + (card.notes?.length ?: 0).coerceAtMost(200) * 18
    is Moment.OfEntry -> 5000 + entry.text.length.coerceAtMost(200) * 18
}

private const val PAGE_EDGE_PX = 1440
private const val SOFT_EDGE_PX = 40

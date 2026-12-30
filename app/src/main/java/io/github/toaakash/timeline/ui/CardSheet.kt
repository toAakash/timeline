package io.github.toaakash.timeline.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardSide
import io.github.toaakash.timeline.timeline.CardWeather
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileId
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.nextReturn
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

/**
 * A card's details. The sheet grows out of the card at [from] and shrinks back into it when closed
 * (F57). It is part of the timeline screen rather than a dialog, so the photo and the weather stay
 * visible behind it. [onWeather] is null when the card can't have weather or the view is not Day (F68).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardSheet(
    card: Card,
    from: Rect?,
    onDismiss: () -> Unit,
    onAddHere: () -> Unit,
    onEdit: () -> Unit,
    onWeather: ((CardWeather?) -> Unit)?,
    linked: List<Card> = emptyList(),
    people: List<Person> = emptyList(),
    onOpenCard: (Card) -> Unit = {},
    onOpenPerson: (Person) -> Unit = {},
    onShowOnTimeline: () -> Unit = {},
    onDelete: () -> Unit = {},
    onFavourite: (Boolean) -> Unit = {},
    me: Timeline? = null,
    sender: String? = null,
    onSide: (CardSide) -> Unit = {},
) {
    val dark = isDarkSurface
    val glass = LocalGlass.current
    val accent = card.color.accent()
    val grown = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch {
            grown.animateTo(0f, tween(SHRINK_MILLIS))
            onDismiss()
        }
    }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(GROW_MILLIS, easing = FastOutSlowInEasing)) }
    BackHandler(onBack = close)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = grown.value }
                .background(Color.Black.copy(alpha = 0.14f))
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = stringResource(R.string.close),
                    onClick = close,
                ),
        )
        var place by remember { mutableStateOf(Rect.Zero) }
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = glass.panel.copy(alpha = max(glass.panel.alpha, 0.93f)),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, glass.edge),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(12.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.72f)
                .onPlaced { place = Rect(it.positionInRoot(), it.size.toSize()) }
                .graphicsLayer {
                    val p = grown.value
                    val start = from
                    transformOrigin = TransformOrigin(0f, 0f)
                    if (start != null && place.width > 0f && place.height > 0f) {
                        scaleX = lerp(start.width / place.width, 1f, p)
                        scaleY = lerp(start.height / place.height, 1f, p)
                        translationX = (start.left - place.left) * (1 - p)
                        translationY = (start.top - place.top) * (1 - p)
                    } else {
                        translationY = place.height * 0.25f * (1 - p)
                    }
                    alpha = min(1f, p * 4)
                }
                .semantics { paneTitle = card.title },
        ) {
            Column(
                modifier = Modifier
                    .graphicsLayer { alpha = ((grown.value - 0.4f) / 0.6f).coerceIn(0f, 1f) }
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            ) {
                if (card.images.isNotEmpty()) {
                    PhotoStrip(card.images)
                    Spacer(Modifier.height(16.dp))
                }

                card.emoji?.let { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 48.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(16.dp))
                }

                Row {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    FavouriteButton(card.favourite, onFavourite)
                    IconButton(onClick = close) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = card.dateText(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CardTiming(card)
                card.place?.let { TimingLine(R.drawable.ic_home, stringResource(R.string.in_place, it)) }
                if (card.origin != null) TimingLine(R.drawable.ic_share, stringResource(R.string.from_person, sender ?: ProfileId.format(card.origin)))
                if (card.isPrivate) TimingLine(R.drawable.ic_lock, stringResource(R.string.private_card))

                Spacer(Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        contentColor = accent,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = stringResource(card.type.label),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }
                    PopupImportanceDots(card.importance, accent)
                }

                card.notes?.let { notes ->
                    Spacer(Modifier.height(20.dp))
                    Surface(
                        color = if (dark) Color.White.copy(alpha = 0.06f)
                        else Color.Black.copy(alpha = 0.04f),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                        )
                    }
                }

                if (card.tags.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        card.tags.forEach { tag ->
                            Surface(
                                color = accent.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                if (card.voiceNotes.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.voice_notes), style = MaterialTheme.typography.labelLarge)
                    VoiceNoteList(card.voiceNotes)
                }

                if (people.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.people), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        people.forEach { person ->
                            AssistChip(onClick = { onOpenPerson(person) }, label = { Text(person.label()) })
                        }
                    }
                }

                if (me != null && (card.sides.isNotEmpty() || people.isNotEmpty() || card.origin != null)) {
                    CardSides(card.sides, me, onSide)
                }

                if (linked.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.linked_cards), style = MaterialTheme.typography.labelLarge)
                    linked.forEach { other ->
                        TextButton(onClick = { onOpenCard(other) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            SmallIcon(R.drawable.ic_link, null)
                            Text(
                                text = listOfNotNull(other.emoji, other.title, "·", other.dateText()).joinToString(" "),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }

                onWeather?.let {
                    Spacer(Modifier.height(20.dp))
                    WeatherChoices(selected = card.weather, onSelect = it)
                }

                Spacer(Modifier.height(20.dp))

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetAction(R.drawable.ic_edit, R.string.edit, onEdit)
                    SheetAction(R.drawable.ic_add, R.string.add_here, onAddHere)
                    SheetAction(R.drawable.ic_timeline, R.string.show_on_timeline, onShowOnTimeline)
                    SheetAction(R.drawable.ic_delete, R.string.delete, onDelete)
                }
            }
        }
    }
}

/** The star that makes a card a favourite (F131). */
@Composable
private fun FavouriteButton(on: Boolean, onChange: (Boolean) -> Unit) {
    IconToggleButton(checked = on, onCheckedChange = onChange) {
        Icon(
            painter = painterResource(if (on) R.drawable.ic_star else R.drawable.ic_star_outline),
            contentDescription = stringResource(R.string.favourite),
            tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private const val GROW_MILLIS = 380
private const val SHRINK_MILLIS = 220

@Composable
private fun SheetAction(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp)) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.padding(end = 6.dp))
        Text(stringResource(label))
    }
}

/** When the card comes back and when it reminds, if it does. */
@Composable
private fun CardTiming(card: Card) {
    val today = LocalDate.now()
    card.nextReturn(today)?.let { next ->
        val text = listOfNotNull(next.start.label(), next.returnLabel(today)).joinToString(" · ")
        TimingLine(R.drawable.ic_repeat, stringResource(R.string.next_return, text))
    }
    card.reminder?.let { TimingLine(R.drawable.ic_bell, it.label()) }
}

@Composable
private fun TimingLine(@DrawableRes icon: Int, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 6.dp),
    ) {
        SmallIcon(icon, null)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The weather on the card's day. Tapping the chosen one again takes it off (F68). */
@Composable
private fun WeatherChoices(selected: CardWeather?, onSelect: (CardWeather?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = selected?.let { stringResource(R.string.weather_that_day) + ": " + stringResource(it.label) }
            ?: stringResource(R.string.weather_that_day),
        style = MaterialTheme.typography.labelLarge,
    )
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CardWeather.entries.forEach { weather ->
            val on = weather == selected
            val label = stringResource(weather.label)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (on) colors.primary else Color.Transparent)
                    .border(1.dp, if (on) colors.primary else colors.outline, CircleShape)
                    .toggleable(value = on, role = Role.Checkbox) { onSelect(if (on) null else weather) }
                    .semantics { contentDescription = label },
            ) {
                Icon(
                    painter = painterResource(weather.icon),
                    contentDescription = null,
                    tint = if (on) colors.onPrimary else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun PopupImportanceDots(importance: Int, accent: Color) {
    val description = stringResource(R.string.importance_level, importance, Card.MAX_IMPORTANCE)
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        for (level in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE) {
            val filled = level <= importance
            Box(
                Modifier
                    .size(if (filled) 10.dp else 7.dp)
                    .background(
                        color = if (filled) accent else accent.copy(alpha = 0.25f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

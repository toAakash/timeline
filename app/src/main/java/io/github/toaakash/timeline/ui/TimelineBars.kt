package io.github.toaakash.timeline.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.CardFilter
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.WeatherNow
import io.github.toaakash.timeline.timeline.ZoomView
import io.github.toaakash.timeline.timeline.periodAnchor
import io.github.toaakash.timeline.timeline.periodEnd
import java.time.LocalDate

/** The stretch of time that [view] has [date] in: a day, a week, a month, a year or ten years (F128). */
@Composable
private fun periodText(date: LocalDate, view: ZoomView): String {
    val start = periodAnchor(date, view)
    val end = periodEnd(date, view)
    return when (view) {
        ZoomView.Day -> start.formatted("dMMMyyyy")
        ZoomView.Week -> "${start.formatted("dMMM")} – ${end.formatted("dMMMyyyy")}"
        ZoomView.Month -> start.formatted("MMMyyyy")
        ZoomView.Year -> start.formatted("yyyy")
        ZoomView.MultiYear -> "${start.formatted("yyyy")} – ${end.formatted("yyyy")}"
    }
}

/**
 * The home, the period in the middle of the screen and its weather, such as "Germany, Dec 2026" over
 * "Winter, snow" (F61, F128). It is also how a screen reader learns about the weather, because the effects
 * themselves are silent (N22). A year or more has many seasons, so there it names the month too.
 */
@Composable
fun HomeWeatherBar(
    weather: WeatherNow,
    date: LocalDate,
    view: ZoomView,
    onOpenHomes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val home = weather.country?.let { countryName(it) }
    val label = weather.cardWeather?.let { stringResource(R.string.weather_from_card, stringResource(it.label)) }
        ?: weather.season?.let { season ->
            val month = weather.month?.takeIf { view == ZoomView.Year || view == ZoomView.MultiYear }
            val name = stringResource(season.label)
            if (month == null) name else "${date.withDayOfMonth(1).withMonth(month).formatted("MMM")}: $name"
        }
    val period = periodText(date, view)
    val icon = weather.cardWeather?.icon ?: weather.season?.icon
    GlassPill(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.open_homes), role = Role.Button, onClick = onOpenHomes)
                .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Icon(painterResource(R.drawable.ic_home), contentDescription = null, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (home == null) period else "$home  ·  $period",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                (label ?: if (home == null) stringResource(R.string.set_home) else null)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            icon?.let {
                Icon(
                    painter = painterResource(it),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** The five zoom views as buttons, so pinching is never the only way to zoom (F12, N12). */
@Composable
fun ZoomBar(selected: ZoomView, onSelect: (ZoomView) -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.zoom_level)
    GlassPill(modifier) {
        Row(Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = description }) {
            ZoomView.entries.forEach { view ->
                val on = view == selected
                val colors = MaterialTheme.colorScheme
                val text by animateColorAsState(if (on) colors.primary else colors.onSurface, label = "zoom")
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(view) })
                        .heightIn(min = 48.dp).padding(horizontal = 2.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(view.label),
                        color = text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private val ZoomView.label: Int
    get() = when (this) {
        ZoomView.Day -> R.string.precision_day
        ZoomView.Week -> R.string.precision_week
        ZoomView.Month -> R.string.precision_month
        ZoomView.Year -> R.string.precision_year
        ZoomView.MultiYear -> R.string.zoom_decade
    }

/** The app's four tabs with the add button in the middle. On the Journal tab it adds an entry. */
@Composable
fun BottomTabs(selected: HomeTab, onSelect: (HomeTab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    GlassPill(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().selectableGroup().padding(6.dp),
        ) {
            HomeTab.entries.forEachIndexed { index, tab ->
                if (index == HomeTab.entries.size / 2) {
                    FloatingActionButton(
                        onClick = onAdd,
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                    ) {
                        val label = if (selected == HomeTab.Journal) R.string.journal_new else R.string.add_card
                        Icon(painterResource(R.drawable.ic_add), stringResource(label))
                    }
                }
                val on = tab == selected
                val shape = RoundedCornerShape(20.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    modifier = Modifier.weight(1f).clip(shape)
                        .then(if (on) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(tab) })
                        .heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Icon(painterResource(tab.icon), contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(tab.title),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The round photo button that opens the background choice (F44). */
@Composable
fun PhotoButton(background: TimelineBackground, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.timeline_background)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        BackgroundPicture(
            background = background,
            dark = isDarkSurface,
            thumbnail = true,
            modifier = Modifier.size(36.dp).clip(CircleShape)
                .border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
        )
    }
}

/** "Now" takes the timeline back to today (F17). */
@Composable
fun NowButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassPill(modifier, solid = true) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp).padding(horizontal = 14.dp),
        ) {
            Icon(painterResource(R.drawable.ic_today), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.now), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Says why the weather stands still, and plays it with one tap (N18). */
@Composable
internal fun WeatherHeldBar(onPlay: () -> Unit, onTurnOff: () -> Unit, modifier: Modifier = Modifier) {
    StatusBar(
        icon = R.drawable.ic_weather_wind,
        text = stringResource(R.string.weather_held),
        onClick = onPlay,
        close = stringResource(R.string.weather_held_off),
        onClose = onTurnOff,
        modifier = modifier,
    )
}

/** Says that a filter is on, what it shows and how much, with a way to change it or turn it off (F92). */
@Composable
internal fun ActiveFilterBar(
    filter: CardFilter,
    people: List<Person>,
    count: Int,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StatusBar(
        icon = R.drawable.ic_filter,
        text = stringResource(R.string.filter_active, filter.summary(people), pluralText(R.plurals.card_count, count)),
        onClick = onEdit,
        close = stringResource(R.string.filter_clear),
        onClose = onClear,
        modifier = modifier,
    )
}

/** The two timelines being compared, each on its own side (F124). */
@Composable
internal fun CompareBar(left: String, right: String, onChange: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    StatusBar(
        icon = R.drawable.ic_compare,
        text = "$left  |  $right",
        onClick = onChange,
        close = stringResource(R.string.compare_stop),
        onClose = onStop,
        modifier = modifier,
    )
}

@Composable
private fun StatusBar(
    @DrawableRes icon: Int,
    text: String,
    onClick: () -> Unit,
    close: String,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    GlassPill(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = 48.dp).padding(start = 16.dp),
            ) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
                Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_close), close) }
        }
    }
}

/**
 * A pane of clear glass over the photo, or a tinted panel on the tabs without one (F54, F134). [solid] is
 * for a pane that cards can pass behind.
 */
@Composable
private fun GlassPill(modifier: Modifier = Modifier, solid: Boolean = false, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val light = !isDarkSurface
    val clear = LocalBackdrop.current != null
    val edge = LocalGlass.current.edge
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = colors.onSurface,
        border = if (clear) BorderStroke(1.dp, remember(light) { glassRim(light) }) else BorderStroke(1.dp, edge),
        modifier = modifier,
    ) {
        Box(
            propagateMinConstraints = true,
            modifier = Modifier.clearGlass(
                panel = LocalGlass.current.panel,
                texts = listOf(colors.onSurfaceVariant, colors.primary),
                solid = solid,
            ),
        ) { content() }
    }
}

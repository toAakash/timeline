package io.github.toaakash.timeline.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.WeatherNow
import io.github.toaakash.timeline.timeline.ZoomView

/**
 * The home and weather for the date on screen, such as "Germany, Winter, snow" (F61). It is also how
 * a screen reader learns about the weather, because the effects themselves are silent (N22).
 */
@Composable
fun HomeWeatherBar(weather: WeatherNow, onOpenHomes: () -> Unit, modifier: Modifier = Modifier) {
    val home = weather.country?.let { countryName(it) }
    val label = weather.cardWeather?.let { stringResource(R.string.weather_from_card, stringResource(it.label)) }
        ?: weather.season?.let { stringResource(it.label) }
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
            home?.let { Text(it, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
            Text(
                text = label ?: if (home == null) stringResource(R.string.set_home) else "",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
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

/** The app's two tabs with the add button between them. */
@Composable
fun BottomTabs(selected: HomeTab, onSelect: (HomeTab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    GlassPill(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().selectableGroup().padding(6.dp),
        ) {
            HomeTab.entries.forEachIndexed { index, tab ->
                if (index == 1) {
                    FloatingActionButton(
                        onClick = onAdd,
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                    ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_card)) }
                }
                val on = tab == selected
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.weight(1f).clip(CircleShape)
                        .then(if (on) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(tab) })
                        .heightIn(min = 52.dp).padding(horizontal = 10.dp),
                ) {
                    Icon(painterResource(tab.icon), contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(tab.title),
                        style = MaterialTheme.typography.labelLarge,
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
    GlassPill(modifier) {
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

/** A see-through panel in the photo's colour with a thin light edge (F54). */
@Composable
private fun GlassPill(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val glass = LocalGlass.current
    Surface(
        shape = CircleShape,
        color = glass.panel,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, glass.edge),
        modifier = modifier,
        content = content,
    )
}

package io.github.toaakash.timeline.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Timeline

/** The list of timelines the user can switch to (F39), with the light and dark mode setting. */
@Composable
fun SidePanel(
    drawerState: DrawerState,
    timelines: List<Timeline>,
    selectedId: String,
    onSelectTimeline: (String) -> Unit,
    onAddTimeline: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onEditBackground: () -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenHomes: () -> Unit,
    movingWeather: Boolean,
    onMovingWeatherChange: (Boolean) -> Unit,
    onCompare: () -> Unit,
    onOpenScreen: (Screen) -> Unit,
) {
    val isOpen = drawerState.targetValue == DrawerValue.Open
    ModalDrawerSheet(
        drawerState = drawerState,
        // Leaves part of the screen free, so that a tap beside the panel closes it.
        modifier = Modifier.padding(end = 56.dp),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Column(Modifier.slideIn(isOpen, order = 0)) {
                Heading(stringResource(R.string.side_panel_title))
                Column(Modifier.selectableGroup()) {
                    timelines.forEach { timeline ->
                        TimelineRow(
                            timeline = timeline,
                            selected = timeline.id == selectedId,
                            onClick = { onSelectTimeline(timeline.id) },
                        )
                    }
                }
                AddTimelineRow(onClick = onAddTimeline)
                ActionRow(R.drawable.ic_qr, stringResource(R.string.profile)) { onOpenScreen(Screen.Profile) }
                ActionRow(R.drawable.ic_compare, stringResource(R.string.compare), onCompare)
                ActionRow(R.drawable.ic_person, stringResource(R.string.people)) { onOpenScreen(Screen.People) }
                ActionRow(R.drawable.ic_share, stringResource(R.string.sharing)) { onOpenScreen(Screen.Sharing) }
                ActionRow(R.drawable.ic_review, stringResource(R.string.year_review)) { onOpenScreen(Screen.YearReview) }
                ActionRow(R.drawable.ic_delete, stringResource(R.string.trash)) { onOpenScreen(Screen.Trash) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 24.dp))
            Column(Modifier.slideIn(isOpen, order = 1)) {
                Heading(stringResource(R.string.backup_and_privacy))
                ActionRow(R.drawable.ic_export, stringResource(R.string.export), onExport)
                ActionRow(R.drawable.ic_import, stringResource(R.string.import_bundle), onImport)
                ActionRow(R.drawable.ic_backup, stringResource(R.string.auto_backup)) { onOpenScreen(Screen.AutoBackup) }
                ActionRow(R.drawable.ic_lock, stringResource(R.string.app_lock)) { onOpenScreen(Screen.AppLock) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 24.dp))
            Column(Modifier.slideIn(isOpen, order = 1)) {
                Heading(stringResource(R.string.appearance))
                ActionRow(R.drawable.ic_image, stringResource(R.string.timeline_background), onEditBackground)
                ActionRow(R.drawable.ic_home, stringResource(R.string.homes), onOpenHomes)
                MovingWeatherRow(movingWeather, onMovingWeatherChange)
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeModeRow(
                            mode = mode,
                            selected = mode == themeMode,
                            onClick = { onThemeModeChange(mode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .semantics { heading() },
    )
}

@Composable
private fun TimelineRow(timeline: Timeline, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Box(Modifier.padding(start = 12.dp)) { TimelineAvatar(timeline, 36.dp) }
        Column(Modifier.padding(start = 12.dp)) {
            Text(text = timeline.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = timeline.start.formatted("dMMMyyyy"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AddTimelineRow(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.add_timeline),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

@Composable
private fun ActionRow(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

@Composable
private fun ThemeModeRow(mode: ThemeMode, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = stringResource(mode.title), modifier = Modifier.padding(start = 16.dp))
    }
}

/** Turns moving weather off for anyone who wants a still background (N19). */
@Composable
private fun MovingWeatherRow(on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.moving_weather), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.moving_weather_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = null, modifier = Modifier.padding(start = 16.dp))
    }
}

/** Slides the panel's sections in one after another, by [order], as the panel opens. */
@Composable
private fun Modifier.slideIn(isOpen: Boolean, order: Int): Modifier {
    val shown by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = tween(
            durationMillis = 350,
            delayMillis = if (isOpen) 80 + 90 * order else 0,
        ),
        label = "section",
    )
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1 else -1
    return graphicsLayer {
        alpha = shown
        translationX = direction * (1f - shown) * 32.dp.toPx()
    }
}

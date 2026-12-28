package io.github.toaakash.timeline.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R

/** A placeholder for the list of timelines (F39), and the light and dark mode setting. */
@Composable
fun SidePanel(
    drawerState: DrawerState,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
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
                Text(
                    text = stringResource(R.string.side_panel_placeholder),
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 24.dp))
            Column(Modifier.slideIn(isOpen, order = 1)) {
                Heading(stringResource(R.string.appearance))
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

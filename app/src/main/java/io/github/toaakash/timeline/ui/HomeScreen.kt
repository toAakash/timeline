package io.github.toaakash.timeline.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.TimelineView
import io.github.toaakash.timeline.timeline.rememberToday
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(themeMode: ThemeMode, onThemeModeChange: (ThemeMode) -> Unit) {
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.Start) }
    var introPlayed by rememberSaveable { mutableStateOf(false) }
    val today by rememberToday()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        // Closed, the panel opens from its button only, so that edge swipes stay
        // free for moving around the timeline.
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            SidePanel(
                drawerState = drawerState,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
            )
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_menu),
                                contentDescription = stringResource(R.string.open_side_panel),
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            Column(Modifier.padding(innerPadding)) {
                PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                    HomeTab.entries.forEach { tab ->
                        Tab(
                            selected = tab == selectedTab,
                            onClick = { selectedTab = tab },
                            text = { Text(stringResource(tab.title)) },
                        )
                    }
                }
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val direction =
                            if (targetState > initialState) SlideDirection.Start else SlideDirection.End
                        slideIntoContainer(direction, tween(350)) + fadeIn(tween(350)) togetherWith
                            slideOutOfContainer(direction, tween(350)) + fadeOut(tween(200))
                    },
                    label = "tab",
                ) { tab ->
                    when (tab) {
                        HomeTab.ZoomableTimeline -> TimelineView(
                            today = today,
                            playIntro = !introPlayed,
                            onIntroPlayed = { introPlayed = true },
                        )
                        HomeTab.Memories -> MemoriesPlaceholder()
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoriesPlaceholder() {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = stringResource(R.string.memories_placeholder), textAlign = TextAlign.Center)
    }
}

@Preview(name = "Light")
@Composable
private fun LightPreview() {
    TimelineTheme(dark = false) { HomeScreen(ThemeMode.Light, onThemeModeChange = {}) }
}

@Preview(name = "Dark")
@Composable
private fun DarkPreview() {
    TimelineTheme(dark = true) { HomeScreen(ThemeMode.Dark, onThemeModeChange = {}) }
}

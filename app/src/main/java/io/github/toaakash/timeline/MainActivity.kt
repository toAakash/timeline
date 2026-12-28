package io.github.toaakash.timeline

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.toaakash.timeline.data.ImageStore
import io.github.toaakash.timeline.ui.BackgroundSettings
import io.github.toaakash.timeline.ui.BackgroundStore
import io.github.toaakash.timeline.ui.HomeScreen
import io.github.toaakash.timeline.ui.TimelineBackground
import io.github.toaakash.timeline.ui.ThemeModeStore
import io.github.toaakash.timeline.ui.TimelineTheme
import io.github.toaakash.timeline.ui.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val themeModeStore = ThemeModeStore(this)
        val backgroundStore = BackgroundStore(this)
        val imageStore = ImageStore(this)
        setContent {
            var themeMode by remember { mutableStateOf(themeModeStore.load()) }
            var backgroundSettings by remember { mutableStateOf(backgroundStore.load()) }
            fun updateBackground(settings: BackgroundSettings) {
                backgroundSettings = settings
                backgroundStore.save(settings)
            }
            val viewModel: TimelineViewModel = viewModel(factory = TimelineViewModel.factory(applicationContext))
            val timelines by viewModel.timelines.collectAsStateWithLifecycle()
            val selected by viewModel.selected.collectAsStateWithLifecycle()
            val cards by viewModel.cards.collectAsStateWithLifecycle()

            val dark = themeMode.isDark()
            LaunchedEffect(dark) { matchSystemBars(dark) }
            TimelineTheme(dark) {
                val current = selected
                if (current != null) {
                    HomeScreen(
                        timelines = timelines,
                        selected = current,
                        cards = cards,
                        onSelectTimeline = viewModel::selectTimeline,
                        onAddTimeline = { name, start -> viewModel.addTimeline(name, start) },
                        onAddCard = { card -> viewModel.addCard(card) },
                        onUpdateCard = { card -> viewModel.updateCard(card) },
                        onExport = viewModel::buildBundle,
                        onImport = { file, conflict -> viewModel.applyImport(file, conflict) },
                        themeMode = themeMode,
                        onThemeModeChange = {
                            themeMode = it
                            themeModeStore.save(it)
                        },
                        backgroundSettings = backgroundSettings,
                        onBackgroundSelect = { updateBackground(backgroundSettings.copy(active = it)) },
                        onBackgroundUploaded = { file ->
                            backgroundSettings.customFile?.let(imageStore::delete)
                            updateBackground(BackgroundSettings(TimelineBackground.Custom(file), file))
                        },
                    )
                }
            }
        }
    }

    /** Keeps the status and navigation bar icons readable when the app overrides the phone's mode. */
    private fun matchSystemBars(dark: Boolean) = enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
        navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
    )

    private companion object {
        /** Shown behind the navigation buttons on versions that need it. */
        val LIGHT_SCRIM = Color.argb(0xe6, 0xff, 0xff, 0xff)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}

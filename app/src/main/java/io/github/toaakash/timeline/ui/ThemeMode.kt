package io.github.toaakash.timeline.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.core.content.edit
import io.github.toaakash.timeline.R

/** The user's choice between light and dark mode. */
enum class ThemeMode(@param:StringRes val title: Int) {
    System(R.string.theme_system),
    Light(R.string.theme_light),
    Dark(R.string.theme_dark),
}

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/** Keeps the chosen [ThemeMode] between launches. */
class ThemeModeStore(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): ThemeMode {
        val saved = preferences.getString(KEY, null)
        return ThemeMode.entries.find { it.name == saved } ?: ThemeMode.System
    }

    fun save(mode: ThemeMode) = preferences.edit { putString(KEY, mode.name) }

    private companion object {
        const val KEY = "theme_mode"
    }
}

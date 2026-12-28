package io.github.toaakash.timeline.ui

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.edit
import io.github.toaakash.timeline.R

/**
 * The pictures that ship inside the app. To add one, put an image in `res/drawable-nodpi/` (or a
 * vector in `res/drawable/`) named `bg_<name>`, ideally with a small `bg_<name>_thumb` copy for the
 * picker, add a label in strings.xml and list it here.
 */
enum class PresetBackground(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val drawable: Int,
    // A small copy for the picker, so choosing a background doesn't decode every full-size picture.
    @param:DrawableRes val thumb: Int = drawable,
) {
    Photo1("photo1", R.string.bg_photo_1, R.drawable.bg_photo_1, R.drawable.bg_photo_1_thumb),
    Photo2("photo2", R.string.bg_photo_2, R.drawable.bg_photo_2, R.drawable.bg_photo_2_thumb),
    Photo3("photo3", R.string.bg_photo_3, R.drawable.bg_photo_3, R.drawable.bg_photo_3_thumb),
    Photo4("photo4", R.string.bg_photo_4, R.drawable.bg_photo_4, R.drawable.bg_photo_4_thumb),
    Photo5("photo5", R.string.bg_photo_5, R.drawable.bg_photo_5, R.drawable.bg_photo_5_thumb),
    Sunset("sunset", R.string.bg_sunset, R.drawable.bg_sunset),
    Night("night", R.string.bg_night, R.drawable.bg_night),
    Forest("forest", R.string.bg_forest, R.drawable.bg_forest),
    Ocean("ocean", R.string.bg_ocean, R.drawable.bg_ocean),
}

/** What is drawn behind the timeline: the built-in sky and ground, a bundled picture, or the user's own photo. */
sealed interface TimelineBackground {
    data object Default : TimelineBackground
    data class Preset(val preset: PresetBackground) : TimelineBackground
    data class Custom(val file: String) : TimelineBackground
}

/** The active background, plus the user's uploaded photo (kept even while another background is active). */
data class BackgroundSettings(
    val active: TimelineBackground = TimelineBackground.Default,
    val customFile: String? = null,
)

internal fun TimelineBackground.encode(): String = when (this) {
    TimelineBackground.Default -> "default"
    is TimelineBackground.Preset -> "preset:${preset.id}"
    is TimelineBackground.Custom -> "custom:$file"
}

internal fun parseBackground(text: String?): TimelineBackground = when {
    text == null -> TimelineBackground.Default
    text.startsWith("preset:") ->
        PresetBackground.entries.firstOrNull { it.id == text.removePrefix("preset:") }
            ?.let { TimelineBackground.Preset(it) } ?: TimelineBackground.Default
    text.startsWith("custom:") ->
        text.removePrefix("custom:").takeIf { it.isNotBlank() }
            ?.let { TimelineBackground.Custom(it) } ?: TimelineBackground.Default
    else -> TimelineBackground.Default
}

/** Keeps the [BackgroundSettings] between launches. */
class BackgroundStore(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): BackgroundSettings = BackgroundSettings(
        active = parseBackground(preferences.getString(KEY_ACTIVE, null)),
        customFile = preferences.getString(KEY_CUSTOM, null),
    )

    fun save(settings: BackgroundSettings) = preferences.edit {
        putString(KEY_ACTIVE, settings.active.encode())
        if (settings.customFile == null) remove(KEY_CUSTOM) else putString(KEY_CUSTOM, settings.customFile)
    }

    private companion object {
        const val KEY_ACTIVE = "background"
        const val KEY_CUSTOM = "background_custom"
    }
}

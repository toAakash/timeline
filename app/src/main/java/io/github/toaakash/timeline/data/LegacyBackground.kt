package io.github.toaakash.timeline.data

import android.content.Context
import androidx.core.content.edit
import io.github.toaakash.timeline.timeline.TimelineBackground
import io.github.toaakash.timeline.timeline.parseBackground

/**
 * The one background that versions before 1.0.2 kept for the whole app. It is read once after the
 * update and handed to the timelines (F53), then cleared.
 */
class LegacyBackground(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The background that was in use, or null if there is nothing left to carry over. */
    fun active(): TimelineBackground? =
        preferences.getString(KEY_ACTIVE, null)?.let(::parseBackground)

    /** The file name of the uploaded photo, which was kept even while another background was in use. */
    fun uploadedPhoto(): String? = preferences.getString(KEY_CUSTOM, null)

    fun clear() = preferences.edit {
        remove(KEY_ACTIVE)
        remove(KEY_CUSTOM)
    }

    private companion object {
        const val KEY_ACTIVE = "background"
        const val KEY_CUSTOM = "background_custom"
    }
}

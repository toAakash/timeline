package io.github.toaakash.timeline.data

import android.content.Context
import androidx.core.content.edit

/** Remembers which built-in timelines and cards were added, so that what the user deletes doesn't come back. */
class BuiltInStore(context: Context) {
    private val prefs = context.getSharedPreferences("built_in", Context.MODE_PRIVATE)

    fun load(): Set<String> = prefs.getStringSet(KEY, null).orEmpty().toSet()

    fun save(ids: Set<String>) = prefs.edit { putStringSet(KEY, ids) }

    private companion object {
        const val KEY = "added"
    }
}

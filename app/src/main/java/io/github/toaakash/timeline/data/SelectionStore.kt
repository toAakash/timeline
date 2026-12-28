package io.github.toaakash.timeline.data

import android.content.Context
import androidx.core.content.edit

/** Remembers which timeline the user last had open, so the app reopens to it. */
class SelectionStore(context: Context) {
    private val prefs = context.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)

    fun load(): String? = prefs.getString(KEY, null)

    fun save(id: String) = prefs.edit { putString(KEY, id) }

    private companion object {
        const val KEY = "selected_id"
    }
}

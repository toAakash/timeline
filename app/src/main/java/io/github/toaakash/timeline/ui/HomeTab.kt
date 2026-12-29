package io.github.toaakash.timeline.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.toaakash.timeline.R

/** The destinations on the start screen's bottom navigation bar, in display order (F40). */
enum class HomeTab(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    ZoomableTimeline(R.string.tab_zoomable_timeline, R.drawable.ic_timeline),
    Journal(R.string.tab_journal, R.drawable.ic_journal),
    Search(R.string.tab_search, R.drawable.ic_search),
    Memories(R.string.tab_memories, R.drawable.ic_memories),
    ;

    companion object {
        /** The tab shown when the app opens. */
        val Start = ZoomableTimeline
    }
}

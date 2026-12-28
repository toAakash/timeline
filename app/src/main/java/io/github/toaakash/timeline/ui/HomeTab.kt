package io.github.toaakash.timeline.ui

import androidx.annotation.StringRes
import io.github.toaakash.timeline.R

/** The tabs on the start screen, in display order (F40). */
enum class HomeTab(
    @param:StringRes val title: Int,
    @param:StringRes val placeholder: Int,
) {
    ZoomableTimeline(R.string.tab_zoomable_timeline, R.string.timeline_placeholder),
    Memories(R.string.tab_memories, R.string.memories_placeholder),
    ;

    companion object {
        /** The tab shown when the app opens. */
        val Start = ZoomableTimeline
    }
}

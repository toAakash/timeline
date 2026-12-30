package io.github.toaakash.timeline.timeline

import java.time.LocalDate

/**
 * A named timeline the user can switch to (F18): Personal, Work, Travel, or the built-in India
 * one. [start] is its birth or initiated date, used as its origin on the axis. [position] gives
 * the user's chosen order in the side panel. [backgroundMode] and [background] choose the photo
 * behind it; photos for date ranges are stored separately (F44–F47). Its cards are stored separately and loaded on demand.
 */
data class Timeline(
    val id: String,
    val name: String,
    val start: LocalDate,
    val position: Int = 0,
    val backgroundMode: BackgroundMode = BackgroundMode.OnePhoto,
    val background: TimelineBackground = TimelineBackground.Default,
    // What the timeline is about, and its ID, which never changes (F139, F140).
    val kind: ProfileKind = ProfileKind.Person,
    val profileId: String = "",
    val about: String? = null,
    val photo: String? = null,
)

package io.github.toaakash.timeline.timeline

import java.time.LocalDate

/**
 * A named timeline the user can switch to (F18): Personal, Work, Travel, or the built-in India
 * one. [start] is its birth or initiated date, used as its origin on the axis. [position] gives
 * the user's chosen order in the side panel. Its cards are stored separately and loaded on demand.
 */
data class Timeline(
    val id: String,
    val name: String,
    val start: LocalDate,
    val position: Int = 0,
)

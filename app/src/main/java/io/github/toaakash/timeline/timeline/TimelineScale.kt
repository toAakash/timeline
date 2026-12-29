package io.github.toaakash.timeline.timeline

/**
 * How the zoom views map to a scale. Every size is in dp, so a view covers the same stretch of time
 * on every screen, whatever its pixel density.
 */
object TimelineScale {
    /** The closest that two ticks may sit. */
    const val MIN_TICK_SPACING_DP = 60f

    private const val MAX_DP_PER_DAY = 160f
    private const val MIN_PIXELS_PER_DAY = 0.012f

    private fun dpPerDay(view: ZoomView): Float = when (view) {
        ZoomView.Day -> 84f
        ZoomView.Week -> 10f
        ZoomView.Month -> 2.4f
        ZoomView.Year -> 0.215f
        ZoomView.MultiYear -> 0.043f
    }

    /** The scale that the zoom bar moves to for [view]. */
    fun pixelsPerDay(view: ZoomView, density: Float): Float = dpPerDay(view) * density

    /** The view that is showing at [pixelsPerDay]. */
    fun viewAt(pixelsPerDay: Float, density: Float): ZoomView =
        zoomViewFor(chooseTickUnit(pixelsPerDay, MIN_TICK_SPACING_DP * density))

    fun clamp(pixelsPerDay: Float, density: Float): Float =
        pixelsPerDay.coerceIn(MIN_PIXELS_PER_DAY, MAX_DP_PER_DAY * density)
}

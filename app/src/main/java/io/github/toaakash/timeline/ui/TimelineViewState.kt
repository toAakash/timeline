package io.github.toaakash.timeline.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.toaakash.timeline.timeline.TimelineScale
import io.github.toaakash.timeline.timeline.ZoomView
import java.time.LocalDate
import kotlin.math.exp
import kotlin.math.ln
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Where the timeline is and how far it is zoomed. The photo, the weather and the zoom bar all follow it. */
@Stable
class TimelineViewState(today: LocalDate, private val density: Float, private val scope: CoroutineScope) {
    /** Zero until the timeline has been measured. */
    var pixelsPerDay by mutableFloatStateOf(0f)
        private set
    var centerEpochDay by mutableDoubleStateOf(today.toEpochDay().toDouble())
        private set

    /** Whether the first view of this timeline has been fitted to its cards. */
    var fitted by mutableStateOf(false)

    private var movement: Job? = null

    val zoomView: ZoomView by derivedStateOf {
        if (pixelsPerDay > 0f) TimelineScale.viewAt(pixelsPerDay, density) else ZoomView.MultiYear
    }

    /** The date in the middle of the screen. */
    val centerDate: LocalDate by derivedStateOf { LocalDate.ofEpochDay(Math.round(centerEpochDay)) }

    /** Goes straight to a place, stopping any movement that is under way. */
    fun jumpTo(center: Double, scale: Float) {
        movement?.cancel()
        centerEpochDay = center
        pixelsPerDay = TimelineScale.clamp(scale, density)
    }

    /** Glides to a place. It is instant when the phone's animations are off. */
    fun glideTo(center: Double, scale: Float) {
        movement?.cancel()
        if (pixelsPerDay <= 0f) return jumpTo(center, scale)
        val fromCenter = centerEpochDay
        val fromScale = ln(pixelsPerDay)
        val toScale = ln(TimelineScale.clamp(scale, density))
        movement = scope.launch {
            animate(0f, 1f, animationSpec = tween(GLIDE_MILLIS, easing = FastOutSlowInEasing)) { progress, _ ->
                centerEpochDay = fromCenter + (center - fromCenter) * progress
                pixelsPerDay = exp(fromScale + (toScale - fromScale) * progress)
            }
        }
    }

    fun zoomTo(view: ZoomView) = glideTo(centerEpochDay, TimelineScale.pixelsPerDay(view, density))

    private companion object {
        const val GLIDE_MILLIS = 550
    }
}

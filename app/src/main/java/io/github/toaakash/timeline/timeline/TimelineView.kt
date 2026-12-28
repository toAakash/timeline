package io.github.toaakash.timeline.timeline

import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import io.github.toaakash.timeline.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val MinHeight = 480.dp
private val LineX = 96.dp
private val EndInset = 48.dp
private val LabelGap = 24.dp

/** The part of the opening animation in which the line grows. Labels finish after it. */
private const val LineShare = 0.85f

/**
 * The last three months as a vertical line, from three months ago at the bottom to today
 * at the top.
 *
 * @param playIntro whether to draw the line from the bottom up when it first appears.
 */
@Composable
fun TimelineView(
    today: LocalDate,
    playIntro: Boolean,
    onIntroPlayed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val period = remember(today) { RecentPeriod(today) }
    val intro = remember { Animatable(if (playIntro) 0f else 1f) }
    LaunchedEffect(Unit) {
        intro.animateTo(1f, tween(durationMillis = 1600, easing = FastOutSlowInEasing))
        onIntroPlayed()
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // The whole period fits the screen, except on very short ones, which scroll.
        val height = maxHeight.coerceAtLeast(MinHeight)
        TimelineLine(
            period = period,
            intro = { intro.value },
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .height(height),
        )
    }
}

@Composable
private fun TimelineLine(period: RecentPeriod, intro: () -> Float, modifier: Modifier) {
    val pulse by rememberInfiniteTransition(label = "today").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearOutSlowInEasing)),
        label = "pulse",
    )
    val lineColor = MaterialTheme.colorScheme.primary
    val tickColor = MaterialTheme.colorScheme.outline
    val backgroundColor = MaterialTheme.colorScheme.background

    // In order of priority: a label that would overlap an earlier one is left out.
    val rightDates = listOf(period.today, period.start) + period.weekStarts.asReversed()
    val leftDates = period.monthStarts.asReversed()

    Layout(
        contents = listOf(
            { rightDates.forEach { RightLabel(period, it, intro) } },
            { leftDates.forEach { MonthLabel(period, it, intro) } },
        ),
        modifier = modifier.drawBehind {
            val rtl = layoutDirection == LayoutDirection.Rtl
            val x = if (rtl) size.width - LineX.toPx() else LineX.toPx()
            val outward = if (rtl) -1 else 1
            val progress = intro()

            fun y(position: Float) = lineY(position, size.height, EndInset.toPx())
            fun shown(date: LocalDate) = reveal(period.position(date), progress)

            val lineTop = y((progress / LineShare).coerceAtMost(1f))
            for (day in 0..period.days) {
                val date = period.start.plusDays(day.toLong())
                val isWeekStart = date in period.weekStarts
                val length = (if (isWeekStart) 14.dp else 7.dp).toPx() * shown(date)
                val tickY = y(period.position(date))
                drawLine(
                    color = tickColor.copy(alpha = if (isWeekStart) 1f else 0.45f),
                    start = Offset(x, tickY),
                    end = Offset(x + outward * length, tickY),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor, lineColor.copy(alpha = 0.35f)),
                    startY = y(1f),
                    endY = y(0f),
                ),
                start = Offset(x, y(0f)),
                end = Offset(x, lineTop),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            for (date in period.monthStarts + period.start) {
                val center = Offset(x, y(period.position(date)))
                drawCircle(lineColor, 7.dp.toPx() * shown(date), center)
                drawCircle(backgroundColor, 4.dp.toPx() * shown(date), center)
            }
            val todayShown = shown(period.today)
            val todayCenter = Offset(x, y(1f))
            drawCircle(
                color = lineColor.copy(alpha = 0.4f * (1f - pulse) * todayShown),
                radius = (10.dp.toPx() + 18.dp.toPx() * pulse) * todayShown,
                center = todayCenter,
            )
            drawCircle(lineColor, 10.dp.toPx() * todayShown, todayCenter)
        },
    ) { (rightLabels, leftLabels), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val lineX = LineX.roundToPx()
        val gap = LabelGap.roundToPx()
        val leftGap = LabelGap.roundToPx() * 2 / 3
        val right = rightLabels.map {
            it.measure(Constraints(maxWidth = (width - lineX - gap * 2).coerceAtLeast(0)))
        }
        val left = leftLabels.map { it.measure(Constraints(maxWidth = lineX - leftGap)) }

        layout(width, height) {
            fun placeColumn(labels: List<Placeable>, dates: List<LocalDate>, x: (Placeable) -> Int) {
                val taken = mutableListOf<IntRange>()
                labels.forEachIndexed { index, label ->
                    val center = lineY(period.position(dates[index]), height.toFloat(), EndInset.toPx())
                    val top = (center - label.height / 2f).roundToInt()
                        .coerceIn(0, (height - label.height).coerceAtLeast(0))
                    val span = top..top + label.height
                    if (taken.none { it.first <= span.last && span.first <= it.last }) {
                        taken += span
                        label.placeRelative(x(label), top)
                    }
                }
            }
            placeColumn(right, rightDates) { lineX + gap }
            placeColumn(left, leftDates) { lineX - leftGap - it.width }
        }
    }
}

@Composable
private fun RightLabel(period: RecentPeriod, date: LocalDate, intro: () -> Float) {
    val modifier = Modifier.revealed(period.position(date), intro)
    when (date) {
        period.today -> Column(modifier.semantics(mergeDescendants = true) { heading() }) {
            Text(
                text = stringResource(R.string.today),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = date.format("EEEEdMMMMyyyy"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        period.start -> Column(modifier.semantics(mergeDescendants = true) {}) {
            Text(
                text = date.format("dMMMMyyyy"),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.three_months_ago),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        else -> Text(
            text = date.format("dMMM"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    }
}

@Composable
private fun MonthLabel(period: RecentPeriod, date: LocalDate, intro: () -> Float) {
    Text(
        text = date.format(if (date.monthValue == 1) "MMMyyyy" else "MMM"),
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.End,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.revealed(period.position(date), intro),
    )
}

/** Fades and slides a label in when the growing line reaches its [position]. */
private fun Modifier.revealed(position: Float, intro: () -> Float) = graphicsLayer {
    val shown = reveal(position, intro())
    alpha = shown
    compositingStrategy = CompositingStrategy.ModulateAlpha
    translationY = (1f - shown) * 12.dp.toPx()
}

/** How much of the mark at [position] is visible, from 0 to 1, at this point in the intro. */
private fun reveal(position: Float, intro: Float): Float =
    ((intro - position * LineShare) / (1f - LineShare)).coerceIn(0f, 1f)

private fun lineY(position: Float, height: Float, inset: Float): Float =
    height - inset - position * (height - inset * 2)

/** Formats the date in the user's language, with the parts named in [skeleton]. */
@Composable
private fun LocalDate.format(skeleton: String): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale, skeleton) {
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }
    return format(formatter)
}

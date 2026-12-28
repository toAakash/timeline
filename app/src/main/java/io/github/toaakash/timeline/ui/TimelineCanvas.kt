package io.github.toaakash.timeline.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.TickUnit
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.buildAxisLayout
import io.github.toaakash.timeline.timeline.chooseTickUnit
import io.github.toaakash.timeline.timeline.placeCards
import io.github.toaakash.timeline.timeline.tickDates
import io.github.toaakash.timeline.timeline.zoomViewFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val MIN_PIXELS_PER_DAY = 0.012f
private const val MAX_PIXELS_PER_DAY = 80f
private const val ZOOM_STEP = 3f

/**
 * The selected timeline as an infinite, zoomable vertical axis (F12, F17). Time runs downward, so
 * the past is above and the future below. Calendar ticks adapt to the zoom, and cards shrink with
 * it (F13): full cards give way to title-only cards, then dots, then "+N" counts (F14) that zoom
 * in when tapped. Dragging pans, pinching zooms, and the side buttons zoom and jump to today.
 */
@Composable
fun TimelineCanvas(
    timeline: Timeline,
    cards: List<Card>,
    today: LocalDate,
    onAddAt: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val density = LocalDensity.current
        val height = with(density) { maxHeight.toPx() }
        val width = with(density) { maxWidth.toPx() }
        val colors = MaterialTheme.colorScheme
        val dark = colors.background.luminance() < 0.5f
        val todayLabel = stringResource(R.string.today)
        val locale = LocalConfiguration.current.locales[0]
        val measurer = rememberTextMeasurer()

        var pixelsPerDay by remember(timeline.id) { mutableFloatStateOf(0f) }
        var centerEpochDay by remember(timeline.id) { mutableDoubleStateOf(today.toEpochDay().toDouble()) }
        var expandedId by remember(timeline.id) { mutableStateOf<Long?>(null) }
        var fitted by remember(timeline.id) { mutableStateOf(false) }

        // Choose a sensible first view once the size (and cards) are known: fit the whole span.
        LaunchedEffect(timeline.id, height, cards.isNotEmpty()) {
            if (height > 0f && !fitted) {
                val days = buildList {
                    add(timeline.start); add(today)
                    cards.forEach { add(it.start.spanStart); it.end?.let { end -> add(end.spanEnd) } }
                }.map { it.toEpochDay() }
                val span = max(1L, days.max() - days.min())
                pixelsPerDay = (height * 0.8f / span).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                centerEpochDay = (days.min() + days.max()) / 2.0
                if (cards.isNotEmpty()) fitted = true
            }
        }

        if (pixelsPerDay > 0f && height > 0f) {
            val centerX = width / 2f
            val cardHeightPx = with(density) { 86.dp.toPx() }
            val gapPx = with(density) { 12.dp.toPx() }
            val axisGapPx = with(density) { 30.dp.toPx() }
            val edgePadPx = with(density) { 12.dp.toPx() }
            val cardWidthPx = (centerX - axisGapPx - edgePadPx)
                .coerceIn(with(density) { 120.dp.toPx() }, with(density) { 260.dp.toPx() })
            val minTickSpacingPx = with(density) { 60.dp.toPx() }
            val hitSlopPx = with(density) { 22.dp.toPx() }
            val onAxisSlopPx = with(density) { 110.dp.toPx() }

            fun yOf(day: Long): Float = height / 2f + ((day - centerEpochDay) * pixelsPerDay).toFloat()
            fun yOfDate(date: LocalDate): Float = yOf(date.toEpochDay())
            fun dateAt(y: Float): LocalDate =
                LocalDate.ofEpochDay((centerEpochDay + (y - height / 2f) / pixelsPerDay).roundToLong())
            fun visible(y: Float) = y >= -cardHeightPx && y <= height + cardHeightPx

            val tickUnit = chooseTickUnit(pixelsPerDay, minTickSpacingPx)
            val view = zoomViewFor(tickUnit)
            val layout = remember(cards, view) { buildAxisLayout(cards, view) }
            val compactById = remember(layout) { layout.sideCards.associate { it.card.id to it.compact } }

            val placements = placeCards(
                cards = layout.sideCards.map { it.card },
                yOf = ::yOfDate,
                viewportHeight = height,
                cardHeight = cardHeightPx,
                gap = gapPx,
            )

            val ticks = remember(tickUnit, centerEpochDay, pixelsPerDay, height, locale) {
                val formatter = formatterFor(tickUnit, locale)
                val top = dateAt(-cardHeightPx)
                val bottom = dateAt(height + cardHeightPx)
                tickDates(tickUnit, top, bottom).map { it to it.format(formatter) }
            }

            val latestPlacements by rememberUpdatedState(placements)
            val latestLayout by rememberUpdatedState(layout)

            fun zoomInAround(date: LocalDate) {
                centerEpochDay = date.toEpochDay().toDouble()
                pixelsPerDay = (pixelsPerDay * ZOOM_STEP).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
            }

            Canvas(
                Modifier
                    .matchParentSize()
                    .pointerInput(timeline.id, width, height) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val focusY = centroid.y - height / 2f
                            val dateAtFocus = centerEpochDay + focusY / pixelsPerDay
                            val newPpd = (pixelsPerDay * zoom).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                            centerEpochDay = dateAtFocus - focusY / newPpd - pan.y / newPpd
                            pixelsPerDay = newPpd
                        }
                    }
                    .pointerInput(timeline.id, width, height) {
                        detectTapGestures { pos ->
                            if (abs(pos.x - centerX) >= onAxisSlopPx) {
                                expandedId = null
                                return@detectTapGestures
                            }
                            val card = latestPlacements.minByOrNull { abs(it.axisY - pos.y) }
                            if (card != null && abs(card.axisY - pos.y) < hitSlopPx) {
                                expandedId = if (expandedId == card.card.id) null else card.card.id
                                return@detectTapGestures
                            }
                            // A dot or a "+N" count under the finger zooms in to reveal it (F14).
                            val zoomTargets = latestLayout.dots.map { yOfDate(it.anchorDate) } +
                                latestLayout.counts.map { yOfDate(periodDate(it.anchor)) }
                            val near = zoomTargets.minByOrNull { abs(it - pos.y) }
                            if (near != null && abs(near - pos.y) < hitSlopPx) {
                                zoomInAround(dateAt(pos.y))
                            } else {
                                onAddAt(dateAt(pos.y))
                            }
                        }
                    },
            ) {
                drawAxis(centerX, height, colors.outlineVariant)
                ticks.forEach { (date, label) ->
                    drawTick(centerX, yOfDate(date), tickUnit, label, measurer, colors)
                }

                // Range bars for any shown range card (side card or dot).
                (layout.sideCards.map { it.card } + layout.dots).forEach { card ->
                    val end = card.end
                    if (card.isRange && end != null) {
                        val top = yOfDate(card.start.spanStart)
                        val bottom = yOfDate(end.spanEnd)
                        if (visible(top) || visible(bottom)) {
                            drawRangeBar(centerX, top, bottom, card.color.accent(dark, colors.primary))
                        }
                    }
                }

                placements.forEach { placed ->
                    val accent = placed.card.color.accent(dark, colors.primary)
                    val innerX = if (placed.onRight) centerX + axisGapPx else centerX - axisGapPx
                    drawConnector(Offset(centerX, placed.axisY), Offset(innerX, placed.cardCenterY), accent)
                    drawDot(Offset(centerX, placed.axisY), accent, colors.background)
                }

                layout.dots.forEach { card ->
                    val y = yOfDate(card.anchorDate)
                    if (visible(y)) drawDot(Offset(centerX, y), card.color.accent(dark, colors.primary), colors.background)
                }

                layout.counts.forEach { group ->
                    val y = yOfDate(periodDate(group.anchor))
                    if (visible(y)) drawCount(centerX, y, "+${group.count}", measurer, colors)
                }

                drawStart(Offset(centerX, yOfDate(timeline.start)), colors.outline, colors.background)
                drawToday(centerX, width, yOfDate(today), todayLabel, measurer, colors)
            }

            val cardWidthDp = with(density) { cardWidthPx.toDp() }
            placements.forEach { placed ->
                val left = if (placed.onRight) centerX + axisGapPx else centerX - axisGapPx - cardWidthPx
                val top = placed.cardCenterY - cardHeightPx / 2f
                CardView(
                    card = placed.card,
                    onRight = placed.onRight,
                    expanded = expandedId == placed.card.id,
                    onToggle = { expandedId = if (expandedId == placed.card.id) null else placed.card.id },
                    onAddHere = { onAddAt(placed.card.anchorDate) },
                    compact = compactById[placed.card.id] == true,
                    modifier = Modifier
                        .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                        .width(cardWidthDp),
                )
            }

            ZoomControls(
                onZoomIn = {
                    pixelsPerDay = (pixelsPerDay * ZOOM_STEP).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                },
                onZoomOut = {
                    pixelsPerDay = (pixelsPerDay / ZOOM_STEP).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                },
                onToday = { centerEpochDay = today.toEpochDay().toDouble() },
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
            )
        }
    }
}

@Composable
private fun ZoomControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallFloatingActionButton(onClick = onZoomIn) {
            Icon(painterResource(R.drawable.ic_zoom_in), contentDescription = stringResource(R.string.zoom_in))
        }
        SmallFloatingActionButton(onClick = onZoomOut) {
            Icon(painterResource(R.drawable.ic_zoom_out), contentDescription = stringResource(R.string.zoom_out))
        }
        SmallFloatingActionButton(onClick = onToday) {
            Icon(painterResource(R.drawable.ic_today), contentDescription = stringResource(R.string.go_to_today))
        }
    }
}

private fun periodDate(anchor: LocalDate): LocalDate = anchor

private fun DrawScope.drawAxis(centerX: Float, height: Float, color: Color) {
    drawLine(color, Offset(centerX, 0f), Offset(centerX, height), strokeWidth = 2.dp.toPx())
}

private fun DrawScope.drawTick(
    centerX: Float,
    y: Float,
    unit: TickUnit,
    label: String,
    measurer: androidx.compose.ui.text.TextMeasurer,
    colors: androidx.compose.material3.ColorScheme,
) {
    val half = when (unit) {
        TickUnit.Decade, TickUnit.Century -> 16.dp.toPx()
        TickUnit.Year -> 12.dp.toPx()
        TickUnit.Month -> 9.dp.toPx()
        else -> 6.dp.toPx()
    }
    drawLine(colors.outline, Offset(centerX - half, y), Offset(centerX + half, y), 1.dp.toPx())
    val lay = measurer.measure(label, TextStyle(fontSize = 11.sp, color = colors.onSurfaceVariant))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 5.dp.toPx()
    drawRoundRect(
        color = colors.background,
        topLeft = Offset(centerX - w / 2f - padX, y - h / 2f),
        size = Size(w + padX * 2, h),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2f),
    )
    drawText(lay, topLeft = Offset(centerX - w / 2f, y - h / 2f))
}

private fun DrawScope.drawRangeBar(centerX: Float, top: Float, bottom: Float, accent: Color) {
    drawLine(accent.copy(alpha = 0.55f), Offset(centerX, top), Offset(centerX, bottom), 6.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.drawConnector(from: Offset, to: Offset, accent: Color) {
    drawLine(accent.copy(alpha = 0.5f), from, to, 1.5.dp.toPx())
}

private fun DrawScope.drawDot(center: Offset, accent: Color, background: Color) {
    drawCircle(accent, 7.dp.toPx(), center)
    drawCircle(background, 3.dp.toPx(), center)
}

private fun DrawScope.drawCount(
    centerX: Float,
    y: Float,
    text: String,
    measurer: androidx.compose.ui.text.TextMeasurer,
    colors: androidx.compose.material3.ColorScheme,
) {
    val lay = measurer.measure(text, TextStyle(fontSize = 11.sp, color = colors.onSecondaryContainer))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 7.dp.toPx()
    val left = centerX + 14.dp.toPx()
    drawRoundRect(
        color = colors.secondaryContainer,
        topLeft = Offset(left, y - h / 2f - 2.dp.toPx()),
        size = Size(w + padX * 2, h + 4.dp.toPx()),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius((h + 4.dp.toPx()) / 2f),
    )
    drawText(lay, topLeft = Offset(left + padX, y - h / 2f))
}

private fun DrawScope.drawStart(center: Offset, color: Color, background: Color) {
    drawCircle(background, 6.dp.toPx(), center)
    drawCircle(color, 6.dp.toPx(), center, style = Stroke(width = 2.dp.toPx()))
}

private fun DrawScope.drawToday(
    centerX: Float,
    width: Float,
    y: Float,
    label: String,
    measurer: androidx.compose.ui.text.TextMeasurer,
    colors: androidx.compose.material3.ColorScheme,
) {
    drawLine(colors.primary.copy(alpha = 0.35f), Offset(0f, y), Offset(width, y), 1.dp.toPx())
    val lay = measurer.measure(label, TextStyle(fontSize = 12.sp, color = colors.onPrimary))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 8.dp.toPx()
    val boxLeft = centerX - w - padX * 2 - 12.dp.toPx()
    drawRoundRect(
        color = colors.primary,
        topLeft = Offset(boxLeft, y - h / 2f - 2.dp.toPx()),
        size = Size(w + padX * 2, h + 4.dp.toPx()),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius((h + 4.dp.toPx()) / 2f),
    )
    drawText(lay, topLeft = Offset(boxLeft + padX, y - h / 2f))
    drawCircle(colors.primary, 8.dp.toPx(), Offset(centerX, y))
    drawCircle(colors.background, 3.5.dp.toPx(), Offset(centerX, y))
}

private fun formatterFor(unit: TickUnit, locale: Locale): DateTimeFormatter {
    val skeleton = when (unit) {
        TickUnit.Day, TickUnit.Week -> "dMMM"
        TickUnit.Month -> "MMMyyyy"
        TickUnit.Year, TickUnit.Decade, TickUnit.Century -> "yyyy"
    }
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

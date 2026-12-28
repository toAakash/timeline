package io.github.toaakash.timeline.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
private const val BACKGROUND_EDGE_PX = 2000

@Composable
fun TimelineCanvas(
    timeline: Timeline,
    cards: List<Card>,
    today: LocalDate,
    onAddAt: (LocalDate) -> Unit,
    onCardTap: (Card) -> Unit,
    modifier: Modifier = Modifier,
    background: TimelineBackground = TimelineBackground.Default,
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
        var fitted by remember(timeline.id) { mutableStateOf(false) }

        when (background) {
            TimelineBackground.Default -> Unit
            is TimelineBackground.Preset -> Image(
                painter = painterResource(background.preset.drawable),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            is TimelineBackground.Custom -> CardImage(
                name = background.file,
                maxEdgePx = BACKGROUND_EDGE_PX,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (background != TimelineBackground.Default) {
            // A light veil keeps the axis, ticks and cards legible on any picture.
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = if (dark) 0.30f else 0.08f)))
        }

        val backgroundBrush = remember(dark, height) {
            if (dark) {
                Brush.verticalGradient(
                    0.00f to Color(0xFF0B1929),
                    0.30f to Color(0xFF152238),
                    0.55f to Color(0xFF1C2D3A),
                    0.75f to Color(0xFF1E3326),
                    1.00f to Color(0xFF1A2B1A),
                    startY = 0f,
                    endY = height,
                )
            } else {
                Brush.verticalGradient(
                    0.00f to Color(0xFF87CEEB),
                    0.25f to Color(0xFFB4D7E8),
                    0.50f to Color(0xFFE8D5B5),
                    0.75f to Color(0xFFC5D6A0),
                    1.00f to Color(0xFF6B8E5A),
                    startY = 0f,
                    endY = height,
                )
            }
        }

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
            val cardHeightPx = with(density) { 52.dp.toPx() }
            val gapPx = with(density) { 8.dp.toPx() }
            val axisGapPx = with(density) { 30.dp.toPx() }
            val edgePadPx = with(density) { 12.dp.toPx() }
            val cardWidthPx = (centerX - axisGapPx - edgePadPx)
                .coerceIn(with(density) { 120.dp.toPx() }, with(density) { 260.dp.toPx() })
            val minTickSpacingPx = with(density) { 60.dp.toPx() }
            val hitSlopPx = with(density) { 22.dp.toPx() }
            val onAxisSlopPx = with(density) { 110.dp.toPx() }

            // Time runs upward: the past is at the bottom and the future at the top.
            fun yOf(day: Long): Float = height / 2f - ((day - centerEpochDay) * pixelsPerDay).toFloat()
            fun yOfDate(date: LocalDate): Float = yOf(date.toEpochDay())
            fun dateAt(y: Float): LocalDate =
                LocalDate.ofEpochDay((centerEpochDay - (y - height / 2f) / pixelsPerDay).roundToLong())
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
                val a = dateAt(-cardHeightPx)
                val b = dateAt(height + cardHeightPx)
                tickDates(tickUnit, minOf(a, b), maxOf(a, b)).map { it to it.format(formatter) }
            }

            val latestPlacements by rememberUpdatedState(placements)
            val latestLayout by rememberUpdatedState(layout)
            val currentOnCardTap by rememberUpdatedState(onCardTap)

            fun showNow() {
                val top = today.plusMonths(1).toEpochDay()
                val bottom = today.minusMonths(3).toEpochDay()
                pixelsPerDay = (height / (top - bottom).toFloat()).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                centerEpochDay = (top + bottom) / 2.0
            }

            fun zoomInAround(date: LocalDate) {
                centerEpochDay = date.toEpochDay().toDouble()
                pixelsPerDay = (pixelsPerDay * ZOOM_STEP).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
            }

            val axisLineColor = Color.White.copy(alpha = if (dark) 0.12f else 0.35f)

            Canvas(
                Modifier
                    .matchParentSize()
                    .pointerInput(timeline.id, width, height) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val focusY = centroid.y - height / 2f
                            val dateAtFocus = centerEpochDay - focusY / pixelsPerDay
                            val newPpd = (pixelsPerDay * zoom).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                            centerEpochDay = dateAtFocus + (focusY + pan.y) / newPpd
                            pixelsPerDay = newPpd
                        }
                    }
                    .pointerInput(timeline.id, width, height) {
                        detectTapGestures { pos ->
                            if (abs(pos.x - centerX) >= onAxisSlopPx) {
                                return@detectTapGestures
                            }
                            val card = latestPlacements.minByOrNull { abs(it.axisY - pos.y) }
                            if (card != null && abs(card.axisY - pos.y) < hitSlopPx) {
                                currentOnCardTap(card.card)
                                return@detectTapGestures
                            }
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
                if (background == TimelineBackground.Default) drawRect(brush = backgroundBrush)

                drawAxis(centerX, height, axisLineColor)
                ticks.forEach { (date, label) ->
                    drawTick(centerX, yOfDate(date), tickUnit, label, measurer, colors, dark)
                }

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
                    drawDot(Offset(centerX, placed.axisY), accent)
                }

                layout.dots.forEach { card ->
                    val y = yOfDate(card.anchorDate)
                    if (visible(y)) drawDot(Offset(centerX, y), card.color.accent(dark, colors.primary))
                }

                layout.counts.forEach { group ->
                    val y = yOfDate(periodDate(group.anchor))
                    if (visible(y)) drawCount(centerX, y, "+${group.count}", measurer, colors, dark)
                }

                drawStart(Offset(centerX, yOfDate(timeline.start)), colors.outline, dark)
                drawToday(centerX, width, yOfDate(today), todayLabel, measurer, colors, dark)
            }

            val slotWidthDp = with(density) { cardWidthPx.toDp() }
            val slotHeightDp = with(density) { cardHeightPx.toDp() }
            placements.forEach { placed ->
                val left = if (placed.onRight) centerX + axisGapPx else centerX - axisGapPx - cardWidthPx
                val top = placed.cardCenterY - cardHeightPx / 2f
                key(placed.card.id) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                            .width(slotWidthDp)
                            .height(slotHeightDp),
                        contentAlignment = if (placed.onRight) Alignment.CenterStart else Alignment.CenterEnd,
                    ) {
                        CardView(
                            card = placed.card,
                            onRight = placed.onRight,
                            onClick = { currentOnCardTap(placed.card) },
                            compact = compactById[placed.card.id] == true,
                            modifier = Modifier.width(slotWidthDp * cardScale(placed.card.importance)),
                        )
                    }
                }
            }

            ZoomControls(
                onZoomIn = {
                    pixelsPerDay = (pixelsPerDay * ZOOM_STEP).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                },
                onZoomOut = {
                    pixelsPerDay = (pixelsPerDay / ZOOM_STEP).coerceIn(MIN_PIXELS_PER_DAY, MAX_PIXELS_PER_DAY)
                },
                onNow = ::showNow,
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
            )
        }
    }
}

@Composable
private fun ZoomControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallFloatingActionButton(onClick = onZoomIn) {
            Icon(painterResource(R.drawable.ic_zoom_in), contentDescription = stringResource(R.string.zoom_in))
        }
        SmallFloatingActionButton(onClick = onZoomOut) {
            Icon(painterResource(R.drawable.ic_zoom_out), contentDescription = stringResource(R.string.zoom_out))
        }
        ExtendedFloatingActionButton(onClick = onNow) {
            Icon(painterResource(R.drawable.ic_today), contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.now))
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
    dark: Boolean,
) {
    val half = when (unit) {
        TickUnit.Decade, TickUnit.Century -> 16.dp.toPx()
        TickUnit.Year -> 12.dp.toPx()
        TickUnit.Month -> 9.dp.toPx()
        else -> 6.dp.toPx()
    }
    val tickColor = Color.White.copy(alpha = if (dark) 0.20f else 0.45f)
    drawLine(tickColor, Offset(centerX - half, y), Offset(centerX + half, y), 1.dp.toPx())
    val textColor = if (dark) Color.White.copy(alpha = 0.70f) else colors.onSurfaceVariant
    val lay = measurer.measure(label, TextStyle(fontSize = 11.sp, color = textColor))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 5.dp.toPx()
    val bgColor = if (dark) Color(0xFF152238).copy(alpha = 0.70f) else Color.White.copy(alpha = 0.55f)
    drawRoundRect(
        color = bgColor,
        topLeft = Offset(centerX - w / 2f - padX, y - h / 2f),
        size = Size(w + padX * 2, h),
        cornerRadius = CornerRadius(h / 2f),
    )
    drawText(lay, topLeft = Offset(centerX - w / 2f, y - h / 2f))
}

private fun DrawScope.drawRangeBar(centerX: Float, top: Float, bottom: Float, accent: Color) {
    drawLine(accent.copy(alpha = 0.55f), Offset(centerX, top), Offset(centerX, bottom), 6.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.drawConnector(from: Offset, to: Offset, accent: Color) {
    drawLine(accent.copy(alpha = 0.5f), from, to, 1.5.dp.toPx())
}

private fun DrawScope.drawDot(center: Offset, accent: Color) {
    drawCircle(accent, 7.dp.toPx(), center)
    drawCircle(Color.White.copy(alpha = 0.85f), 3.dp.toPx(), center)
}

private fun DrawScope.drawCount(
    centerX: Float,
    y: Float,
    text: String,
    measurer: androidx.compose.ui.text.TextMeasurer,
    colors: androidx.compose.material3.ColorScheme,
    dark: Boolean,
) {
    val textColor = if (dark) Color.White.copy(alpha = 0.80f) else colors.onSecondaryContainer
    val lay = measurer.measure(text, TextStyle(fontSize = 11.sp, color = textColor))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 7.dp.toPx()
    val left = centerX + 14.dp.toPx()
    val bgColor = if (dark) Color(0xFF1A2538).copy(alpha = 0.75f) else Color.White.copy(alpha = 0.65f)
    drawRoundRect(
        color = bgColor,
        topLeft = Offset(left, y - h / 2f - 2.dp.toPx()),
        size = Size(w + padX * 2, h + 4.dp.toPx()),
        cornerRadius = CornerRadius((h + 4.dp.toPx()) / 2f),
    )
    drawText(lay, topLeft = Offset(left + padX, y - h / 2f))
}

private fun DrawScope.drawStart(center: Offset, color: Color, dark: Boolean) {
    val bg = if (dark) Color(0xFF0B1929).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.6f)
    drawCircle(bg, 6.dp.toPx(), center)
    drawCircle(color, 6.dp.toPx(), center, style = Stroke(width = 2.dp.toPx()))
}

private fun DrawScope.drawToday(
    centerX: Float,
    width: Float,
    y: Float,
    label: String,
    measurer: androidx.compose.ui.text.TextMeasurer,
    colors: androidx.compose.material3.ColorScheme,
    dark: Boolean,
) {
    drawLine(colors.primary.copy(alpha = 0.35f), Offset(0f, y), Offset(width, y), 1.dp.toPx())
    val lay = measurer.measure(label, TextStyle(fontSize = 12.sp, color = colors.onPrimary))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 8.dp.toPx()
    val boxLeft = centerX - w - padX * 2 - 12.dp.toPx()
    drawRoundRect(
        color = colors.primary.copy(alpha = 0.85f),
        topLeft = Offset(boxLeft, y - h / 2f - 2.dp.toPx()),
        size = Size(w + padX * 2, h + 4.dp.toPx()),
        cornerRadius = CornerRadius((h + 4.dp.toPx()) / 2f),
    )
    drawText(lay, topLeft = Offset(boxLeft + padX, y - h / 2f))
    drawCircle(colors.primary, 8.dp.toPx(), Offset(centerX, y))
    val innerBg = Color.White.copy(alpha = if (dark) 0.60f else 0.85f)
    drawCircle(innerBg, 3.5.dp.toPx(), Offset(centerX, y))
}

private fun formatterFor(unit: TickUnit, locale: Locale): DateTimeFormatter {
    val skeleton = when (unit) {
        TickUnit.Day, TickUnit.Week -> "dMMM"
        TickUnit.Month -> "MMMyyyy"
        TickUnit.Year, TickUnit.Decade, TickUnit.Century -> "yyyy"
    }
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

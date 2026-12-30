package io.github.toaakash.timeline.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.toaakash.timeline.R
import io.github.toaakash.timeline.timeline.AxisLayout
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.CountGroup
import io.github.toaakash.timeline.timeline.TickUnit
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.TimelineScale
import io.github.toaakash.timeline.timeline.ZoomView
import io.github.toaakash.timeline.timeline.buildAxisLayout
import io.github.toaakash.timeline.timeline.chooseTickUnit
import io.github.toaakash.timeline.timeline.placeCards
import io.github.toaakash.timeline.timeline.showsBirthdays
import io.github.toaakash.timeline.timeline.tickDates
import io.github.toaakash.timeline.timeline.zoomViewFor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val ZOOM_STEP = 3f

/**
 * The axis with its cards. [state] holds the place and zoom, which the photo, weather and zoom bar
 * share. [onCardTap] also reports where the card is on screen, so its details can grow out of it.
 *
 * [showAll] shows every card whatever its importance, for a filter (F91). With [otherCards] set, those of
 * a second timeline take the right side and [cards] the left, on one shared axis (F124).
 */
@Composable
fun TimelineCanvas(
    timeline: Timeline,
    cards: List<Card>,
    today: LocalDate,
    onAddAt: (LocalDate) -> Unit,
    onCardTap: (Card, Rect?) -> Unit,
    state: TimelineViewState,
    motion: WeatherMotion,
    modifier: Modifier = Modifier,
    showAll: Boolean = false,
    otherCards: List<Card>? = null,
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val density = LocalDensity.current
        val height = with(density) { maxHeight.toPx() }
        val width = with(density) { maxWidth.toPx() }
        val colors = MaterialTheme.colorScheme
        val dark = isDarkSurface
        val glass = LocalGlass.current
        val todayLabel = stringResource(R.string.today)
        val locale = LocalConfiguration.current.locales[0]
        val measurer = rememberTextMeasurer()

        val pixelsPerDay = state.pixelsPerDay
        val centerEpochDay = state.centerEpochDay

        LaunchedEffect(timeline.id, height, cards.isNotEmpty()) {
            if (height > 0f && !state.fitted) {
                val days = buildList {
                    add(timeline.start); add(today)
                    cards.filter { it.occurrence == 0 }.forEach {
                        add(it.start.spanStart)
                        it.end?.let { end -> add(end.spanEnd) }
                    }
                }.map { it.toEpochDay() }
                val span = max(1L, days.max() - days.min())
                state.jumpTo(center = (days.min() + days.max()) / 2.0, scale = height * 0.8f / span)
                if (cards.isNotEmpty()) state.fitted = true
            }
        }

        if (pixelsPerDay > 0f && height > 0f) {
            val centerX = width / 2f
            val cardHeightPx = with(density) { smallCardHeight().toPx() }
            val gapPx = with(density) { 8.dp.toPx() }
            val axisGapPx = with(density) { 30.dp.toPx() }
            val edgePadPx = with(density) { 10.dp.toPx() }
            val cardWidthPx = (centerX - axisGapPx - edgePadPx)
                .coerceIn(with(density) { 120.dp.toPx() }, with(density) { 260.dp.toPx() })
            val minTickSpacingPx = with(density) { TimelineScale.MIN_TICK_SPACING_DP.dp.toPx() }
            val hitSlopPx = with(density) { 22.dp.toPx() }
            val onAxisSlopPx = with(density) { 110.dp.toPx() }

            // Time runs upward: the past is at the bottom and the future at the top.
            fun yOf(day: Long): Float = height / 2f - ((day - centerEpochDay) * pixelsPerDay).toFloat()
            fun yOfDate(date: LocalDate): Float = yOf(date.toEpochDay())
            fun dateAt(y: Float): LocalDate =
                LocalDate.ofEpochDay((centerEpochDay - (y - height / 2f) / pixelsPerDay).roundToLong())
            fun visible(y: Float) = y >= -cardHeightPx && y <= height + cardHeightPx
            fun bigHeight(card: Card): Float? =
                if (card.isFeatured) with(density) { bigCardHeight(card).toPx() } else null

            val tickUnit = chooseTickUnit(pixelsPerDay, minTickSpacingPx)
            val view = zoomViewFor(tickUnit)
            // Birthdays need a close look, but a filter shows every match however far out (F91, F126).
            val birthdays = showAll || showsBirthdays(daysOnScreen = height / pixelsPerDay)
            fun layoutOf(all: List<Card>): AxisLayout =
                buildAxisLayout(
                    // A favourite is there at every zoom (F133), but its yearly returns are not.
                    if (birthdays) all else all.filter { it.type != CardType.Birthday || (it.favourite && it.isFeatured) },
                    view,
                    showAll,
                )
            val layout = remember(cards, view, showAll, birthdays) { layoutOf(cards) }
            val otherLayout = remember(otherCards, view, showAll, birthdays) { otherCards?.let(::layoutOf) }
            val sideCards = remember(layout, otherLayout) { layout.sideCards + otherLayout?.sideCards.orEmpty() }
            val compactByKey = remember(sideCards) { sideCards.associate { it.card.key to it.compact } }
            val onlyCards = remember(sideCards) { sideCards.map { it.card } }
            val otherIds = remember(otherCards) { otherCards?.mapTo(HashSet()) { it.id } }

            val placements = placeCards(
                cards = onlyCards,
                yOf = ::yOfDate,
                viewportHeight = height,
                cardHeight = cardHeightPx,
                gap = gapPx,
                sideOf = otherIds?.let { ids -> { card -> card.id in ids } },
                bigHeight = { card -> if (compactByKey[card.key] == true) null else bigHeight(card) },
            )
            // Big cards leave less room, so the ones without room for a card still get a dot (F91, F132).
            val placed = placements.mapTo(HashSet()) { it.card.key }
            val dots = layout.dots + otherLayout?.dots.orEmpty() +
                onlyCards.filter { it.key !in placed && visible(yOfDate(it.anchorDate)) }
            val counts = layout.counts + otherLayout?.counts.orEmpty()

            val ticks = remember(tickUnit, centerEpochDay, pixelsPerDay, height, locale) {
                val formatter = formatterFor(tickUnit, locale)
                val a = dateAt(-cardHeightPx)
                val b = dateAt(height + cardHeightPx)
                tickDates(tickUnit, minOf(a, b), maxOf(a, b)).map { it to it.format(formatter) }
            }

            val latestPlacements by rememberUpdatedState(placements)
            val latestDots by rememberUpdatedState(dots)
            val latestCounts by rememberUpdatedState(counts)
            val currentOnCardTap by rememberUpdatedState(onCardTap)

            fun zoomInAround(date: LocalDate) =
                state.glideTo(date.toEpochDay().toDouble(), state.pixelsPerDay * ZOOM_STEP)

            val axisLineColor = colors.onSurface.copy(alpha = 0.45f)

            Canvas(
                Modifier
                    .matchParentSize()
                    .pointerInput(timeline.id, width, height) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val focusY = centroid.y - height / 2f
                            val dateAtFocus = state.centerEpochDay - focusY / state.pixelsPerDay
                            val newPpd = TimelineScale.clamp(state.pixelsPerDay * zoom, density.density)
                            state.jumpTo(dateAtFocus + (focusY + pan.y) / newPpd, newPpd)
                        }
                    }
                    .pointerInput(timeline.id, width, height) {
                        detectTapGestures { pos ->
                            if (abs(pos.x - centerX) >= onAxisSlopPx) {
                                return@detectTapGestures
                            }
                            val card = latestPlacements.minByOrNull { abs(it.axisY - pos.y) }
                            if (card != null && abs(card.axisY - pos.y) < hitSlopPx) {
                                currentOnCardTap(card.card, null)
                                return@detectTapGestures
                            }
                            val zoomTargets = latestDots.map { yOfDate(it.anchorDate) } +
                                latestCounts.map { yOfDate(periodDate(it.anchor)) }
                            val near = zoomTargets.minByOrNull { abs(it - pos.y) }
                            if (near != null && abs(near - pos.y) < hitSlopPx) {
                                zoomInAround(dateAt(pos.y))
                            } else {
                                onAddAt(dateAt(pos.y))
                            }
                        }
                    },
            ) {
                drawAxis(centerX, height, axisLineColor)
                ticks.forEach { (date, label) ->
                    drawTick(centerX, yOfDate(date), tickUnit, label, measurer, colors, glass)
                }

                (onlyCards + dots).distinctBy { it.key }.forEach { card ->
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
                    // A big card is joined level with its date, as far as it reaches.
                    val reach = if (placed.big) (placed.height / 2f - 16.dp.toPx()).coerceAtLeast(0f) else 0f
                    val joinY = placed.axisY.coerceIn(placed.cardCenterY - reach, placed.cardCenterY + reach)
                    drawConnector(Offset(centerX, placed.axisY), Offset(innerX, joinY), accent)
                    drawDot(Offset(centerX, placed.axisY), accent)
                }

                // While comparing, dots and counts sit on the side of their timeline.
                val aside = if (otherIds == null) 0f else 9.dp.toPx()
                dots.forEach { card ->
                    val y = yOfDate(card.anchorDate)
                    val x = if (otherIds != null && card.id in otherIds) centerX + aside else centerX - aside
                    if (visible(y)) drawDot(Offset(x, y), card.color.accent(dark, colors.primary))
                }

                fun drawCounts(groups: List<CountGroup>, onRight: Boolean) = groups.forEach { group ->
                    val y = yOfDate(periodDate(group.anchor))
                    if (visible(y)) drawCount(centerX, y, "+${group.count}", onRight, measurer, colors, glass)
                }
                drawCounts(layout.counts, onRight = otherLayout == null)
                otherLayout?.let { drawCounts(it.counts, onRight = true) }

                drawStart(Offset(centerX, yOfDate(timeline.start)), colors.outline, glass)
                drawToday(centerX, width, yOfDate(today), todayLabel, measurer, colors)
            }

            val slotWidthDp = with(density) { cardWidthPx.toDp() }
            placements.forEach { placed ->
                val left = if (placed.onRight) centerX + axisGapPx else centerX - axisGapPx - cardWidthPx
                val top = placed.cardCenterY - placed.height / 2f
                key(placed.card.key) {
                    val place = remember { CardPlace() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                            .width(slotWidthDp)
                            .height(with(density) { placed.height.toDp() }),
                        contentAlignment = if (placed.onRight) Alignment.CenterStart else Alignment.CenterEnd,
                    ) {
                        CardView(
                            card = placed.card,
                            big = placed.big,
                            onClick = { currentOnCardTap(placed.card, place.bounds()) },
                            compact = compactByKey[placed.card.key] == true,
                            showWeather = view == ZoomView.Day,
                            modifier = Modifier
                                .then(if (placed.big) Modifier.fillMaxSize() else Modifier.widthIn(max = slotWidthDp))
                                .onPlaced { place.touchArea = it }
                                .weatherOnEdge(motion, seed = placed.card.id.toInt(), top = place::bodyTop),
                            onBodyPlaced = { place.body = it },
                        )
                    }
                }
            }
        }
    }
}

/** Remembers where a card was last placed, without recomposing when it moves. */
private class CardPlace {
    var touchArea: LayoutCoordinates? = null
    var body: LayoutCoordinates? = null

    fun bounds(): Rect? = body?.takeIf { it.isAttached }?.boundsInRoot()

    /** How far the visible card starts below the top of its touch area. */
    fun bodyTop(): Float {
        val outer = touchArea?.takeIf { it.isAttached } ?: return 0f
        val inner = body?.takeIf { it.isAttached } ?: return 0f
        return outer.localPositionOf(inner, Offset.Zero).y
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
    glass: Glass,
) {
    val half = when (unit) {
        TickUnit.Decade, TickUnit.Century -> 16.dp.toPx()
        TickUnit.Year -> 12.dp.toPx()
        TickUnit.Month -> 9.dp.toPx()
        else -> 6.dp.toPx()
    }
    val tickColor = colors.onSurface.copy(alpha = 0.45f)
    drawLine(tickColor, Offset(centerX - half, y), Offset(centerX + half, y), 1.dp.toPx())
    val textColor = colors.onSurfaceVariant
    val lay = measurer.measure(label, TextStyle(fontSize = 11.sp, color = textColor))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 5.dp.toPx()
    drawRoundRect(
        color = glass.panel,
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
    onRight: Boolean,
    measurer: androidx.compose.ui.text.TextMeasurer,
    colors: androidx.compose.material3.ColorScheme,
    glass: Glass,
) {
    val textColor = colors.onSurface
    val lay = measurer.measure(text, TextStyle(fontSize = 11.sp, color = textColor))
    val w = lay.size.width.toFloat()
    val h = lay.size.height.toFloat()
    val padX = 7.dp.toPx()
    val left = if (onRight) centerX + 14.dp.toPx() else centerX - 14.dp.toPx() - w - padX * 2
    drawRoundRect(
        color = glass.panel,
        topLeft = Offset(left, y - h / 2f - 2.dp.toPx()),
        size = Size(w + padX * 2, h + 4.dp.toPx()),
        cornerRadius = CornerRadius((h + 4.dp.toPx()) / 2f),
    )
    drawText(lay, topLeft = Offset(left + padX, y - h / 2f))
}

private fun DrawScope.drawStart(center: Offset, color: Color, glass: Glass) {
    drawCircle(glass.panel, 6.dp.toPx(), center)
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
        cornerRadius = CornerRadius((h + 4.dp.toPx()) / 2f),
    )
    drawText(lay, topLeft = Offset(boxLeft + padX, y - h / 2f))
    drawCircle(colors.primary, 8.dp.toPx(), Offset(centerX, y))
    drawCircle(colors.onPrimary, 3.5.dp.toPx(), Offset(centerX, y))
}

private fun formatterFor(unit: TickUnit, locale: Locale): DateTimeFormatter {
    val skeleton = when (unit) {
        TickUnit.Day, TickUnit.Week -> "dMMM"
        TickUnit.Month -> "MMMyyyy"
        TickUnit.Year, TickUnit.Decade, TickUnit.Century -> "yyyy"
    }
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

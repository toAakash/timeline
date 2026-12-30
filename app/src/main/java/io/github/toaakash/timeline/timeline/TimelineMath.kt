package io.github.toaakash.timeline.timeline

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A spacing of calendar ticks on the axis. The timeline picks the finest unit whose ticks are
 * still far enough apart to read, so zooming in moves from decades to years to months to days.
 */
enum class TickUnit(val approxDays: Double) {
    Day(1.0),
    Week(7.0),
    Month(30.44),
    Year(365.25),
    Decade(3652.5),
    Century(36525.0),
}

/** The finest [TickUnit] whose ticks are at least [minSpacingPx] apart at [pixelsPerDay]. */
fun chooseTickUnit(pixelsPerDay: Float, minSpacingPx: Float): TickUnit =
    TickUnit.entries.firstOrNull { it.approxDays * pixelsPerDay >= minSpacingPx } ?: TickUnit.Century

/** The calendar dates of [unit]'s ticks from [from] to [to] inclusive, at real month/year boundaries. */
fun tickDates(unit: TickUnit, from: LocalDate, to: LocalDate): List<LocalDate> {
    if (to.isBefore(from)) return emptyList()
    val out = ArrayList<LocalDate>()
    var date = firstTick(unit, from)
    var guard = 0
    while (!date.isAfter(to) && guard < 4000) {
        out.add(date)
        date = nextTick(unit, date)
        guard++
    }
    return out
}

private fun firstTick(unit: TickUnit, from: LocalDate): LocalDate = when (unit) {
    TickUnit.Day -> from
    TickUnit.Week -> from.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
    TickUnit.Month -> from.withDayOfMonth(1).let { if (it.isBefore(from)) it.plusMonths(1) else it }
    TickUnit.Year -> alignYear(from, 1)
    TickUnit.Decade -> alignYear(from, 10)
    TickUnit.Century -> alignYear(from, 100)
}

private fun alignYear(from: LocalDate, step: Int): LocalDate {
    val base = Math.floorDiv(from.year, step) * step
    val candidate = LocalDate.of(base, 1, 1)
    return if (candidate.isBefore(from)) LocalDate.of(base + step, 1, 1) else candidate
}

private fun nextTick(unit: TickUnit, date: LocalDate): LocalDate = when (unit) {
    TickUnit.Day -> date.plusDays(1)
    TickUnit.Week -> date.plusWeeks(1)
    TickUnit.Month -> date.plusMonths(1)
    TickUnit.Year -> date.plusYears(1)
    TickUnit.Decade -> date.plusYears(10)
    TickUnit.Century -> date.plusYears(100)
}

/** A card positioned for drawing: its dot/range on the axis and its card to one side. */
data class PlacedCard(
    val card: Card,
    val onRight: Boolean,
    val axisY: Float,
    val rangeTopY: Float?,
    val rangeBottomY: Float?,
    val cardCenterY: Float,
    val height: Float,
    val big: Boolean = false,
)

/**
 * Lays the visible [cards] out either side of the axis, avoiding overlaps. The most important,
 * most central cards get a slot first, so when the view is zoomed out and cards would collide the
 * minor ones drop away (F16). [yOf] maps a date to its y on the axis. [sideOf] fixes the side of each
 * card, true for the right, when two timelines are compared (F124).
 *
 * [bigHeight] gives the height of a card that is shown big, or null for a small one (F132). A big card
 * stays near its date and scrolls off the screen with it. Where it has no room it is shown small, before
 * it is left out.
 */
fun placeCards(
    cards: List<Card>,
    yOf: (LocalDate) -> Float,
    viewportHeight: Float,
    cardHeight: Float,
    gap: Float,
    maxShift: Float = cardHeight * 2.5f,
    sideOf: ((Card) -> Boolean)? = null,
    bigHeight: (Card) -> Float? = { null },
): List<PlacedCard> {
    data class Candidate(val card: Card, val axisY: Float, val top: Float?, val bottom: Float?)

    val candidates = cards.mapNotNull { card ->
        val endPoint = card.end
        val margin = bigHeight(card) ?: cardHeight
        if (card.isRange && endPoint != null) {
            val a = yOf(card.start.spanStart)
            val b = yOf(endPoint.spanEnd)
            val top = min(a, b)
            val bottom = max(a, b)
            if (bottom < -margin || top > viewportHeight + margin) null
            else Candidate(card, ((top + bottom) / 2f).coerceIn(0f, viewportHeight), top, bottom)
        } else {
            val y = yOf(card.anchorDate)
            if (y < -margin || y > viewportHeight + margin) null else Candidate(card, y, null, null)
        }
    }

    // Most important first (5 beats 1); ties broken by closeness to the centre of the screen.
    val ordered = candidates.sortedWith(
        compareByDescending<Candidate> { it.card.layoutImportance }.thenBy { abs(it.axisY - viewportHeight / 2f) },
    )

    val left = ArrayList<Pair<Float, Float>>()
    val right = ArrayList<Pair<Float, Float>>()
    val placed = ArrayList<PlacedCard>()
    var accepted = 0
    for (candidate in ordered) {
        val sidesInOrder = if (sideOf != null) listOf(sideOf(candidate.card)) else if (accepted % 2 == 0) listOf(true, false) else listOf(false, true)
        val big = bigHeight(candidate.card)
        val place = big?.let { height ->
            sidesInOrder.firstNotNullOfOrNull { onRight ->
                findSlot(if (onRight) right else left, candidate.axisY, height, gap, viewportHeight, height / 2f, pinned = false)
                    ?.let { Triple(onRight, it, height) }
            }
        } ?: sidesInOrder.firstNotNullOfOrNull { onRight ->
            findSlot(if (onRight) right else left, candidate.axisY, cardHeight, gap, viewportHeight, maxShift)
                ?.let { Triple(onRight, it, cardHeight) }
        } ?: continue
        val (onRight, slot, height) = place
        (if (onRight) right else left).add(slot - height / 2f - gap / 2f to slot + height / 2f + gap / 2f)
        placed.add(
            PlacedCard(
                card = candidate.card,
                onRight = onRight,
                axisY = candidate.axisY,
                rangeTopY = candidate.top?.coerceIn(0f, viewportHeight),
                rangeBottomY = candidate.bottom?.coerceIn(0f, viewportHeight),
                cardCenterY = slot,
                height = height,
                big = big != null && height == big,
            ),
        )
        accepted++
    }
    return placed
}

/** The nearest free vertical centre to [desired] on one side, or null if none within [maxShift]. */
private fun findSlot(
    occupied: List<Pair<Float, Float>>,
    desired: Float,
    cardHeight: Float,
    gap: Float,
    viewportHeight: Float,
    maxShift: Float,
    // Keeps the whole card on screen while its date is near the edge.
    pinned: Boolean = true,
): Float? {
    val half = cardHeight / 2f
    val lowest = if (pinned) half else -half
    val highest = if (pinned) max(half, viewportHeight - half) else viewportHeight + half
    val step = max(8f, (cardHeight + gap) / 4f)
    var delta = 0f
    while (delta <= maxShift) {
        val tries = if (delta == 0f) listOf(desired) else listOf(desired - delta, desired + delta)
        for (candidate in tries) {
            val center = candidate.coerceIn(lowest, highest)
            val top = center - half - gap / 2f
            val bottom = center + half + gap / 2f
            if (occupied.none { top < it.second && it.first < bottom }) return center
        }
        delta += step
    }
    return null
}

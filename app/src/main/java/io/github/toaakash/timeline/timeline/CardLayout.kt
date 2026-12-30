package io.github.toaakash.timeline.timeline

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * The zoom levels the timeline steps through (F12), from a single day out to many years. Each is
 * the scale at which cards of a given importance start to shrink (F13).
 */
enum class ZoomView(val index: Int) {
    Day(0),
    Week(1),
    Month(2),
    Year(3),
    MultiYear(4),
}

/** How a card is drawn at the current zoom (F13): the full card, its title only, a dot, or folded into a count. */
enum class CardStyle {
    Full,
    TitleOnly,
    Dot,
    Counted,
}

/**
 * The style a card of [importance] takes at [view], following the shrink table (F13): a card
 * shrinks one step for each zoom level beyond its importance, bottoming out at a count.
 */
fun styleFor(importance: Int, view: ZoomView): CardStyle {
    val steps = (view.index - (clampImportance(importance) - 1)).coerceIn(0, CardStyle.entries.lastIndex)
    return CardStyle.entries[steps]
}

/** Which [view] a tick [unit] corresponds to, so cards shrink in step with the axis labels. */
fun zoomViewFor(unit: TickUnit): ZoomView = when (unit) {
    TickUnit.Day -> ZoomView.Day
    TickUnit.Week -> ZoomView.Week
    TickUnit.Month -> ZoomView.Month
    TickUnit.Year -> ZoomView.Year
    TickUnit.Decade, TickUnit.Century -> ZoomView.MultiYear
}

/** The last day of the period [date] falls in at [view]. */
fun periodEnd(date: LocalDate, view: ZoomView): LocalDate {
    val start = periodAnchor(date, view)
    return when (view) {
        ZoomView.Day -> start
        ZoomView.Week -> start.plusDays(6)
        ZoomView.Month -> start.plusMonths(1).minusDays(1)
        ZoomView.Year -> start.plusYears(1).minusDays(1)
        ZoomView.MultiYear -> start.plusYears(10).minusDays(1)
    }
}

/** The first day of the period [date] falls in at [view]: used to group counted cards. */
fun periodAnchor(date: LocalDate, view: ZoomView): LocalDate = when (view) {
    ZoomView.Day -> date
    ZoomView.Week -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    ZoomView.Month -> date.withDayOfMonth(1)
    ZoomView.Year -> date.withDayOfYear(1)
    ZoomView.MultiYear -> LocalDate.of(Math.floorDiv(date.year, 10) * 10, 1, 1)
}

/** About three months, the longest stretch on screen that still shows birthdays. */
private const val BIRTHDAY_DAYS = 93f

/** Whether birthdays show with [daysOnScreen]. Further out they would only repeat year after year (F126). */
fun showsBirthdays(daysOnScreen: Float): Boolean = daysOnScreen <= BIRTHDAY_DAYS

/** A card shown beside the axis, [compact] when only its title fits (F13, title-only). */
data class SideCard(val card: Card, val compact: Boolean)

/** A run of cards in one period folded into a single "+N" marker (F14). */
data class CountGroup(val anchor: LocalDate, val count: Int)

/** The cards split by how they should be drawn at a given zoom. */
data class AxisLayout(
    val sideCards: List<SideCard>,
    val dots: List<Card>,
    val counts: List<CountGroup>,
)

/**
 * Splits [cards] into side cards, dots and counted groups for the given [view] (F13, F14). So a
 * quiet period is never blank (F15), a period whose cards would all be counted has its most
 * important card promoted to a dot instead.
 *
 * With [showAll] nothing is folded away because of its importance, which is how a filter shows
 * every match (F91).
 */
fun buildAxisLayout(cards: List<Card>, view: ZoomView, showAll: Boolean = false): AxisLayout {
    if (showAll) {
        val far = view.index >= ZoomView.Month.index
        return AxisLayout(cards.map { SideCard(it, compact = far && !it.isFeatured) }, dots = emptyList(), counts = emptyList())
    }
    val byPeriod = cards.groupBy { periodAnchor(it.anchorDate, view) }
    val promoted = HashSet<String>()
    byPeriod.forEach { (_, group) ->
        val anyVisible = group.any { styleFor(it.layoutImportance, view) != CardStyle.Counted }
        if (!anyVisible && group.isNotEmpty()) {
            group.maxByOrNull { it.layoutImportance }?.let { promoted.add(it.key) }
        }
    }

    val sideCards = ArrayList<SideCard>()
    val dots = ArrayList<Card>()
    val countByPeriod = LinkedHashMap<LocalDate, Int>()
    for (card in cards) {
        val style = if (card.key in promoted) CardStyle.Dot else styleFor(card.layoutImportance, view)
        when (style) {
            CardStyle.Full -> sideCards.add(SideCard(card, compact = false))
            CardStyle.TitleOnly -> sideCards.add(SideCard(card, compact = true))
            CardStyle.Dot -> dots.add(card)
            CardStyle.Counted ->
                countByPeriod.merge(periodAnchor(card.anchorDate, view), 1) { a, b -> a + b }
        }
    }
    return AxisLayout(
        sideCards = sideCards,
        dots = dots,
        counts = countByPeriod.map { CountGroup(it.key, it.value) },
    )
}

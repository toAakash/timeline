package io.github.toaakash.timeline.timeline

import java.time.LocalDate

/** Where the user lived from [start] until their next home starts (F58). [country] is an ISO code. */
data class Home(
    val id: Long = 0L,
    val timelineId: String,
    val country: String,
    val start: LocalDate,
)

/** Oldest first. Homes with the same start keep the order they were added in. */
fun List<Home>.inOrder(): List<Home> = sortedWith(compareBy<Home> { it.start }.thenBy { it.id })

/** The home on [date]. Dates before the first home use the first home (F62). */
fun homeAt(homes: List<Home>, date: LocalDate): Home? {
    val ordered = homes.inOrder()
    return ordered.lastOrNull { !it.start.isAfter(date) } ?: ordered.firstOrNull()
}

/** What the home and weather bar shows, and which effects run. */
data class WeatherNow(
    val country: String? = null,
    val season: Season? = null,
    val cardWeather: CardWeather? = null,
    /** The month that [season] is for. */
    val month: Int? = null,
) {
    val levels: WeatherLevels get() = cardWeather?.levels ?: season?.levels ?: WeatherLevels.None
}

/**
 * The weather for the date at the centre of the screen.
 *
 * It is the season of the home on that date (F65). In Day view, weather on the open card, or else
 * on the nearest card, replaces it (F70). [monthOverride] steps through the year in the multi-year
 * view, where one screen covers many seasons (F66).
 */
fun weatherAt(
    centerEpochDay: Double,
    view: ZoomView,
    homes: List<Home>,
    cards: List<Card>,
    openCard: Card? = null,
    monthOverride: Int? = null,
): WeatherNow {
    val date = LocalDate.ofEpochDay(Math.round(centerEpochDay))
    val home = homeAt(homes, date)
    val month = monthOverride?.takeIf { view == ZoomView.MultiYear } ?: date.monthValue
    val fromCard = when {
        view != ZoomView.Day -> null
        openCard != null -> openCard.weather.takeIf { openCard.canHaveWeather }
        else -> cards
            .filter { it.weather != null && it.canHaveWeather }
            .map { it to Math.abs(it.anchorDate.toEpochDay() - centerEpochDay) }
            .filter { (_, days) -> days < NEAR_DAYS }
            .minByOrNull { (_, days) -> days }?.first?.weather
    }
    return WeatherNow(
        country = home?.country,
        season = home?.let { SeasonTable.country(it.country)?.seasonIn(month) },
        cardWeather = fromCard,
        month = month,
    )
}

/** How close to the centre a day card must be for its weather to show. */
private const val NEAR_DAYS = 0.75

package io.github.toaakash.timeline.timeline

import io.github.toaakash.timeline.timeline.CardType.Event
import io.github.toaakash.timeline.timeline.CardType.Milestone
import io.github.toaakash.timeline.timeline.CardType.Phase
import java.time.LocalDate
import java.time.Month

/**
 * The default timeline, a tour through India's modern history: the freedom struggle, the
 * leaders who shaped it, and the milestones since. It ships with the app and is seeded into the
 * database on first run.
 *
 * The card text is plain English content rather than string resources; the app has no other
 * language yet, and keeping it here makes the dataset easy to read and extend.
 */
object IndiaTimeline {
    const val ID = "india"

    /** 15 August 1947, the day the timeline is anchored to. */
    private val INDEPENDENCE = LocalDate.of(1947, Month.AUGUST, 15)

    fun timeline(): Timeline = Timeline(
        id = ID,
        name = "India",
        start = INDEPENDENCE,
        position = 0,
        kind = ProfileKind.Place,
        profileId = ProfileId.builtIn(ID),
    )

    /** The place its weather comes from. */
    fun home(): Home = Home(timelineId = ID, country = "IN", start = INDEPENDENCE)

    /** The built-in cards, all belonging to the [ID] timeline. */
    fun cards(): List<Card> = SEEDS

    private fun day(year: Int, month: Month, dayOfMonth: Int) =
        DatePoint.of(LocalDate.of(year, month, dayOfMonth), DatePrecision.Day)

    private fun year(y: Int) = DatePoint.of(LocalDate.of(y, 1, 1), DatePrecision.Year)

    private fun card(
        start: DatePoint,
        title: String,
        type: CardType = Event,
        importance: Int = Card.DEFAULT_IMPORTANCE,
        notes: String? = null,
        end: DatePoint? = null,
        color: CardColor = CardColor.Default,
        emoji: String? = null,
    ) = Card(
        timelineId = ID,
        title = title,
        start = start,
        end = end,
        type = type,
        importance = importance,
        notes = notes,
        color = color,
        emoji = emoji,
    )

    private val SEEDS = listOf(
        // A long span, at year precision, that frames the whole freedom struggle.
        card(year(1858), "British Raj", Phase, 3,
            "Direct Crown rule over India.", end = day(1947, Month.AUGUST, 15),
            color = CardColor.Teal, emoji = "\uD83D\uDC51"),
        card(day(1869, Month.OCTOBER, 2), "Mahatma Gandhi born", Event, 5,
            "Leader of the non-violent independence movement.",
            color = CardColor.Green, emoji = "\uD83D\uDD4A\uFE0F"),
        card(day(1875, Month.OCTOBER, 31), "Sardar Vallabhbhai Patel born", Event, 3,
            "The \"Iron Man\" who united the princely states.", color = CardColor.Green),
        card(day(1889, Month.NOVEMBER, 14), "Jawaharlal Nehru born", Event, 4,
            "India's first Prime Minister.", color = CardColor.Green),
        card(day(1891, Month.APRIL, 14), "B. R. Ambedkar born", Event, 3,
            "Chief architect of the Constitution.", color = CardColor.Green),
        card(day(1897, Month.JANUARY, 23), "Subhas Chandra Bose born", Event, 3,
            "Founder of the Indian National Army.", color = CardColor.Green),
        card(day(1919, Month.APRIL, 13), "Jallianwala Bagh massacre", Event, 3,
            "A turning point in the freedom struggle.", color = CardColor.Red),
        card(day(1930, Month.MARCH, 12), "The Salt March", Event, 3,
            "Gandhi's 385 km march against the salt tax.", color = CardColor.Orange),
        card(day(1942, Month.AUGUST, 8), "Quit India Movement", Event, 3,
            "A mass call for an end to British rule.", color = CardColor.Orange),
        card(day(1947, Month.AUGUST, 15), "Independence", Milestone, 5,
            "The end of nearly two centuries of British rule.",
            color = CardColor.Blue, emoji = "\uD83C\uDDEE\uD83C\uDDF3"),
        card(day(1948, Month.JANUARY, 30), "Mahatma Gandhi assassinated", Event, 5,
            "Shot in New Delhi at the age of 78.", color = CardColor.Purple),
        card(day(1950, Month.JANUARY, 26), "Republic Day", Milestone, 5,
            "The Constitution of India came into force.",
            color = CardColor.Blue, emoji = "\uD83D\uDCDC"),
        card(day(1950, Month.DECEMBER, 15), "Sardar Patel dies", Event, 2, color = CardColor.Purple),
        card(day(1951, Month.OCTOBER, 25), "First general election", Milestone, 4,
            "The world's largest democratic exercise to date.", color = CardColor.Blue),
        card(day(1956, Month.DECEMBER, 6), "B. R. Ambedkar dies", Event, 2, color = CardColor.Purple),
        card(day(1964, Month.MAY, 27), "Jawaharlal Nehru dies", Event, 3,
            "After 17 years as Prime Minister.", color = CardColor.Purple),
        // A multi-year phase, shown at year precision.
        card(year(1965), "Green Revolution", Phase, 3,
            "New farming methods make India self-sufficient in grain.",
            end = year(1975), color = CardColor.Teal, emoji = "\uD83C\uDF3E"),
        card(day(1971, Month.DECEMBER, 3), "1971 war and the birth of Bangladesh", Event, 3,
            color = CardColor.Orange),
        card(day(1974, Month.MAY, 18), "Pokhran-I nuclear test", Milestone, 4,
            "India's first nuclear test, code-named Smiling Buddha.", color = CardColor.Blue),
        // A short, well-known span at day precision.
        card(day(1975, Month.JUNE, 25), "The Emergency", Phase, 4,
            "Twenty-one months of suspended civil liberties.",
            end = day(1977, Month.MARCH, 21), color = CardColor.Red),
        card(day(1984, Month.OCTOBER, 31), "Indira Gandhi assassinated", Event, 4,
            color = CardColor.Purple),
        card(day(1991, Month.JULY, 24), "Economic liberalisation", Milestone, 5,
            "Reforms open up the Indian economy.", color = CardColor.Blue),
        card(day(1998, Month.MAY, 11), "Pokhran-II nuclear tests", Milestone, 3, color = CardColor.Blue),
        card(day(2013, Month.NOVEMBER, 5), "Mangalyaan launched", Milestone, 3,
            "India's first mission to Mars, successful on the first attempt.",
            color = CardColor.Blue, emoji = "\uD83D\uDE80"),
        card(day(2023, Month.AUGUST, 23), "Chandrayaan-3 lands on the Moon", Milestone, 4,
            "First landing near the lunar south pole.",
            color = CardColor.Blue, emoji = "\uD83C\uDF11"),
    )
}

package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import kotlin.math.pow
import kotlin.random.Random

/** What a story on the Memories tab is about (F136), with how many moments it takes to be worth telling. */
enum class StoryKind(internal val least: Int) {
    OnThisDay(1),
    Year(4),
    Month(3),
    Person(2),
    Tag(3),
    Favourites(2),
    Weather(2),
    GreatDays(3),
    LookBack(1),
}

/** One page of a story: a card or a journal entry. */
sealed interface Moment {
    val date: LocalDate
    val images: List<String>
    val key: String

    data class OfCard(val card: Card) : Moment {
        override val date get() = card.firstDay
        override val images get() = card.images
        override val key get() = "card-${card.id}"
    }

    data class OfEntry(val entry: JournalEntry) : Moment {
        override val date get() = entry.date
        override val images get() = entry.images
        override val key get() = "entry-${entry.id}"
    }
}

/** The numbers of a month or a year. They count everything in it, not only the moments that are shown. */
data class Recap(
    val cards: Int,
    val photos: Int,
    val journalDays: Int,
    val moods: Map<Mood, Int>,
    val people: List<Person>,
) {
    /** The mood of the most days. The better one wins a tie. */
    val topMood: Mood? get() = moods.entries.sortedBy { it.key }.maxByOrNull { it.value }?.key
}

/**
 * A story made from what is already on the timeline and in the journal (F135). [name] is the person or
 * the tag, and [month] the month, or January of the year, that a recap is about.
 */
data class Story(
    val kind: StoryKind,
    val id: String,
    val moments: List<Moment>,
    // How many moments there were to choose from.
    val total: Int,
    val name: String = "",
    val month: YearMonth? = null,
    val weather: CardWeather? = null,
    val recap: Recap? = null,
    // Photos for the cover, which other stories leave alone where they can.
    val cover: List<String> = emptyList(),
) {
    /**
     * The same story after [cards] or [entries] changed: edited ones as they are now, and without deleted
     * ones. Null if nothing is left of it.
     */
    fun updated(cards: List<Card>, entries: List<JournalEntry>): Story? {
        val now = moments.mapNotNull { moment ->
            when (moment) {
                is Moment.OfCard -> cards.firstOrNull { it.id == moment.card.id }?.let(Moment::OfCard)
                is Moment.OfEntry -> entries.firstOrNull { it.id == moment.entry.id }?.let(Moment::OfEntry)
            }
        }
        return if (now.isEmpty()) null else copy(moments = now)
    }
}

/**
 * Up to [count] stories for the top of the Memories tab, drawn with [random] (F136). "On this day" comes
 * first, then around New Year the year that is ending or just ended. The rest is a random mix with as many
 * different kinds as there are.
 */
fun buildStories(
    cards: List<Card>,
    entries: List<JournalEntry>,
    people: List<Person>,
    today: LocalDate,
    random: Random,
    count: Int = 7,
): List<Story> {
    val past = cards.filter { it.occurrence == 0 && it.firstDay <= today }
    val journal = entries.filter { it.date <= today }
    val telling = journal.filter { it.text.isNotBlank() || it.images.isNotEmpty() }

    val day = onThisDay(past, telling, today)
    val onThisDay = story(StoryKind.OnThisDay, "day", moments(day.cards, day.entries), random)
        ?.let { it.copy(moments = it.moments.asReversed()) }

    fun yearStory(year: Int): Story? {
        val inYear = past.filter { it.touches(year) }
        val written = journal.filter { it.date.year == year }
        return story(StoryKind.Year, "year-$year", moments(inYear, telling.filter { it.date.year == year }), random)
            ?.copy(month = YearMonth.of(year, 1), recap = recapOf(inYear, written, people))
    }
    val ending = when (today.month) {
        Month.DECEMBER -> today.year
        Month.JANUARY -> today.year - 1
        else -> null
    }

    val first = listOfNotNull(onThisDay, ending?.let(::yearStory)).take(count)
    val pool: Map<StoryKind, List<() -> Story?>> = mapOf(
        StoryKind.Year to (past.map { it.firstDay.year } + telling.map { it.date.year }).distinct()
            .filter { it < today.year && it != ending }.map { year -> { yearStory(year) } },
        StoryKind.Month to run {
            // A card that is only pinned to a year didn't happen in January.
            val dated = past.filter { it.start.precision != DatePrecision.Year }.groupBy { YearMonth.from(it.firstDay) }
            val written = journal.groupBy { YearMonth.from(it.date) }
            (dated.keys + written.keys).map { month ->
                {
                    val inMonth = dated[month].orEmpty()
                    val told = telling.filter { YearMonth.from(it.date) == month }
                    story(StoryKind.Month, "month-$month", moments(inMonth, told), random)
                        ?.copy(month = month, recap = recapOf(inMonth, written[month].orEmpty(), people))
                }
            }
        },
        StoryKind.Person to people.map { person ->
            { story(StoryKind.Person, "person-${person.uid}", moments(storyWith(person, past)), random)?.copy(name = person.name) }
        },
        StoryKind.Tag to past.flatMap { it.tags }.distinct().map { tag ->
            { story(StoryKind.Tag, "tag-$tag", moments(past.filter { tag in it.tags }), random)?.copy(name = tag) }
        },
        StoryKind.Favourites to listOf {
            story(StoryKind.Favourites, "favourites", moments(past.filter { it.favourite }), random)
        },
        StoryKind.Weather to CardWeather.entries.map { weather ->
            { story(StoryKind.Weather, "weather-$weather", moments(past.filter { it.weather == weather }), random)?.copy(weather = weather) }
        },
        StoryKind.GreatDays to listOf {
            story(StoryKind.GreatDays, "great", moments(emptyList(), telling.filter { it.mood == Mood.Great }), random)
        },
        StoryKind.LookBack to listOf {
            story(StoryKind.LookBack, "back", moments(past.filter { it.lastDay < today.minusDays(RECENT_DAYS) }), random)
        },
    )

    val stories = first.toMutableList()
    // One of each kind before a second of any.
    val waiting = pool.values.map { it.shuffled(random).toMutableList() }.shuffled(random)
    while (stories.size < count && waiting.any { it.isNotEmpty() }) {
        for (kind in waiting) {
            if (stories.size == count) break
            while (kind.isNotEmpty()) {
                val next = kind.removeAt(0)() ?: continue
                // The same cards can share a person, a tag and a month. Once is enough.
                if (stories.any { told -> told.moments.map { it.key }.toSet() == next.moments.map { it.key }.toSet() }) continue
                stories += next
                break
            }
        }
    }
    return withCovers(stories)
}

private fun moments(cards: List<Card>, entries: List<JournalEntry> = emptyList()): List<Moment> =
    cards.map(Moment::OfCard) + entries.map(Moment::OfEntry)

/** Picks what a story shows, or null if there is too little to tell. Oldest first. */
private fun story(kind: StoryKind, id: String, moments: List<Moment>, random: Random): Story? {
    if (moments.size < kind.least) return null
    val picked = moments
        // The same weighted draw as for random memories, where photos count too.
        .map { it to random.nextDouble().pow(1.0 / it.weight) }
        .sortedByDescending { it.second }
        .take(MAX_MOMENTS)
        .map { it.first }
        .sortedBy { it.date }
    return Story(kind, id, picked, moments.size)
}

private val Moment.weight: Double
    get() = (if (images.isEmpty()) 0.0 else 3.0) + when (this) {
        is Moment.OfCard -> card.layoutImportance.toDouble()
        is Moment.OfEntry -> if (entry.mood == Mood.Great) 2.0 else 1.0
    }

private fun recapOf(cards: List<Card>, entries: List<JournalEntry>, people: List<Person>): Recap {
    val met = cards.flatMap { it.people }.groupingBy { it }.eachCount()
    return Recap(
        cards = cards.size,
        photos = cards.sumOf { it.images.size } + entries.sumOf { it.images.size },
        journalDays = entries.map { it.date }.distinct().size,
        moods = entries.map { it.date.year }.distinct()
            .flatMap { moodsIn(it, entries).values }.groupingBy { it }.eachCount(),
        people = people.filter { it.uid in met }.sortedByDescending { met.getValue(it.uid) }.take(MAX_PEOPLE),
    )
}

/** Gives each story its cover: a few photos for a recap and one for any other, each used once if possible. */
private fun withCovers(stories: List<Story>): List<Story> {
    val used = HashSet<String>()
    return stories.map { story ->
        // The most important moment has the best photo.
        val photos = story.moments.sortedByDescending { it.weight }.mapNotNull { it.images.firstOrNull() }.distinct()
        val wanted = if (story.recap != null) MAX_COVER else 1
        val cover = photos.sortedBy { it in used }.take(wanted)
        used += cover
        story.copy(cover = cover)
    }
}

private const val MAX_MOMENTS = 8
private const val MAX_PEOPLE = 3
private const val MAX_COVER = 3
private const val RECENT_DAYS = 30L

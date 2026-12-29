package io.github.toaakash.timeline.timeline

import io.github.toaakash.timeline.timeline.CardType.Birthday
import io.github.toaakash.timeline.timeline.CardType.Event
import io.github.toaakash.timeline.timeline.CardType.Milestone
import io.github.toaakash.timeline.timeline.CardType.Phase
import java.time.LocalDate

/**
 * A timeline that ships with the app. [cards] came with it from the start. Each of [laterCards] has a fixed
 * uid, so that a phone which already has the timeline gets just the ones it is missing. [homes] is where the
 * person was, which sets the weather.
 *
 * After its first paragraph, the notes of a card hold details such as the ground, each a paragraph of its own.
 * That way they can be added to the notes of a card that is already on a phone.
 */
data class BuiltInTimeline(
    val timeline: Timeline,
    val cards: List<Card>,
    val laterCards: List<Card> = emptyList(),
    val homes: List<Home> = emptyList(),
)

/**
 * The careers of two Indian cricketers (F125), facts as of December 2026. An innings in a Test, which
 * takes days, is pinned to its month. Every score of 50 or more in [CricketInnings] has a card too, unless
 * it is already one of the main cards. The tags are there to try the filters with.
 */
object CricketTimelines {
    const val KOHLI = "virat-kohli"
    const val DHONI = "ms-dhoni"

    fun all(): List<BuiltInTimeline> = listOf(kohli(), dhoni())

    private const val IPL = "IPL"
    private const val WORLD_TITLE = "World title"
    private const val CAPTAIN = "Captaincy"
    private const val FAMILY = "Family"
    private const val AWARD = "Award"
    private const val INNINGS = "Innings"
    private const val DEBUT = "Debut"
    private const val FAREWELL = "Farewell"
    private const val HUNDRED = "Hundred"
    private const val FIFTY = "Fifty"

    private val COLORS = mapOf(
        IPL to CardColor.Orange, WORLD_TITLE to CardColor.Blue, CAPTAIN to CardColor.Teal, FAMILY to CardColor.Pink,
        AWARD to CardColor.Green, INNINGS to CardColor.Red, DEBUT to CardColor.Green, FAREWELL to CardColor.Purple,
    )

    /** Reads "2011", "2011-04" or "2011-04-02" at the precision it is written in. */
    private fun point(text: String): DatePoint = when (text.length) {
        4 -> DatePoint.of(LocalDate.parse("$text-01-01"), DatePrecision.Year)
        7 -> DatePoint.of(LocalDate.parse("$text-01"), DatePrecision.Month)
        else -> DatePoint.of(LocalDate.parse(text), DatePrecision.Day)
    }

    private class Builder(private val id: String) {
        val cards = ArrayList<Card>()

        /** The innings that a main card is about, as date, format and score. */
        val shown = HashSet<String>()

        fun card(
            date: String,
            title: String,
            tag: String,
            importance: Int,
            notes: String,
            type: CardType = Event,
            end: String? = null,
            emoji: String? = null,
            innings: String? = null,
        ) {
            innings?.let(shown::add)
            cards += Card(
                timelineId = id, title = title, start = point(date), end = end?.let(::point), type = type,
                importance = importance, notes = notes, color = COLORS.getValue(tag),
                tags = (listOf(tag) + innings?.split(' ')?.let { inningsTags(it[1], it[2]) }.orEmpty()).distinct(), emoji = emoji,
                repeatsYearly = type.usuallyRepeats,
            )
        }
    }

    private fun build(
        id: String,
        name: String,
        born: String,
        position: Int,
        innings: String,
        places: String,
        fill: Builder.() -> Unit,
    ): BuiltInTimeline {
        val main = Builder(id).apply(fill)
        return BuiltInTimeline(
            Timeline(id = id, name = name, start = LocalDate.parse(born), position = position),
            main.cards,
            innings.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { inningsCard(id, it, main.shown) },
            CricketPlaces.homes(id, places),
        )
    }

    private fun isHundred(score: String) = score.trimEnd('*').toInt() >= 100

    private fun inningsTags(format: String, score: String) = listOf(if (isHundred(score)) HUNDRED else FIFTY, format)

    /** A card for one line of [CricketInnings], or null if a main card already shows it. */
    private fun inningsCard(id: String, line: String, shown: Set<String>): Card? {
        val (date, format, score, opponent, city) = line.split('|')
        val ground = line.substringAfterLast('|')
        if ("$date $format $score" in shown) return null
        val runs = if (score.endsWith('*')) "${score.dropLast(1)} not out" else score
        return Card(
            timelineId = id,
            title = "$runs v $opponent",
            start = point(date),
            importance = if (isHundred(score)) 2 else 1,
            notes = when (format) {
                "Test" -> "In the Test that began on this day in $city."
                "ODI" -> "One-day international in $city."
                "T20I" -> "T20 international in $city."
                else -> "IPL match in $city."
            } + "\n\nGround: $ground",
            color = if (isHundred(score)) CardColor.Red else CardColor.Default,
            tags = inningsTags(format, score),
            uid = "$id-$date-$format-${score.replace("*", "no")}",
        )
    }

    private fun kohli() = build(KOHLI, "Virat Kohli", "1988-11-05", 1, CricketInnings.KOHLI, CricketPlaces.KOHLI) {
        card("1988-11-05", "Virat Kohli born", FAMILY, 5, "Born in Delhi.", Birthday, emoji = "🎂")
        card("2008-03-02", "Under-19 World Cup", WORLD_TITLE, 4,
            "Captained India to the title in Kuala Lumpur.", Milestone, emoji = "🏆")
        card("2008", "Joins Royal Challengers Bangalore", IPL, 2,
            "He has played every IPL season for the same team since the first.")
        card("2008-08-18", "ODI debut", DEBUT, 3, "Against Sri Lanka in Dambulla.", emoji = "🏏")
        card("2009-12-24", "First ODI century", INNINGS, 3, "107 against Sri Lanka in Kolkata.",
            innings = "2009-12-24 ODI 107")
        card("2010-06-12", "T20 international debut", DEBUT, 2, "Against Zimbabwe in Harare.")
        card("2011-04-02", "Wins the World Cup", WORLD_TITLE, 5,
            "India beat Sri Lanka in the final in Mumbai.", Milestone, emoji = "🏆")
        card("2011-06-20", "Test debut", DEBUT, 3, "Against West Indies in Kingston, Jamaica.")
        card("2012-01", "First Test century", INNINGS, 3, "116 against Australia in Adelaide.",
            innings = "2012-01-24 Test 116")
        card("2012-03-18", "183 against Pakistan", INNINGS, 4,
            "His highest ODI score, in a chase at the Asia Cup in Mirpur.", emoji = "🔥",
            innings = "2012-03-18 ODI 183")
        card("2013-06-23", "Wins the Champions Trophy", WORLD_TITLE, 4,
            "India beat England in the final in Birmingham.", Milestone, emoji = "🏆")
        card("2014-12-09", "First Test as captain", CAPTAIN, 3,
            "Made 115 and 141 against Australia in Adelaide, standing in for MS Dhoni.")
        card("2014-12", "India's Test captain", CAPTAIN, 3,
            "Led India in 68 Tests and won 40 of them, more than any Indian captain before him.",
            Phase, end = "2022-01-15")
        card("2016", "973 runs in one IPL season", IPL, 4, "A record for a single season, with four centuries.")
        card("2017-01", "Captain in all formats", CAPTAIN, 3, "Takes over the one-day and T20 teams from MS Dhoni.")
        card("2017-12-11", "Marries Anushka Sharma", FAMILY, 4, "The wedding was in Italy.", Milestone, emoji = "💍")
        card("2018-09-25", "Khel Ratna", AWARD, 3, "India's highest sporting honour.", emoji = "🎖️")
        card("2019-01-07", "First Test series win in Australia", CAPTAIN, 4,
            "India's first in more than 70 years of touring there.", Milestone)
        card("2019-10", "254 not out", INNINGS, 3, "His highest Test score, against South Africa in Pune.",
            innings = "2019-10-10 Test 254*")
        card("2021-01-11", "Becomes a father", FAMILY, 4, "His daughter is born.", emoji = "👶")
        card("2022-01-15", "Steps down as Test captain", CAPTAIN, 3, "After seven years in the role.")
        card("2022-09-08", "Century number 71", INNINGS, 3,
            "122 not out against Afghanistan in Dubai. It was his first century in almost three years and his only one in T20 internationals.",
            innings = "2022-09-08 T20I 122*")
        card("2022-10-23", "82 not out in Melbourne", INNINGS, 4,
            "Beats Pakistan off the last ball at the T20 World Cup.", emoji = "🔥",
            innings = "2022-10-23 T20I 82*")
        card("2023-11-15", "50th ODI century", INNINGS, 5,
            "117 against New Zealand in the World Cup semi-final in Mumbai. He passes Sachin Tendulkar's 49.",
            Milestone, emoji = "👑", innings = "2023-11-15 ODI 117")
        card("2024-02-15", "Becomes a father again", FAMILY, 3, "His son is born.", emoji = "👶")
        card("2024-06-29", "Wins the T20 World Cup", WORLD_TITLE, 5,
            "Player of the match in the final against South Africa with 76. He then retires from T20 internationals.",
            Milestone, emoji = "🏆", innings = "2024-06-29 T20I 76")
        card("2025-03-09", "Wins the Champions Trophy again", WORLD_TITLE, 4,
            "India beat New Zealand in the final in Dubai.", Milestone, emoji = "🏆")
        card("2025-05-12", "Retires from Tests", FAREWELL, 5, "123 Tests, 9,230 runs and 30 centuries.", Milestone)
        card("2025-06-03", "First IPL title", IPL, 5,
            "Royal Challengers Bengaluru beat Punjab Kings in his 18th season.", Milestone, emoji = "🏆")
        card("2026-05-31", "Second IPL title in a row", IPL, 4,
            "75 not out and player of the match in the final against Gujarat Titans.", Milestone, emoji = "🏆",
            innings = "2026-05-31 IPL 75*")
        card("2026-09-27", "15,000 ODI runs", INNINGS, 4,
            "The second player to get there, after Sachin Tendulkar. He makes 139 not out against West Indies.",
            Milestone, innings = "2026-09-27 ODI 139*")
    }

    private fun dhoni() = build(DHONI, "MS Dhoni", "1981-07-07", 2, CricketInnings.DHONI, CricketPlaces.DHONI) {
        card("1981-07-07", "MS Dhoni born", FAMILY, 5, "Born in Ranchi.", Birthday, emoji = "🎂")
        card("2001", "Railway ticket examiner", DEBUT, 2,
            "Worked at Kharagpur station while playing for the railways.", Phase, end = "2003", emoji = "🚆")
        card("2004-12-23", "ODI debut", DEBUT, 3, "Run out for 0 against Bangladesh in Chittagong.", emoji = "🏏")
        card("2005-04-05", "148 against Pakistan", INNINGS, 4,
            "His first international century, in Visakhapatnam.", emoji = "🔥",
            innings = "2005-04-05 ODI 148")
        card("2005-10-31", "183 not out", INNINGS, 4, "His highest ODI score, in a chase against Sri Lanka in Jaipur.",
            innings = "2005-10-31 ODI 183*")
        card("2005-12-02", "Test debut", DEBUT, 3, "Against Sri Lanka in Chennai.")
        card("2006-12-01", "T20 international debut", DEBUT, 2, "Against South Africa in Johannesburg.")
        card("2007-09", "India's captain", CAPTAIN, 3,
            "In T20 and one-day cricket until January 2017, and in Tests from 2008 to 2014.",
            Phase, end = "2017-01-04")
        card("2007-09-24", "Wins the first World Twenty20", WORLD_TITLE, 5,
            "India beat Pakistan by five runs in the final in Johannesburg.", Milestone, emoji = "🏆")
        card("2008", "Joins Chennai Super Kings", IPL, 3, "Captain from the first IPL season.")
        card("2009-12-06", "India number one in Tests", CAPTAIN, 4, "For the first time, with him as captain.", Milestone)
        card("2010-04-25", "First IPL title", IPL, 4,
            "Chennai Super Kings beat Mumbai Indians in the final.", Milestone, emoji = "🏆")
        card("2010-07-04", "Marries Sakshi", FAMILY, 4, "The wedding was in Dehradun.", Milestone, emoji = "💍")
        card("2011-04-02", "Wins the World Cup", WORLD_TITLE, 5,
            "91 not out in the final against Sri Lanka in Mumbai, finished with a six.", Milestone, emoji = "🏆",
            innings = "2011-04-02 ODI 91*")
        card("2011-05-28", "Second IPL title", IPL, 3, "Chennai Super Kings beat Royal Challengers Bangalore.",
            Milestone, emoji = "🏆")
        card("2011-11", "Honorary Lieutenant Colonel", AWARD, 3, "In the Territorial Army.", emoji = "🎖️")
        card("2013-02", "224 against Australia", INNINGS, 3, "His highest Test score, in Chennai.",
            innings = "2013-02-22 Test 224")
        card("2013-06-23", "Wins the Champions Trophy", WORLD_TITLE, 5,
            "The first captain to win all three of the ICC's limited-overs titles.", Milestone, emoji = "🏆")
        card("2014-12-30", "Retires from Tests", FAREWELL, 4, "After the third Test in Melbourne. He played 90.", Milestone)
        card("2015-02-06", "Becomes a father", FAMILY, 4, "His daughter is born.", emoji = "👶")
        card("2017-01-04", "Steps down as captain", CAPTAIN, 3, "Virat Kohli takes over the one-day and T20 teams.")
        card("2018-04-02", "Padma Bhushan", AWARD, 3, "India's third-highest civilian award.", emoji = "🎖️")
        card("2018-05-27", "Third IPL title", IPL, 4,
            "Chennai Super Kings beat Sunrisers Hyderabad in the year they return from a two-year suspension.",
            Milestone, emoji = "🏆")
        card("2019-07-10", "Last match for India", FAREWELL, 4,
            "Run out for 50 in the World Cup semi-final against New Zealand in Manchester.",
            innings = "2019-07-09 ODI 50")
        card("2020-08-15", "Retires from international cricket", FAREWELL, 5,
            "350 ODIs, 90 Tests and 98 T20 internationals.", Milestone)
        card("2021-10-15", "Fourth IPL title", IPL, 3, "Chennai Super Kings beat Kolkata Knight Riders in Dubai.",
            Milestone, emoji = "🏆")
        card("2023-05-29", "Fifth IPL title", IPL, 4,
            "Beats Gujarat Titans off the last ball, after rain moved the final to its reserve day. It ended past midnight.",
            Milestone, emoji = "🏆")
        card("2025-06-09", "ICC Hall of Fame", AWARD, 4, "Inducted at a ceremony in London.", emoji = "⭐")
        card("2026-11-17", "Retires from the IPL", FAREWELL, 5,
            "278 matches, 5,439 runs and five titles. He stays with Chennai Super Kings as team mentor.", Milestone)
    }
}

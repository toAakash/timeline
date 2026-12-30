package io.github.toaakash.timeline.timeline

/**
 * What connects the timelines of Virat Kohli, MS Dhoni and the Indian men's team (F157). The three are an example
 * of profiles that point to timelines, of cards tagged with people, and of moments seen from more than one side.
 */
internal object CricketConnections {
    /**
     * International matches that both men played in and at least one of them made 50 or more, by the day they began.
     * From Cricsheet (cricsheet.org), like [CricketInnings].
     */
    private val PLAYED_TOGETHER = mapOf(
        "Test" to """
            2011-07-06 2011-11-22 2012-01-03 2012-01-13 2012-08-23 2012-08-31 2012-12-05 2012-12-13 2013-02-22
            2013-03-14 2013-11-14 2013-12-18 2014-02-06 2014-02-14 2014-07-09 2014-07-27 2014-08-07 2014-08-15
            2014-12-26
        """,
        "ODI" to """
            2008-08-24 2008-08-27 2009-09-14 2009-09-30 2009-12-15 2009-12-18 2010-01-07 2010-01-10 2010-01-11
            2010-02-24 2010-02-27 2010-06-19 2010-08-28 2010-10-20 2011-01-12 2011-01-21 2011-02-19 2011-03-20
            2011-04-02 2011-09-03 2011-09-09 2011-09-11 2011-09-16 2011-10-14 2011-10-17 2011-10-23 2011-10-25
            2012-02-08 2012-02-14 2012-02-19 2012-02-28 2012-03-13 2012-03-16 2012-03-18 2012-07-21 2012-07-31
            2012-08-04 2012-12-30 2013-01-03 2013-01-15 2013-01-19 2013-06-20 2013-10-13 2013-10-16 2013-10-19
            2013-10-30 2013-11-02 2013-11-21 2013-11-24 2013-12-05 2014-01-19 2014-01-22 2014-01-25 2014-01-28
            2014-01-31 2014-08-27 2014-10-11 2014-10-17 2015-02-15 2015-03-14 2015-03-26 2015-06-24 2015-10-14
            2015-10-18 2015-10-22 2016-01-12 2016-01-15 2016-01-17 2016-01-20 2016-10-16 2016-10-23 2016-10-29
            2017-01-15 2017-01-19 2017-01-22 2017-06-04 2017-06-08 2017-06-11 2017-06-15 2017-06-25 2017-06-30
            2017-07-02 2017-07-06 2017-08-20 2017-08-27 2017-08-31 2017-09-03 2017-09-17 2017-09-21 2017-10-22
            2017-10-29 2018-02-01 2018-02-07 2018-02-10 2018-02-16 2018-07-12 2018-07-17 2018-10-21 2018-10-24
            2018-10-27 2019-01-12 2019-01-15 2019-01-18 2019-03-02 2019-03-05 2019-03-08 2019-06-09 2019-06-16
            2019-06-27 2019-06-30 2019-07-09
        """,
        "T20I" to """
            2012-08-07 2012-09-11 2012-09-30 2014-03-23 2014-03-28 2014-04-04 2014-04-06 2014-09-07 2016-01-26
            2016-01-29 2016-01-31 2016-03-01 2016-03-19 2016-03-27 2016-03-31 2017-02-01 2017-09-06 2017-11-04
            2018-02-21 2019-02-27
        """,
    )

    private val together: Set<String> =
        PLAYED_TOGETHER.flatMap { (format, dates) -> dates.trim().split(Regex("\\s+")).map { "$it $format" } }.toSet()

    /** Whether both played in the match of [format] that began on [date]. */
    fun playedTogether(date: String, format: String): Boolean = "$date $format" in together

    /**
     * The same moment on up to three timelines, as titles of main cards: Kohli's, Dhoni's and the team's. The cards
     * are linked to each other, and each is tagged with the owners of the others.
     */
    private val MOMENTS = """
        ODI debut||Virat Kohli's debut
        |ODI debut|MS Dhoni's debut
        |T20 international debut|First T20 international
        |India's captain|MS Dhoni captains India
        |Wins the first World Twenty20|Wins the first World Twenty20
        |India number one in Tests|Number one in Tests
        Wins the World Cup|Wins the World Cup|Wins the World Cup again
        Wins the Champions Trophy|Wins the Champions Trophy|Wins the Champions Trophy
        India's Test captain||Virat Kohli captains the Test team
        Captain in all formats|Steps down as captain|Dhoni hands over to Kohli
        First Test series win in Australia||First Test series win in Australia
        |Last match for India|World Cup semi-final in Manchester
        |Retires from international cricket|MS Dhoni retires
        82 not out in Melbourne||The chase in Melbourne
        Wins the T20 World Cup||Wins the T20 World Cup again
        Wins the Champions Trophy again||Third Champions Trophy
        Retires from Tests||Virat Kohli retires from Tests
    """.trimIndent().lines().map { it.split('|') }

    /** Main cards that are tagged with more people than their moment says: owner, title, then who. */
    private val TAGS = """
        K|First ODI century|T
        K|T20 international debut|T
        K|Test debut|T D
        K|First Test century|T
        K|183 against Pakistan|T D
        K|First Test as captain|T D
        K|254 not out|T
        K|Steps down as Test captain|T
        K|Century number 71|T
        K|50th ODI century|T
        K|15,000 ODI runs|T
        K|ODI debut|D
        D|148 against Pakistan|T
        D|183 not out|T
        D|Test debut|T
        D|224 against Australia|T K
        D|Retires from Tests|T K
        D|Last match for India|K
        T|Virat Kohli's debut|D
        T|World Cup semi-final in Manchester|K
        T|Sachin Tendulkar's last match|K D
        T|Seventh Asia Cup|D
        T|First day-night Test at home|K
        T|First World Test Championship final|K
        T|World Cup final at home|K
    """.trimIndent().lines().map { it.split('|') }

    private val OWNERS = mapOf("K" to CricketTimelines.KOHLI, "D" to CricketTimelines.DHONI, "T" to CricketTimelines.TEAM)

    /** [all] three timelines with their tags and links filled in. */
    fun connect(all: List<BuiltInTimeline>): List<BuiltInTimeline> {
        val main = all.associate { entry -> entry.timeline.id to entry.cards.associateBy { it.title } }
        fun uid(owner: String, title: String) = main.getValue(owner).getValue(title).uid
        val people = HashMap<String, MutableSet<String>>()
        val links = HashMap<String, MutableSet<String>>()
        MOMENTS.forEach { titles ->
            val sides = OWNERS.values.zip(titles).filter { it.second.isNotEmpty() }
            sides.forEach { (owner, title) ->
                val others = sides.filter { it.first != owner }
                people.getOrPut(uid(owner, title), ::sortedSetOf) += others.map { it.first }
                links.getOrPut(uid(owner, title), ::sortedSetOf) += others.map { uid(it.first, it.second) }
            }
        }
        TAGS.forEach { (owner, title, who) ->
            people.getOrPut(uid(OWNERS.getValue(owner), title), ::sortedSetOf) += who.split(' ').map(OWNERS::getValue)
        }
        // Scores of both in one match are the same moment too.
        val innings = all.flatMap { it.laterCards }.filter { it.people.size > 1 }
            .groupBy { it.start.date to it.tags.last() }
            .filterValues { cards -> cards.map { it.timelineId }.distinct().size > 1 }
        innings.values.forEach { cards ->
            cards.forEach { card -> links.getOrPut(card.uid, ::sortedSetOf) += cards.map { it.uid } - card.uid }
        }
        fun Card.connected() = copy(
            people = (this.people + people[uid].orEmpty()).distinct(),
            links = (this.links + links[uid].orEmpty()).distinct(),
        )
        return all.map { entry ->
            entry.copy(cards = entry.cards.map { it.connected() }, laterCards = entry.laterCards.map { it.connected() })
        }
    }
}

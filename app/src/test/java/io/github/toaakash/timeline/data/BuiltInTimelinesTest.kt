package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.BuiltInTimeline
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.CricketTimelines
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.SeasonTable
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.firstDay
import io.github.toaakash.timeline.timeline.homeAt
import io.github.toaakash.timeline.timeline.lastDay
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cricketers' timelines and how they reach new and existing phones (F125). */
class BuiltInTimelinesTest {
    private val dao = FakeTimelineDao()
    private val repository = TimelineRepository(dao, { LegacyPrefs.Snapshot(emptyList(), emptyMap(), null) }, { 1L })
    private val ids = setOf(CricketTimelines.KOHLI, CricketTimelines.DHONI, CricketTimelines.TEAM)

    private val TEAM_NAME = CricketTimelines.all().last().timeline.name

    private suspend fun names() = repository.timelines.first().map { it.name }

    @Test
    fun `every card is complete and valid`() {
        CricketTimelines.all().forEach { (timeline, main, later, homes) ->
            val cards = main + later
            assertTrue(main.size > 25)
            assertTrue(cards.all { it.timelineId == timeline.id && it.notes != null && it.title.isNotBlank() })
            assertTrue(cards.all { it.importance in Card.MIN_IMPORTANCE..Card.MAX_IMPORTANCE })
            assertTrue(cards.all { it.firstDay <= it.lastDay && it.firstDay >= timeline.start })
            assertTrue(cards.all { it == it.withValidFields() })
            if (timeline.kind == ProfileKind.Person) {
                val birth = cards.single { it.type == CardType.Birthday }
                assertEquals(timeline.start, birth.start.date)
                assertTrue(birth.repeatsYearly)
            }
            assertEquals(main.size, main.map { it.title }.distinct().size)
            assertEquals(later.size, later.map { it.uid }.distinct().size)
            assertEquals(timeline.start, homes.first().start)
            assertEquals(homes.map { it.start }.distinct().sorted(), homes.map { it.start })
            assertTrue(homes.zipWithNext().all { (a, b) -> a.country != b.country })
            assertTrue(homes.all { SeasonTable.country(it.country) != null })
        }
    }

    /** How many cards have both the tag for the score and the one for the format. */
    private fun BuiltInTimeline.count(score: String, format: String) =
        (cards + laterCards).count { score in it.tags && format in it.tags }

    @Test
    fun `the innings add up to the career totals`() {
        val (kohli, dhoni) = CricketTimelines.all()
        val formats = listOf("Test", "ODI", "T20I", "IPL")
        assertEquals(listOf(30, 57, 1, 9), formats.map { kohli.count("Hundred", it) })
        assertEquals(listOf(6, 10, 0, 0), formats.map { dhoni.count("Hundred", it) })
        assertEquals(listOf(31, 80, 38, 68), formats.map { kohli.count("Fifty", it) })
        assertEquals(listOf(33, 73, 2, 24), formats.map { dhoni.count("Fifty", it) })
    }

    /** The timelines as the first build had them. */
    private val firstBuild = CricketTimelines.all().map { it.copy(laterCards = emptyList()) }

    @Test
    fun `a phone that has the timelines gets only the new cards, once`() = runBlocking {
        val added = repository.addBuiltIns(emptySet(), firstBuild)
        val before = repository.allCards.first()
        repository.deleteCard(before.first().id)
        val now = repository.addBuiltIns(added)
        val after = repository.allCards.first()
        assertEquals(before.size - 1 + CricketTimelines.all().sumOf { it.laterCards.size }, after.size)
        repository.deleteCard(after.last().id)
        repository.addBuiltIns(now)
        assertEquals(after.size - 1, repository.allCards.first().size)
    }

    @Test
    fun `a deleted timeline gets no new cards`() = runBlocking {
        val added = repository.addBuiltIns(emptySet(), firstBuild)
        repository.deleteTimeline(CricketTimelines.KOHLI)
        repository.addBuiltIns(added)
        assertTrue(repository.allCards.first().none { it.timelineId == CricketTimelines.KOHLI })
    }

    @Test
    fun `homes follow the tours`() {
        val (kohli, dhoni) = CricketTimelines.all()
        fun BuiltInTimeline.on(date: String) = homeAt(homes, LocalDate.parse(date))?.country
        // A week before and after a tour, and home in between.
        assertEquals("AU", kohli.on("2014-12-02"))
        assertEquals("IN", kohli.on("2014-11-30"))
        assertEquals("GB", dhoni.on("2019-07-17"))
        assertEquals("IN", dhoni.on("2019-07-18"))
        // Kohli is in London between trips from 2024.
        assertEquals("GB", kohli.on("2025-08-01"))
        assertEquals("IN", dhoni.on("2025-08-01"))
        // Every innings is in the right country for its city.
        val abroad = mapOf("Adelaide" to "AU", "London" to "GB", "Mirpur" to "BD", "Dubai" to "AE", "Mumbai" to "IN")
        listOf(kohli, dhoni).forEach { all ->
            all.laterCards.forEach { card ->
                abroad.entries.firstOrNull { "in ${it.key}." in card.notes.orEmpty() }
                    ?.let { assertEquals(card.title, it.value, homeAt(all.homes, card.start.date)?.country) }
            }
        }
    }

    @Test
    fun `cards that are already here get the new details once`() = runBlocking {
        val old = CricketTimelines.all().map { entry ->
            entry.copy(
                laterCards = entry.laterCards.map { it.copy(notes = it.notes?.substringBefore("\n\n")) },
                cards = entry.cards.map { it.copy(notes = it.notes?.substringBefore("\n\n"), tags = it.tags.take(1)) },
                homes = emptyList(),
            )
        }
        val added = repository.addBuiltIns(emptySet(), old).filter { '/' !in it }.toSet()
        val mine = repository.allCards.first().first { it.title == "50 v Afghanistan" }
        repository.updateCard(mine.copy(notes = "I saw this one."))
        val now = repository.addBuiltIns(added)
        val cards = repository.allCards.first()
        assertEquals("I saw this one.\n\nGround: R. Premadasa Stadium", cards.single { it.id == mine.id }.notes?.lines()?.take(3)?.joinToString("\n"))
        assertTrue("Hundred" in cards.single { it.title == "First ODI century" }.tags)
        assertEquals(CricketTimelines.all().first().homes.size, repository.homes(CricketTimelines.KOHLI).first().size)
        repository.addBuiltIns(now)
        assertEquals(cards, repository.allCards.first())
    }

    @Test
    fun `homes that the user set up stay`() = runBlocking {
        val added = repository.addBuiltIns(emptySet(), firstBuild.map { it.copy(homes = emptyList()) }).filter { '/' !in it }.toSet()
        repository.saveHome(Home(timelineId = CricketTimelines.DHONI, country = "NP", start = LocalDate.of(1981, 7, 7)))
        repository.addBuiltIns(added)
        assertEquals(listOf("NP"), repository.homes(CricketTimelines.DHONI).first().map { it.country })
    }

    @Test
    fun `both won the 2011 World Cup on the same day`() {
        val days = CricketTimelines.all().take(2).map { all -> all.cards.single { it.title == "Wins the World Cup" }.start.date }
        assertEquals(List(2) { LocalDate.of(2011, 4, 2) }, days)
    }

    @Test
    fun `a new phone gets them after India`() = runBlocking {
        repository.seedIfEmpty()
        assertTrue(repository.addBuiltIns(emptySet()).containsAll(ids))
        assertEquals(listOf("India", "Virat Kohli", "MS Dhoni", TEAM_NAME), names())
        assertTrue(repository.allCards.first().all { it.uid.isNotEmpty() })
    }

    @Test
    fun `an existing phone gets them once, after the user's own`() = runBlocking {
        dao.upsertTimeline(Timeline("mine", "My life", LocalDate.of(1990, 1, 1), position = 4).toEntity())
        val added = repository.addBuiltIns(emptySet())
        val cards = repository.allCards.first().size
        // Once with the note lost, as if the app was closed in between.
        repository.addBuiltIns(emptySet())
        repository.addBuiltIns(added)
        assertEquals(listOf("My life", "Virat Kohli", "MS Dhoni", TEAM_NAME), names())
        assertEquals(cards, repository.allCards.first().size)
    }

    @Test
    fun `one that was deleted stays away`() = runBlocking {
        val added = repository.addBuiltIns(emptySet())
        repository.deleteTimeline(CricketTimelines.KOHLI)
        assertEquals(added, repository.addBuiltIns(added))
        assertEquals(listOf("MS Dhoni", TEAM_NAME), names())
    }

    @Test
    fun `India gets its weather once, unless it has a home`() = runBlocking {
        repository.seedIfEmpty()
        val added = repository.addBuiltIns(emptySet())
        val home = repository.homes("india").first().single()
        assertEquals("IN", home.country)
        repository.deleteHome(home.id)
        repository.addBuiltIns(added)
        assertTrue(repository.homes("india").first().isEmpty())
    }

    /** People by name on the card with [title] of a timeline. */
    private suspend fun tagged(timelineId: String, title: String): Set<String> {
        val names = repository.peopleNow().associate { it.uid to it.name }
        return repository.allCards.first().single { it.timelineId == timelineId && it.title == title }.people.map { names.getValue(it) }.toSet()
    }

    @Test
    fun `the three cricket timelines are connected`() = runBlocking {
        repository.addBuiltIns(emptySet())
        repository.assignProfileIds()
        val timelines = repository.timelinesNow().associateBy { it.id }
        val people = repository.peopleNow()
        ids.forEach { id -> assertTrue(people.any { it.profileId == timelines.getValue(id).profileId }) }
        assertEquals(setOf("MS Dhoni", TEAM_NAME), tagged(CricketTimelines.KOHLI, "Wins the World Cup"))
        assertEquals(setOf("Virat Kohli", TEAM_NAME), tagged(CricketTimelines.DHONI, "Wins the World Cup"))
        assertEquals(setOf("Virat Kohli", "MS Dhoni"), tagged(CricketTimelines.TEAM, "Wins the World Cup again"))
        val cards = repository.allCards.first().associateBy { it.uid }
        val final = cards.values.single { it.title == "Wins the World Cup again" }
        assertEquals(setOf(CricketTimelines.KOHLI, CricketTimelines.DHONI), final.links.map { cards.getValue(it).timelineId }.toSet())
        // Nobody is tagged on their own timeline, and links lead somewhere.
        val owners = people.associate { person -> person.uid to timelines.values.firstOrNull { it.profileId == person.profileId }?.id }
        assertTrue(cards.values.all { card -> card.people.none { owners[it] == card.timelineId } && card.links.all { it in cards } })
        assertTrue(repository.relations.first().any { it.timelineId == CricketTimelines.TEAM })
    }

    @Test
    fun `a phone from 1_0_3 gets the team and the tags, and its own person called Dhoni is used`() = runBlocking {
        val two = CricketTimelines.all().take(2).map { entry ->
            entry.copy(cards = entry.cards.map { it.copy(uid = "", people = emptyList(), links = emptyList()) }, laterCards = entry.laterCards.map { it.copy(people = emptyList(), links = emptyList()) }, relations = emptyList())
        }
        val added = repository.addBuiltIns(emptySet(), two, emptyList()).filterNot { it.startsWith("cricket/") }.toSet()
        repository.savePerson(Person("mine", "ms dhoni", note = "Thala"))
        val before = repository.allCards.first().size
        val now = repository.addBuiltIns(added)
        val team = CricketTimelines.all().last()
        assertEquals(before + team.cards.size + team.laterCards.size, repository.allCards.first().size)
        val dhoni = repository.peopleNow().single { it.name.equals("MS Dhoni", ignoreCase = true) }
        assertEquals("mine" to "Thala", dhoni.uid to dhoni.note)
        assertEquals(setOf("ms dhoni", TEAM_NAME), tagged(CricketTimelines.KOHLI, "Wins the World Cup"))
        // Untagged by the user, it stays untagged.
        val card = repository.allCards.first().single { it.timelineId == CricketTimelines.KOHLI && it.title == "Wins the World Cup" }
        repository.updateCard(card.copy(people = emptyList()))
        repository.addBuiltIns(now)
        assertTrue(tagged(CricketTimelines.KOHLI, "Wins the World Cup").isEmpty())
    }
}

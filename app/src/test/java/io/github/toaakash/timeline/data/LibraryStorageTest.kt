package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardFilter
import io.github.toaakash.timeline.timeline.CardType
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.JournalEntry
import io.github.toaakash.timeline.timeline.Mood
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.Reminder
import io.github.toaakash.timeline.timeline.SavedFilter
import io.github.toaakash.timeline.timeline.Timeline
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Links, people, journal, filters and trash in storage and in bundles (F75, F93–F105). */
class LibraryStorageTest {
    private val dao = FakeTimelineDao()
    private var time = 1_000L
    private val repository = TimelineRepository(dao, { LegacyPrefs.Snapshot(emptyList(), emptyMap(), null) }, { time })
    private val date = LocalDate.of(2020, 6, 1)

    private fun card(title: String, timelineId: String = "t") = Card(timelineId = timelineId, title = title, start = DatePoint(date, DatePrecision.Day))
    private suspend fun addTimeline(id: String) = dao.upsertTimeline(Timeline(id, id, date).toEntity())
    private suspend fun all() = repository.allCards.first()
    private suspend fun named(title: String) = all().single { it.title == title }

    @Test
    fun `every new field survives storage and the bundle`() {
        val card = card("A").copy(
            uid = "u", type = CardType.Birthday, repeatsYearly = true, reminder = Reminder(7, LocalTime.of(20, 15)),
            links = listOf("x", "y"), people = listOf("p"), images = listOf("a.jpg"), voiceNotes = listOf("v.m4a"), favourite = true,
        )
        assertEquals(card, card.toEntity().toDomain())
        assertEquals(card, card.toBundle().toCard("t"))
        val entry = JournalEntry(0, "e", date, "Text", Mood.Low, "Why?", listOf("a.jpg"), listOf("v.m4a"), 1, 2)
        assertEquals(entry, entry.toEntity().toDomain())
        assertEquals(entry, entry.toBundle().toEntry())
        val filter = CardFilter(setOf(CardType.Phase), setOf("a, b"), setOf("p"), repeating = true)
        assertEquals(filter, parseFilter(filter.encode()))
    }

    @Test
    fun `100 photos fit on a card`() {
        val images = List(100) { "$it.jpg" }
        assertEquals(images, card("A").copy(images = images).toEntity().toDomain().images)
    }

    @Test
    fun `taking a link off either card removes it`() = runBlocking {
        addTimeline("t")
        repository.addCard(card("B"))
        repository.addCard(card("A").copy(links = listOf(named("B").uid)))
        repository.updateCard(named("B").copy(title = "B2"))
        assertTrue(named("A").links.isEmpty())
    }

    @Test
    fun `the trash can be restored from until its days are over`() = runBlocking {
        addTimeline("t")
        val id = repository.addCard(card("A").copy(images = listOf("a.jpg")))
        repository.saveEntry(JournalEntry(date = date, text = "Hi"))
        repository.trashCard(id)
        repository.trashEntry(repository.journal.first().single().id)
        assertTrue(all().isEmpty() && repository.cards("t").first().isEmpty() && repository.journal.first().isEmpty())
        assertEquals(setOf("a.jpg"), repository.imagesInUse())
        repository.restoreCard(id)
        assertEquals("A", all().single().title)
        repository.trashCard(id)
        time += 30L * 86_400_000L
        repository.purgeTrash()
        assertEquals(1, repository.deletedCards.first().size)
        time += 1
        repository.purgeTrash()
        assertTrue(repository.deletedCards.first().isEmpty() && repository.deletedEntries.first().isEmpty())
        assertTrue(repository.imagesInUse().isEmpty())
    }

    @Test
    fun `a removed person is taken off every card`() = runBlocking {
        addTimeline("t")
        repository.savePerson(Person("p", "Asha"))
        repository.addCard(card("A").copy(people = listOf("p", "q")))
        repository.deletePerson("p")
        assertEquals(listOf("q"), named("A").people)
        assertTrue(repository.people.first().isEmpty())
    }

    private suspend fun fill() {
        addTimeline("t")
        addTimeline("other")
        repository.savePerson(Person("p", "Asha"))
        repository.savePerson(Person("q", "Ben"))
        repository.addCard(card("B").copy(people = listOf("p"), images = listOf("a.jpg", "gone.jpg")))
        repository.addCard(card("A").copy(links = listOf(named("B").uid)))
        repository.addCard(card("O", "other").copy(people = listOf("q")))
        repository.addCard(card("Deleted"))
        repository.trashCard(named("Deleted").id)
        repository.saveEntry(JournalEntry(date = date, text = "Secret", images = listOf("j.jpg")))
        repository.saveFilter(SavedFilter(name = "Trips", filter = CardFilter(tags = setOf("trip"))))
    }

    @Test
    fun `one timeline's export leaves out the journal, filters, trash and other people`() = runBlocking {
        fill()
        val file = TimelineBundle.decode(repository.exportBundle(listOf("t"), 0L))
        assertEquals(setOf("A", "B"), file.timelines.single().cards.map { it.title }.toSet())
        assertEquals(listOf("Asha"), file.people.map { it.name })
        assertTrue(file.journal.isEmpty() && file.savedFilters.isEmpty())
        assertEquals(setOf("a.jpg", "gone.jpg"), TimelineBundle.images(file))
        assertEquals(1, TimelineBundle.decode(repository.exportBundle(null, 0L)).journal.size)
    }

    @Test
    fun `everything arrives on a new phone`() = runBlocking {
        fill()
        val file = TimelineBundle.decode(repository.exportBundle(null, 0L))
        val fresh = TimelineRepository(FakeTimelineDao(), { LegacyPrefs.Snapshot(emptyList(), emptyMap(), null) }, { 5L })
        fresh.applyImport(file, ImportConflict.KeepBoth, mapOf("a.jpg" to "new.jpg", "j.jpg" to "new2.jpg"))
        val cards = fresh.allCards.first()
        val b = cards.single { it.title == "B" }
        assertEquals(listOf(b.uid), cards.single { it.title == "A" }.links)
        assertEquals(listOf("new.jpg"), b.images)
        assertEquals(listOf("p"), b.people)
        assertEquals(listOf("Asha", "Ben"), fresh.people.first().map { it.name })
        assertEquals("Secret" to listOf("new2.jpg"), fresh.journal.first().single().let { it.text to it.images })
        assertEquals("Trips", fresh.savedFilters.first().single().name)
    }

    @Test
    fun `keep both gives the copies their own links and doubles nothing else`() = runBlocking {
        fill()
        val before = all()
        val file = TimelineBundle.decode(repository.exportBundle(null, 0L))
        repository.applyImport(file, ImportConflict.KeepBoth, emptyMap())
        val copies = all().filter { it !in before }
        assertEquals(3, copies.size)
        val b = copies.single { it.title == "B" }
        assertNotEquals(before.single { it.title == "B" }.uid, b.uid)
        assertEquals(listOf(b.uid), copies.single { it.title == "A" }.links)
        assertEquals(1, repository.journal.first().size)
        assertEquals(2, repository.people.first().size)
        assertEquals(1, repository.savedFilters.first().size)
    }

    @Test
    fun `replace brings back a trashed entry but never an older text`() = runBlocking {
        fill()
        val file = TimelineBundle.decode(repository.exportBundle(null, 0L))
        time += 10
        repository.saveEntry(repository.journal.first().single().copy(text = "Newer"))
        repository.applyImport(file, ImportConflict.Replace, emptyMap())
        assertEquals("Newer", repository.journal.first().single().text)
        assertEquals(3, all().size)
        repository.trashEntry(repository.journal.first().single().id)
        repository.applyImport(file, ImportConflict.Replace, emptyMap())
        assertEquals("Secret", repository.journal.first().single().text)
        assertFalse(all().any { it.title == "Deleted" })
    }
}

package io.github.toaakash.timeline.timeline

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** IDs, codes, relationships, the shared story and what is offered for sharing (F139-F157). */
class ProfileTest {
    private val day = LocalDate.of(2024, 5, 1)
    private val week = 7 * 24 * 60 * 60 * 1000L
    private fun card(uid: String, vararg people: String, timeline: String = "t", date: LocalDate = day) =
        Card(timelineId = timeline, title = uid, start = DatePoint(date, DatePrecision.Day), uid = uid, people = people.toList())

    @Test
    fun `an ID depends on the name, the time and the phone`() {
        val id = ProfileId.of("Priya", 1L, "Pixel 9")
        assertEquals(id, ProfileId.of("Priya", 1L, "Pixel 9"))
        assertEquals(4, listOf(id, ProfileId.of("Priyo", 1L, "Pixel 9"), ProfileId.of("Priya", 2L, "Pixel 9"), ProfileId.of("Priya", 1L, "Pixel 8")).distinct().size)
        assertEquals(id, ProfileId.parse(ProfileId.format(id).lowercase()))
        assertEquals(19, ProfileId.format(id).length)
        assertNull(ProfileId.parse("1234"))
        assertNull(ProfileId.parse("G".repeat(16)))
    }

    @Test
    fun `a code survives being sent as text, whatever the name`() {
        val code = ProfileCode(ProfileId.of("a", 1, "b"), "key_-1", "Priya: அம்மா & co", ProfileKind.Pet)
        assertEquals(code, ProfileCode.parse(" ${code.encode()}\n"))
        listOf("", "TIMELINE1", "https://example.com", code.encode().replace("TIMELINE1", "TIMELINE9"), "TIMELINE1:12:k:Pet:a", "TIMELINE1:${code.id}::Pet:a", "TIMELINE1:${code.id}:k:Pet:%").forEach {
            assertNull(it, ProfileCode.parse(it))
        }
    }

    @Test
    fun `connecting a dummy keeps who they are, and only a scan vouches for the key`() {
        val dummy = Person("p", "Amma", note = "Mother")
        val code = ProfileCode(ProfileId.of("a", 1, "b"), "key", "Lakshmi", ProfileKind.Person)
        val pasted = dummy.connectedTo(code, scanned = false)
        assertEquals(dummy.copy(profileId = code.id, key = "key"), pasted)
        val scanned = pasted.connectedTo(code, scanned = true)
        assertTrue(scanned.keyVerified)
        assertTrue(scanned.connectedTo(code, scanned = false).keyVerified)
        assertEquals(false, scanned.connectedTo(code.copy(key = "other"), scanned = false).keyVerified)
    }

    @Test
    fun `the family tree has a row for each generation and leaves friends out`() {
        val people = listOf("Amma", "Appa", "Sister", "Friend").map { Person(it, it) }
        fun of(who: String, relation: Relation) = PersonRelation("t", who, relation)
        val tree = familyTree(people, listOf(of("Friend", Relation.Friend), of("Sister", Relation.Sibling), of("Appa", Relation.Parent), of("Amma", Relation.Parent), of("gone", Relation.Child)))
        assertEquals(listOf(-1, 0), tree.keys.toList())
        assertEquals(listOf("Amma", "Appa"), tree.getValue(-1).map { it.first.name })
    }

    @Test
    fun `a story has both sides`() {
        val me = Timeline("t", "Me", day, profileId = "ME")
        val theirs = Timeline("p", "Priya", day, profileId = "PRIYA")
        val people = listOf(Person("priya", "Priya", profileId = "PRIYA"), Person("me", "Me", profileId = "ME"))
        val cards = listOf(
            card("mine", "priya", date = day.plusDays(2)), card("sent").copy(origin = "PRIYA"),
            card("hers", "me", timeline = "p", date = day.plusDays(1)), card("other", timeline = "p"), card("unrelated"),
        )
        assertEquals(listOf("sent", "hers", "mine"), sharedStory(me, people[0], cards, people, listOf(me, theirs)).map { it.uid })
        assertEquals(listOf("mine"), sharedStory(me, people[0].copy(profileId = null), cards, people, listOf(me, theirs)).map { it.uid })
    }

    @Test
    fun `private cards, other timelines and other people are never offered`() {
        val person = Person("p", "P")
        val cards = listOf(card("yes", "p"), card("private", "p").copy(isPrivate = true), card("trash", "p").copy(deletedAt = 1), card("elsewhere", "p", timeline = "x"), card("untagged"))
        assertEquals(listOf("yes"), cardsFor(person, "t", cards).map { it.uid })
    }

    @Test
    fun `since last time means new or changed, whatever the date`() {
        val old = card("old", "p", date = day.minusYears(20))
        val same = card("same", "p")
        val changed = card("changed", "p")
        val shared = listOf(same, changed).map { SharedCard("p", it.uid, changeHash(it), "", emptySet()) }
        val now = listOf(old, same.copy(importance = 5, favourite = true), changed.copy(notes = "More"))
        assertEquals(listOf("old", "changed"), inRange(ShareRange.SinceLast, "p", now, shared).map { it.uid })
        assertEquals(3, inRange(ShareRange.SinceLast, "someone else", now, shared).size)
        assertEquals(listOf("same", "changed"), inRange(ShareRange.Dates(day, day), "p", now, shared).map { it.uid })
        assertNotEquals(changeHash(same), changeHash(same.copy(sides = listOf(CardSide("X", "x", "Hi")))))
    }

    @Test
    fun `a reminder comes a week after the last share and not twice a week`() {
        val people = listOf(Person("p", "P", profileId = "P", key = "k"), Person("dummy", "D"))
        val cards = listOf(card("a", "p", "dummy"))
        val history = listOf(ShareEvent("p", true, 1, 1000L), ShareEvent("dummy", true, 1, 1000L))
        fun at(now: Long, reminded: Map<String, Long> = emptyMap(), shared: List<SharedCard> = emptyList()) =
            syncReminders(people, cards, shared, history, reminded, now).map { it.person.uid to it.cards }
        assertEquals(emptyList<Any>(), at(1000L + week - 1))
        assertEquals(listOf("p" to 1), at(1000L + week))
        assertEquals(emptyList<Any>(), at(1000L + week + 5, reminded = mapOf("p" to 1000L + week)))
        assertEquals(emptyList<Any>(), at(1000L + week, shared = listOf(SharedCard("p", "a", changeHash(cards[0]), "", emptySet()))))
        assertEquals(emptyList<Any>(), syncReminders(people, cards, emptyList(), emptyList(), emptyMap(), 9 * week))
    }

    @Test
    fun `only the newest version of a side stays`() {
        val old = CardSide("A", "a", "old", updatedAt = 1)
        val new = CardSide("A", "a", "new", updatedAt = 2)
        val other = CardSide("B", "b", "b", updatedAt = 1)
        assertEquals(listOf(new, other), mergeSides(listOf(old, other), listOf(new)))
        assertEquals(listOf(new), mergeSides(listOf(new), listOf(old)))
    }
}

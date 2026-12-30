package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardSide
import io.github.toaakash.timeline.timeline.DatePoint
import io.github.toaakash.timeline.timeline.DatePrecision
import io.github.toaakash.timeline.timeline.Home
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ShareOptions
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.connectedTo
import io.github.toaakash.timeline.timeline.newSince
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.KeyPair
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Share files between phones, from locking them to accepting what is in them (F146-F156). */
class ShareTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class Keys : ShareKeys {
        val made = HashMap<String, KeyPair>()
        override fun of(profileId: String) = made.getOrPut(profileId, ShareCrypto::newKeyPair)
        override fun all(): Map<String, KeyPair> = made
    }

    private inner class Phone(val name: String) {
        private val root = folder.newFolder(name)
        var time = 1_000L
        val keys = Keys()
        val dao = FakeTimelineDao()
        val repository = TimelineRepository(dao, { LegacyPrefs.Snapshot(emptyList(), emptyMap(), null) }, { time }, phone = name)
        private fun store(folder: String) = object : MediaStore {
            override val dir = File(root, folder).apply { mkdirs() }
        }
        val images = store("images")
        val audio = store("audio")
        val shares = ShareService(File(root, "files"), File(root, "cache"), { null }, repository, images, audio, keys, { time })
        lateinit var timeline: Timeline

        suspend fun start() = apply {
            val id = repository.addTimeline(name, LocalDate.of(1990, 1, 1))
            timeline = repository.timelinesNow().single { it.id == id }
        }
        suspend fun cards() = repository.allCards.first()
        suspend fun card(title: String) = cards().single { it.title == title }
        suspend fun person(name: String) = repository.peopleNow().single { it.name == name }

        /** Scans the code of [other], for the person with this name or a new one. */
        suspend fun scan(other: Phone, asName: String = other.name) {
            val person = repository.peopleNow().firstOrNull { it.name == asName } ?: Person("$name-${other.name}", asName)
            repository.savePerson(person.connectedTo(other.shares.code(other.timeline), scanned = true))
        }
        suspend fun add(title: String, vararg people: String, change: (Card) -> Card = { it }) {
            val uids = people.map { person(it).uid }
            repository.addCard(change(Card(timelineId = timeline.id, title = title, start = DatePoint(LocalDate.of(2024, 5, 1), DatePrecision.Day), people = uids)))
        }

        /** Sends all cards to [others] and returns the file as it arrives on [to]. */
        suspend fun send(to: Phone, vararg others: Phone = arrayOf(to), options: ShareOptions = ShareOptions(), cards: List<Card>? = null): File {
            val share = shares.prepare(timeline, others.map { person(it.name) }, cards ?: cards(), options)!!
            shares.markSent(share)
            return to.shares.receive(share.file.inputStream())!!
        }
        suspend fun open(file: File) = shares.open(file)
        suspend fun ready(file: File) = (open(file) as ShareOpenResult.Ready).share
    }

    private lateinit var asha: Phone
    private lateinit var priya: Phone

    @Before
    fun setUp() = runBlocking {
        asha = Phone("Asha").start()
        priya = Phone("Priya").start()
        asha.scan(priya)
        priya.scan(asha)
    }

    @Test
    fun `a locked file opens for each recipient and nobody else`() {
        val (sender, one, two, other) = List(4) { ShareCrypto.newKeyPair() }
        val data = ByteArray(200_000) { (it * 31).toByte() }
        val file = folder.newFile("a.tlshare")
        ShareCrypto.write({ it.write(data) }, listOf(one.public, two.public), sender.private, file)
        assertTrue(ShareCrypto.isShare(file))
        listOf(one, two).forEach { keys ->
            val out = ByteArrayOutputStream()
            assertEquals("me", ShareCrypto.open(file, mapOf("x" to other, "me" to keys), out))
            assertArrayEquals(data, out.toByteArray())
        }
        assertThrows(NotForThisPhoneException::class.java) { ShareCrypto.open(file, mapOf("x" to other), ByteArrayOutputStream()) }
        assertTrue(ShareCrypto.isSignedBy(file, sender.public))
        assertFalse(ShareCrypto.isSignedBy(file, other.public))
        val bytes = file.readBytes()
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains(String(data.copyOf(50), Charsets.ISO_8859_1)))
        listOf(20, 300, bytes.size / 2, bytes.size - 20).forEach { index ->
            file.writeBytes(bytes.copyOf().also { it[index] = (it[index] + 1).toByte() })
            assertFalse("byte $index", ShareCrypto.isSignedBy(file, sender.public))
        }
        listOf(0, 1, 9, 100, bytes.size - 200).forEach { size ->
            file.writeBytes(bytes.copyOf(size))
            assertThrows("size $size", IOException::class.java) { ShareCrypto.open(file, mapOf("me" to one), ByteArrayOutputStream()) }
        }
    }

    @Test
    fun `cards arrive with their photos, sender and people, and only after accepting`() = runBlocking {
        asha.images.file("a.jpg").writeText("beach")
        asha.audio.file("v.m4a").writeText("waves")
        asha.repository.savePerson(Person("ravi", "Ravi"))
        priya.repository.savePerson(Person("other-ravi", "ravi"))
        asha.add("Goa", "Priya", "Ravi") { it.copy(images = listOf("a.jpg"), voiceNotes = listOf("v.m4a"), notes = "Sun", favourite = true) }
        val share = priya.ready(asha.send(priya))
        assertEquals(SenderTrust.Verified, share.trust)
        assertEquals(listOf(ShareChange.New), share.items.map { it.change })
        assertTrue(priya.cards().isEmpty())
        assertEquals(1, priya.shares.waiting().size)

        assertTrue(priya.shares.accept(share, emptyMap()))
        val card = priya.card("Goa")
        assertEquals("beach", priya.images.file(card.images.single()).readText())
        assertEquals("waves", priya.audio.file(card.voiceNotes.single()).readText())
        assertEquals(asha.timeline.profileId, card.origin)
        assertEquals("Sun", card.notes)
        assertFalse(card.favourite)
        // Priya herself is not a person on her own phone, and Ravi is the one she knows.
        assertEquals(setOf("other-ravi", priya.person("Asha").uid), card.people.toSet())
        assertTrue(priya.shares.waiting().isEmpty())
        assertEquals(listOf(false), priya.repository.shareHistoryNow().map { it.sent })
        assertEquals(listOf(true), asha.repository.shareHistoryNow().map { it.sent })
    }

    @Test
    fun `private cards never leave, and options leave things out`() = runBlocking {
        asha.images.file("a.jpg").writeText("x")
        asha.repository.saveHome(Home(timelineId = asha.timeline.id, country = "IN", start = LocalDate.of(1990, 1, 1)))
        asha.add("Open", "Priya") { it.copy(images = listOf("a.jpg"), notes = "Secret note", reminder = null) }
        asha.add("Private", "Priya") { it.copy(isPrivate = true) }
        val bare = priya.ready(asha.send(priya, options = ShareOptions(photos = false, voiceNotes = false, notes = false, places = false)))
        val card = bare.manifest.cards.single()
        assertEquals("Open", card.title)
        assertNull(card.notes)
        assertTrue(card.images.isEmpty())
        assertNull(card.place)
        priya.shares.decline(bare)
        assertEquals("IN", priya.ready(asha.send(priya, options = ShareOptions(places = true))).manifest.cards.single().place)
        assertNull(asha.shares.prepare(asha.timeline, listOf(asha.person("Priya")), listOf(asha.card("Private")), ShareOptions()))
        assertNull(asha.shares.prepare(asha.timeline, listOf(Person("d", "Dummy")), asha.cards(), ShareOptions()))
    }

    @Test
    fun `updates change the card instead of adding another`() = runBlocking {
        asha.add("Goa", "Priya") { it.copy(notes = "Sun") }
        priya.shares.accept(priya.ready(asha.send(priya)), emptyMap())
        assertEquals(listOf(ShareChange.Same), priya.ready(asha.send(priya)).items.map { it.change })

        asha.repository.updateCard(asha.card("Goa").copy(notes = "Sun and rain"))
        priya.repository.updateCard(priya.card("Goa").copy(favourite = true, importance = 5))
        val update = priya.ready(asha.send(priya))
        assertEquals(listOf(ShareChange.Update), update.items.map { it.change })
        assertTrue(priya.shares.accept(update, emptyMap()))
        assertEquals("Sun and rain", priya.card("Goa").notes)
        assertTrue(priya.card("Goa").favourite)
        assertEquals(5, priya.card("Goa").importance)
    }

    @Test
    fun `when both changed it the user decides, and keeping mine still goes back`() = runBlocking {
        asha.add("Goa", "Priya")
        priya.shares.accept(priya.ready(asha.send(priya)), emptyMap())
        asha.repository.updateCard(asha.card("Goa").copy(notes = "Hers"))
        priya.repository.updateCard(priya.card("Goa").copy(notes = "Mine"))
        val file = asha.send(priya)
        val share = priya.ready(file)
        assertEquals(ShareChange.Conflict, share.items.single().change)
        priya.shares.accept(share, emptyMap())
        assertEquals("Mine", priya.card("Goa").notes)
        val ashaThere = priya.person("Asha").uid
        assertEquals(1, newSince(ashaThere, priya.cards(), priya.repository.sharedCardsNow()).size)
        // Asked again, she takes the other version.
        val again = priya.ready(asha.send(priya))
        priya.shares.accept(again, mapOf(again.items.single().card.uid to ShareChoice.Take))
        assertEquals("Hers", priya.card("Goa").notes)
        assertEquals(0, newSince(ashaThere, priya.cards(), priya.repository.sharedCardsNow()).size)
    }

    @Test
    fun `leaving photos out does not take them away`() = runBlocking {
        asha.images.file("a.jpg").writeText("beach")
        asha.add("Goa", "Priya") { it.copy(images = listOf("a.jpg"), notes = "Sun") }
        priya.shares.accept(priya.ready(asha.send(priya)), emptyMap())
        val before = priya.card("Goa")
        asha.repository.updateCard(asha.card("Goa").copy(title = "Goa again"))
        val share = priya.ready(asha.send(priya, options = ShareOptions(photos = false, notes = false)))
        assertEquals(ShareChange.Update, share.items.single().change)
        priya.shares.accept(share, emptyMap())
        assertEquals(before.copy(title = "Goa again"), priya.card("Goa again"))
        // The same photo again is not stored twice.
        priya.shares.accept(priya.ready(asha.send(priya)), emptyMap())
        assertEquals(1, priya.images.dir.listFiles()!!.size)
    }

    @Test
    fun `a deleted or unticked card stays away`() = runBlocking {
        asha.add("Goa", "Priya")
        asha.add("Delhi", "Priya")
        val share = priya.ready(asha.send(priya))
        priya.shares.accept(share, mapOf(share.items.first { it.card.title == "Delhi" }.card.uid to ShareChoice.Skip))
        assertEquals(listOf("Goa"), priya.cards().map { it.title })
        priya.repository.trashCard(priya.card("Goa").id)
        val again = priya.ready(asha.send(priya))
        assertEquals(mapOf("Goa" to ShareChange.Deleted, "Delhi" to ShareChange.New), again.items.associate { it.card.title to it.change })
        priya.shares.accept(again, emptyMap())
        assertEquals(listOf("Delhi"), priya.cards().map { it.title })
    }

    @Test
    fun `sides travel both ways without a conflict and cannot be forged`() = runBlocking {
        asha.add("Goa", "Priya")
        priya.shares.accept(priya.ready(asha.send(priya)), emptyMap())
        val side = CardSide(priya.timeline.profileId, "Priya", "I burnt my feet", updatedAt = 900)
        priya.repository.updateCard(priya.card("Goa").copy(sides = listOf(side)))
        val back = asha.ready(priya.send(asha))
        assertEquals(ShareChange.Same, back.items.single().change)
        assertTrue(back.items.single().newSides)
        asha.shares.accept(back, emptyMap())
        assertEquals(listOf(side), asha.card("Goa").sides)

        // Asha's phone claims other words from Priya. On Priya's phone hers stay.
        asha.repository.updateCard(asha.card("Goa").copy(sides = listOf(side.copy(note = "Loved it", updatedAt = 999_999))))
        priya.shares.accept(priya.ready(asha.send(priya)), emptyMap())
        assertEquals(listOf(side), priya.card("Goa").sides)
    }

    @Test
    fun `a file for someone else or with a new key is not let in`() = runBlocking {
        val kumar = Phone("Kumar").start()
        asha.scan(kumar)
        asha.add("Goa", "Priya", "Kumar")
        assertEquals(ShareOpenResult.NotForYou, priya.open(asha.send(priya, kumar)))
        assertTrue(priya.shares.waiting().isEmpty())
        assertEquals(ShareOpenResult.Invalid, priya.open(priya.shares.receive("hello".byteInputStream())!!))

        // One file for both, as for a group.
        val share = asha.shares.prepare(asha.timeline, listOf(asha.person("Priya"), asha.person("Kumar")), asha.cards(), ShareOptions())!!
        listOf(priya, kumar).forEach { phone -> assertEquals(1, phone.ready(phone.shares.receive(share.file.inputStream())!!).items.size) }

        // Kumar never scanned Asha.
        val first = kumar.ready(asha.send(kumar))
        assertEquals(SenderTrust.New, first.trust)
        kumar.repository.savePerson(Person("dummy", "A from school"))
        assertTrue(kumar.shares.accept(first, emptyMap(), kumar.person("A from school")))
        assertEquals(asha.timeline.profileId, kumar.person("A from school").profileId)
        assertEquals(SenderTrust.Known, kumar.ready(asha.send(kumar)).trust)

        // Asha's key is lost with her phone, or it is somebody who only knows her ID.
        asha.keys.made.clear()
        val strange = priya.ready(asha.send(priya))
        assertEquals(SenderTrust.KeyChanged, strange.trust)
        assertFalse(priya.shares.accept(strange, emptyMap()))
        assertTrue(priya.cards().isEmpty())
        priya.scan(asha)
        assertEquals(SenderTrust.Verified, priya.ready(asha.send(priya)).trust)
    }

    @Test
    fun `one timeline exported leaves private cards out, and importing it does not lose them`() = runBlocking {
        asha.add("Open")
        asha.add("Private") { it.copy(isPrivate = true) }
        val one = TimelineBundle.decode(asha.repository.exportBundle(listOf(asha.timeline.id), 1L))
        assertEquals(listOf("Open"), one.timelines.single().cards.map { it.title })
        val all = TimelineBundle.decode(asha.repository.exportBundle(null, 1L))
        assertEquals(2, all.timelines.single().cards.size)
        asha.repository.applyImport(one, ImportConflict.Replace)
        assertEquals(setOf("Open", "Private"), asha.cards().map { it.title }.toSet())
        assertEquals(asha.timeline.profileId, asha.repository.timelinesNow().single().profileId)

        priya.repository.applyImport(all, ImportConflict.Replace)
        assertEquals(asha.timeline.profileId, priya.repository.timelinesNow().single { it.name == "Asha" }.profileId)
        assertTrue(priya.card("Private").isPrivate)
    }
}

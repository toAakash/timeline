package io.github.toaakash.timeline.data

import android.content.Context
import android.net.Uri
import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileCode
import io.github.toaakash.timeline.timeline.ShareEvent
import io.github.toaakash.timeline.timeline.ShareOptions
import io.github.toaakash.timeline.timeline.SharedCard
import io.github.toaakash.timeline.timeline.Timeline
import io.github.toaakash.timeline.timeline.changeHash
import io.github.toaakash.timeline.timeline.homeAt
import io.github.toaakash.timeline.timeline.parseKind
import io.github.toaakash.timeline.timeline.sha256
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.DateTimeException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * A share file that was opened and checked, waiting for the user to accept it (F147). [file] is the locked file in
 * the inbox and [archive] its content. [forTimeline] is the timeline it was made for.
 */
class OpenedShare(
    val manifest: ShareManifest,
    val trust: SenderTrust,
    val items: List<ShareItem>,
    val forTimeline: Timeline,
    val sender: Person?,
    internal val file: File,
    internal val archive: File,
)

sealed interface ShareOpenResult {
    data class Ready(val share: OpenedShare) : ShareOpenResult

    /** The file is locked for someone else. */
    data object NotForYou : ShareOpenResult

    data object Invalid : ShareOpenResult
}

/** A share that is ready to send. [recipients] are who can open it. */
class PreparedShare(val file: File, val recipients: List<Person>, internal val rows: List<SharedCard>, val cardCount: Int)

/** Makes, opens and accepts share files. How they travel is up to the caller: as a file or to a nearby phone. */
class ShareService(
    private val filesDir: File,
    private val cacheDir: File,
    private val openUri: (Uri) -> InputStream?,
    private val repository: TimelineRepository,
    private val images: MediaStore,
    private val audio: MediaStore,
    private val keys: ShareKeys,
    private val now: () -> Long = System::currentTimeMillis,
) {
    constructor(context: Context, repository: TimelineRepository, images: MediaStore, audio: MediaStore, keys: ShareKeys) : this(
        context.applicationContext.filesDir,
        context.applicationContext.cacheDir,
        { context.applicationContext.contentResolver.openInputStream(it) },
        repository, images, audio, keys,
    )

    private val inbox get() = File(filesDir, "inbox")
    private val outbox get() = File(cacheDir, "share")
    private val opened get() = File(cacheDir, "opened")

    // Stored files never change, so their content has to be read only once.
    private val names = ConcurrentHashMap<String, String>()

    /** What the QR code of [timeline] holds (F142). */
    suspend fun code(timeline: Timeline): ProfileCode = withContext(Dispatchers.IO) {
        ProfileCode(timeline.profileId, ShareCrypto.encodeKey(keys.of(timeline.profileId).public), timeline.name, timeline.kind)
    }

    private fun stored(name: String): File? =
        images.file(name).takeIf { it.isFile } ?: audio.file(name).takeIf { it.isFile }

    private fun nameByContent(name: String): String? {
        names[name]?.let { return it }
        val file = stored(name) ?: return null
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }.take(32)
        return "$hash.${file.extension.filter { it.isLetterOrDigit() }.take(5).ifEmpty { "bin" }}".also { names[name] = it }
    }

    /** Puts [cards] of [timeline] into a file that only [recipients] can open. Private cards are never in it (F148). */
    suspend fun prepare(timeline: Timeline, recipients: List<Person>, cards: List<Card>, options: ShareOptions): PreparedShare? =
        withContext(Dispatchers.IO) {
            val able = recipients.mapNotNull { person -> person.key?.let(ShareCrypto::decodeKey)?.let { person to it } }
            val shared = cards.filter { !it.isPrivate && it.deletedAt == null }
            if (able.isEmpty() || shared.isEmpty()) return@withContext null
            val omitted = ShareManifest.omittedBy(options)
            val homes = repository.homesNow(timeline.id)
            val wires = shared.map { card ->
                card to card.toWire(omitted, homeAt(homes, card.start.date)?.country, ::nameByContent)
            }
            val tagged = shared.flatMap { it.people }.toSet()
            val own = keys.of(timeline.profileId)
            val manifest = ShareManifest(
                from = ShareSender(timeline.profileId, timeline.name, timeline.kind.name, ShareCrypto.encodeKey(own.public)),
                createdAt = now(),
                omitted = omitted.toList(),
                people = repository.peopleNow().filter { it.uid in tagged }
                    .map { SharePerson(it.uid, it.name, it.emoji, it.kind.name, it.profileId) },
                cards = wires.map { it.second },
            )
            val photos = HashMap<String, File>()
            val voices = HashMap<String, File>()
            shared.forEach { card ->
                if (options.photos) (card.images + card.sides.flatMap { it.images }).forEach { name -> nameByContent(name)?.let { photos[it] = images.file(name) } }
                if (options.voiceNotes) card.voiceNotes.forEach { name -> nameByContent(name)?.let { voices[it] = audio.file(name) } }
            }
            outbox.deleteRecursively()
            outbox.mkdirs()
            val safeName = timeline.name.filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(' ', '-').take(40).ifEmpty { "timeline" }
            val file = File(outbox, "$safeName.$EXTENSION")
            ShareCrypto.write({ BundleArchive.write(ShareManifest.encode(manifest), photos, voices, it) }, able.map { it.second }, own.private, file)
            val people = able.map { it.first }
            PreparedShare(
                file = file,
                recipients = people,
                rows = people.flatMap { person -> wires.map { (card, wire) -> rowFor(person.uid, card, wire, omitted) } },
                cardCount = shared.size,
            )
        }

    /** Remembers that [share] went to [people] (F151). */
    suspend fun markSent(share: PreparedShare, people: List<Person> = share.recipients) = withContext(NonCancellable) {
        val uids = people.map { it.uid }.toSet()
        repository.saveShare(
            people = emptyList(),
            new = emptyList(),
            changed = emptyList(),
            shared = share.rows.filter { it.personUid in uids },
            history = uids.map { ShareEvent(it, sent = true, cards = share.cardCount, at = now()) },
        )
    }

    /** Puts a file that arrived into the inbox. Null if it can't be read or is far too big. */
    suspend fun receive(input: InputStream): File? = withContext(Dispatchers.IO) {
        inbox.mkdirs()
        val file = File(inbox, "${UUID.randomUUID()}.$EXTENSION")
        val worked = runCatching {
            input.use { from ->
                file.outputStream().use { out ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = from.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_BYTES) throw IOException("Too big")
                        out.write(buffer, 0, read)
                    }
                }
            }
        }.isSuccess
        file.takeIf { worked } ?: run {
            file.delete()
            null
        }
    }

    suspend fun receive(uri: Uri): File? = withContext(Dispatchers.IO) {
        runCatching { openUri(uri) }.getOrNull()?.let { receive(it) }
    }

    /** Files that wait for an answer, oldest first. */
    fun waiting(): List<File> = inbox.listFiles().orEmpty().filter { it.isFile }.sortedBy { it.lastModified() }

    /** Opens a file in the inbox. One that can't be opened is taken out of it. */
    suspend fun open(file: File): ShareOpenResult = withContext(Dispatchers.IO) {
        opened.mkdirs()
        val archive = File(opened, "${file.nameWithoutExtension}.zip")
        val result = try {
            openChecked(file, archive)
        } catch (_: NotForThisPhoneException) {
            ShareOpenResult.NotForYou
        } catch (_: IOException) {
            ShareOpenResult.Invalid
        } catch (_: IllegalArgumentException) {
            ShareOpenResult.Invalid
        } catch (_: DateTimeException) {
            ShareOpenResult.Invalid
        } catch (_: ArithmeticException) {
            ShareOpenResult.Invalid
        }
        if (result !is ShareOpenResult.Ready) {
            archive.delete()
            file.delete()
        }
        result
    }

    private suspend fun openChecked(file: File, archive: File): ShareOpenResult {
        val owner = archive.outputStream().buffered().use { ShareCrypto.open(file, keys.all(), it) }
        val manifest = ShareManifest.decode(BundleArchive.readJson(archive))
        val key = ShareCrypto.decodeKey(manifest.from.key) ?: return ShareOpenResult.Invalid
        if (!ShareCrypto.isSignedBy(file, key)) return ShareOpenResult.Invalid
        val timeline = repository.timelinesNow().firstOrNull { it.profileId == owner } ?: return ShareOpenResult.NotForYou
        val people = repository.peopleNow()
        val sender = people.firstOrNull { it.profileId == manifest.from.id }
        val uids = manifest.cards.map { it.uid }.toSet()
        val shared = repository.sharedCardsNow().filter { it.personUid == sender?.uid }
        val items = planShare(manifest, repository.cardsWithUids(uids), shared, ::nameByContent)
        return ShareOpenResult.Ready(OpenedShare(manifest, trustOf(manifest.from, people), items, timeline, sender, file, archive))
    }

    fun decline(share: OpenedShare) {
        share.file.delete()
        share.archive.delete()
    }

    /**
     * Brings in what the user chose, given by the cards' uids. The rest stays out. [asPerson] is a dummy on this phone
     * that the sender turns out to be (F143), or null to add them as someone new. False if nothing could be saved.
     */
    suspend fun accept(share: OpenedShare, choices: Map<String, ShareChoice>, asPerson: Person? = null): Boolean =
        // Leaving the screen must not stop this halfway, between the files and the database.
        withContext(Dispatchers.IO + NonCancellable) {
            if (share.trust == SenderTrust.KeyChanged) return@withContext false
            val added = ArrayList<File>()
            val worked = runCatching { acceptChecked(share, choices, asPerson, added) }.isSuccess
            if (worked) decline(share) else added.forEach { it.delete() }
            worked
        }

    private suspend fun acceptChecked(share: OpenedShare, choices: Map<String, ShareChoice>, asPerson: Person?, added: MutableList<File>) {
        val manifest = share.manifest
        val from = manifest.from
        val here = repository.peopleNow()
        val sender = (share.sender ?: asPerson?.takeIf { it.profileId == null } ?: Person(uid = newUid(), name = from.name, kind = parseKind(from.kind)))
            .let { if (it.key == null) it.copy(profileId = from.id, key = from.key, keyVerified = false) else it }
        val omitted = manifest.omitted.toSet()
        val me = share.forTimeline.profileId
        val sharedBefore = repository.sharedCardsNow().filter { it.personUid == sender.uid }.associateBy { it.cardUid }
        val chosen = share.items.filter { (choices[it.card.uid] ?: it.defaultChoice()) != ShareChoice.Skip }
        fun choice(item: ShareItem) = choices[item.card.uid] ?: item.defaultChoice()

        // The sender's people by their uids in the file: the user, someone who is here already, or someone new.
        val newPeople = ArrayList<Person>()
        val tagged = chosen.filter { choice(it) == ShareChoice.Take }.flatMap { it.card.people }.toSet()
        val personFor = manifest.people.filter { it.uid in tagged && it.profileId != me && it.name.isNotBlank() }.associate { person ->
            val known = when (person.profileId) {
                null -> (here + newPeople).firstOrNull { it.name.equals(person.name, ignoreCase = true) }
                from.id -> sender
                else -> (here + newPeople).firstOrNull { it.profileId == person.profileId }
            }
            val match = known ?: Person(newUid(), person.name, person.emoji, kind = parseKind(person.kind), profileId = person.profileId).also(newPeople::add)
            person.uid to match.uid
        }

        ZipFile(share.archive).use { zip ->
            fun copyIn(names: List<String>, kind: BundleArchive.Kind, already: List<String>): List<String> {
                val byContent = already.associateBy(::nameByContent)
                val store = if (kind == BundleArchive.Kind.Image) images else audio
                return names.mapNotNull { name ->
                    byContent[name] ?: run {
                        val target = store.file("${UUID.randomUUID()}.${name.substringAfterLast('.').take(5)}")
                        added.add(target)
                        target.name.takeIf { BundleArchive.extract(zip, kind, name, target) }
                    }
                }
            }

            val new = ArrayList<Card>()
            val changed = ArrayList<Card>()
            val rows = ArrayList<SharedCard>()
            chosen.forEach { item ->
                val local = item.local
                val take = choice(item) == ShareChoice.Take
                if (local == null && !take) return@forEach
                val base = if (take) {
                    val incoming = item.card.toCard(share.forTimeline.id).copy(
                        images = copyIn(item.card.images, BundleArchive.Kind.Image, local?.images.orEmpty()),
                        voiceNotes = copyIn(item.card.voiceNotes, BundleArchive.Kind.Audio, local?.voiceNotes.orEmpty()),
                        people = (item.card.people.mapNotNull(personFor::get) + sender.uid).distinct(),
                        origin = from.id,
                        favourite = false,
                        isPrivate = false,
                        reminder = null,
                        sides = emptyList(),
                    )
                    if (local == null) incoming else merged(local, incoming, omitted)
                } else {
                    local!!
                }
                val known = base.sides.associate { it.profileId to it.updatedAt }
                val newer = item.card.sides.filter { it.profileId != me && it.updatedAt > (known[it.profileId] ?: Long.MIN_VALUE) }
                    .map { it.copy(images = copyIn(it.images, BundleArchive.Kind.Image, emptyList())) }
                val card = base.copy(sides = acceptedSides(base.sides, newer, me, now()))
                if (local == null) new.add(card) else if (card != local) changed.add(card)
                val row = rowFor(sender.uid, card, item.card, omitted, keptMine = !take && item.change == ShareChange.Conflict)
                // What the user changed since the last share still has to go out, although nothing came in for it.
                val pending = !take && item.change == ShareChange.Same &&
                    sharedBefore[card.uid]?.let { it.localHash != changeHash(local!!) } == true
                rows.add(if (pending) row.copy(localHash = "") else row)
            }
            repository.saveShare(
                people = newPeople + sender,
                new = new,
                changed = changed,
                shared = rows,
                history = listOf(ShareEvent(sender.uid, sent = false, cards = rows.size, at = now())),
            )
        }
    }

    companion object {
        const val EXTENSION = "tlshare"
        private const val MAX_BYTES = 2L * 1024 * 1024 * 1024
    }
}

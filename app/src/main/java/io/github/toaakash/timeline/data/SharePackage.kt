package io.github.toaakash.timeline.data

import io.github.toaakash.timeline.timeline.Card
import io.github.toaakash.timeline.timeline.CardSide
import io.github.toaakash.timeline.timeline.Person
import io.github.toaakash.timeline.timeline.ProfileKind
import io.github.toaakash.timeline.timeline.ShareOptions
import io.github.toaakash.timeline.timeline.SharedCard
import io.github.toaakash.timeline.timeline.changeHash
import io.github.toaakash.timeline.timeline.contentHash
import io.github.toaakash.timeline.timeline.mergeSides
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The content of a share file: some cards of one timeline, and who sent them. See docs/share-format.md. */
@Serializable
data class ShareManifest(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val from: ShareSender,
    val createdAt: Long,
    /** What the sender left out on purpose. It is not the same as a card that has none. */
    val omitted: List<String> = emptyList(),
    val people: List<SharePerson> = emptyList(),
    val cards: List<BundleCard> = emptyList(),
) {
    companion object {
        const val FORMAT = "timeline-share"
        const val VERSION = 1
        const val PHOTOS = "photos"
        const val VOICE = "voiceNotes"
        const val NOTES = "notes"
        const val PLACES = "places"

        private val json = Json { ignoreUnknownKeys = true }

        fun encode(manifest: ShareManifest): String = json.encodeToString(serializer(), manifest)

        /** Throws [IllegalArgumentException] or a date exception if the text isn't a manifest that can be used. */
        fun decode(text: String): ShareManifest {
            val manifest = json.decodeFromString(serializer(), text)
            require(manifest.format == FORMAT) { "Not a Timeline share" }
            require(manifest.version <= VERSION) { "From a newer version of the app" }
            require(manifest.from.name.isNotBlank())
            val cards = manifest.cards.filter { it.uid.isNotBlank() }.distinctBy { it.uid }
            cards.forEach { it.toCard("") } // Fails here, and not on screen, if a date is impossible.
            return manifest.copy(cards = cards)
        }

        fun omittedBy(options: ShareOptions): Set<String> = buildSet {
            if (!options.photos) add(PHOTOS)
            if (!options.voiceNotes) add(VOICE)
            if (!options.notes) add(NOTES)
            if (!options.places) add(PLACES)
        }
    }
}

@Serializable
data class ShareSender(val id: String, val name: String, val kind: String = ProfileKind.Person.name, val key: String)

/** Someone tagged on the cards. [uid] is only for finding them on the cards of this file. */
@Serializable
data class SharePerson(
    val uid: String,
    val name: String,
    val emoji: String? = null,
    val kind: String = ProfileKind.Person.name,
    val profileId: String? = null,
)

/**
 * [this] card as it goes into a share file. [mediaName] gives the name of a photo or voice note by its content, or
 * null if the file is gone: the same photo then has the same name on every phone. What is personal to this phone,
 * such as reminders and the favourite mark, stays here.
 */
internal fun Card.toWire(omitted: Set<String>, place: String?, mediaName: (String) -> String?): BundleCard {
    val withPhotos = ShareManifest.PHOTOS !in omitted
    val withNotes = ShareManifest.NOTES !in omitted
    return toBundle().copy(
        createdAt = 0L,
        reminderDaysBefore = null,
        reminderMinuteOfDay = null,
        favourite = false,
        isPrivate = false,
        origin = null,
        place = if (ShareManifest.PLACES in omitted) null else this.place ?: place,
        notes = notes.takeIf { withNotes },
        images = if (withPhotos) images.mapNotNull(mediaName) else emptyList(),
        voiceNotes = if (ShareManifest.VOICE in omitted) emptyList() else voiceNotes.mapNotNull(mediaName),
        sides = sides.map { side ->
            side.copy(
                note = if (withNotes) side.note else "",
                images = if (withPhotos) side.images.mapNotNull(mediaName) else emptyList(),
            )
        }.filterNot { it.isEmpty },
    )
}

/** The hash of a card in a share file. Photos count by their names there, which come from their content. */
internal fun BundleCard.wireHash(): String = contentHash(toCard(""))

/** What a card in a share file means for this phone (F147, F152). */
enum class ShareChange {
    New,

    /** Only the sender changed it since the last time. */
    Update,

    /** Both changed it, or it is here from somewhere else: the user chooses. */
    Conflict,

    /** Nothing new, apart from what people may have added. */
    Same,

    /** The user deleted it here. */
    Deleted,
}

data class ShareItem(val card: BundleCard, val change: ShareChange, val local: Card? = null, val newSides: Boolean = false)

/** What the user decided about a card. */
enum class ShareChoice { Take, KeepMine, Skip }

fun ShareItem.defaultChoice(): ShareChoice = when (change) {
    ShareChange.New, ShareChange.Update -> ShareChoice.Take
    ShareChange.Conflict, ShareChange.Same -> ShareChoice.KeepMine
    ShareChange.Deleted -> ShareChoice.Skip
}

/** Compares the cards of a share file with those [here], given what was [shared] with its sender before. */
internal fun planShare(
    manifest: ShareManifest,
    here: List<Card>,
    shared: List<SharedCard>,
    mediaName: (String) -> String?,
): List<ShareItem> {
    val byUid = here.associateBy { it.uid }
    val before = shared.associateBy { it.cardUid }
    val omitted = manifest.omitted.toSet()
    return manifest.cards.map { incoming ->
        val local = byUid[incoming.uid] ?: return@map ShareItem(incoming, ShareChange.New)
        val hash = incoming.wireHash()
        val base = before[incoming.uid]
        val same = local.toWire(omitted, null, mediaName).wireHash() == hash
        val localChanged = base == null || base.localHash.substringBefore(':') != contentHash(local)
        val change = when {
            local.deletedAt != null -> ShareChange.Deleted
            same || base?.wireHash == hash -> ShareChange.Same
            localChanged -> ShareChange.Conflict
            else -> ShareChange.Update
        }
        val known = local.sides.associate { it.profileId to it.updatedAt }
        ShareItem(incoming, change, local, incoming.sides.any { it.updatedAt > (known[it.profileId] ?: Long.MIN_VALUE) })
    }
}

/**
 * [local] with what a share file says. What the sender left out stays as it is here, and so does everything that is
 * personal to this phone.
 */
internal fun merged(local: Card, incoming: Card, omitted: Set<String>): Card = incoming.copy(
    id = local.id,
    timelineId = local.timelineId,
    createdAt = local.createdAt,
    notes = if (ShareManifest.NOTES in omitted) local.notes else incoming.notes,
    images = if (ShareManifest.PHOTOS in omitted) local.images else incoming.images,
    voiceNotes = if (ShareManifest.VOICE in omitted) local.voiceNotes else incoming.voiceNotes,
    place = incoming.place ?: local.place,
    importance = local.importance,
    color = local.color,
    favourite = local.favourite,
    isPrivate = local.isPrivate,
    reminder = local.reminder,
    origin = local.origin,
    people = (local.people + incoming.people).distinct(),
    links = (local.links + incoming.links).distinct(),
    sides = local.sides,
    deletedAt = null,
).withValidFields()

/** The sides from a file that may be taken over: nobody else can write the user's own, or date one in the future. */
internal fun acceptedSides(local: List<CardSide>, incoming: List<CardSide>, me: String, now: Long): List<CardSide> =
    mergeSides(local, incoming.filter { it.profileId != me }.map { it.copy(updatedAt = it.updatedAt.coerceAtMost(now)) })

/** Whether a file can be trusted to come from the person it names. */
enum class SenderTrust {
    /** Signed with the key that was scanned from their phone. */
    Verified,

    /** Signed with the same key as before, which was never scanned. */
    Known,

    /** The first file from them. */
    New,

    /** They have another key now. Either they have a new phone, or it isn't them. */
    KeyChanged,
}

internal fun trustOf(sender: ShareSender, people: List<Person>): SenderTrust {
    val known = people.filter { it.profileId == sender.id && it.key != null }
    return when {
        known.isEmpty() -> SenderTrust.New
        known.any { it.key == sender.key && it.keyVerified } -> SenderTrust.Verified
        known.any { it.key == sender.key } -> SenderTrust.Known
        else -> SenderTrust.KeyChanged
    }
}

internal fun rowFor(personUid: String, card: Card, wire: BundleCard, omitted: Set<String>, keptMine: Boolean = false) = SharedCard(
    personUid = personUid,
    cardUid = card.uid,
    // A card that differs from theirs still has to go to them.
    localHash = if (keptMine) "" else changeHash(card),
    wireHash = wire.wireHash(),
    omitted = omitted,
)

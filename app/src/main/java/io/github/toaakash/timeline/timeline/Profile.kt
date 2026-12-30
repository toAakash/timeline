package io.github.toaakash.timeline.timeline

import androidx.annotation.StringRes
import io.github.toaakash.timeline.R
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import kotlinx.serialization.Serializable

/** Who or what a timeline or a profile is about (F139, F144). Everything but a person is an entity. */
enum class ProfileKind(@param:StringRes val label: Int, val emoji: String, val color: CardColor) {
    Person(R.string.kind_person, "🙂", CardColor.Blue),
    Family(R.string.kind_family, "🏡", CardColor.Pink),
    Company(R.string.kind_company, "🏢", CardColor.Purple),
    Team(R.string.kind_team, "🏅", CardColor.Orange),
    Pet(R.string.kind_pet, "🐾", CardColor.Red),
    Place(R.string.kind_place, "📍", CardColor.Green),
    Trip(R.string.kind_trip, "🧳", CardColor.Teal),
    Other(R.string.kind_other, "⭐", CardColor.Default),
}

fun parseKind(name: String?): ProfileKind = ProfileKind.entries.firstOrNull { it.name == name } ?: ProfileKind.Person

/**
 * What someone is to the owner of a timeline (F145). [generation] places them in the family tree: 0 is the
 * owner's own row, -1 their parents'. Null is for people outside the family.
 */
enum class Relation(@param:StringRes val label: Int, val generation: Int? = null) {
    Grandparent(R.string.relation_grandparent, -2),
    Parent(R.string.relation_parent, -1),
    Spouse(R.string.relation_spouse, 0),
    Sibling(R.string.relation_sibling, 0),
    Child(R.string.relation_child, 1),
    Grandchild(R.string.relation_grandchild, 2),
    Friend(R.string.relation_friend),
    Colleague(R.string.relation_colleague),
    Teammate(R.string.relation_teammate),
    Member(R.string.relation_member),
    Team(R.string.relation_team),
}

/** What the person with [personUid] is to the owner of the timeline with [timelineId]. */
data class PersonRelation(val timelineId: String, val personUid: String, val relation: Relation)

/** The family of a timeline's owner, one list for each generation, oldest first. The owner's own row is 0. */
fun familyTree(people: List<Person>, relations: List<PersonRelation>): Map<Int, List<Pair<Person, Relation>>> {
    val byUid = people.associateBy { it.uid }
    return relations.mapNotNull { row -> byUid[row.personUid]?.let { it to row.relation } }
        .filter { it.second.generation != null }
        .sortedWith(compareBy({ it.second.ordinal }, { it.first.name }))
        .groupBy { it.second.generation!! }
        .toSortedMap()
}

/** What one person added to a shared card: their own words and photos (F156). Only they can change it. */
@Serializable
data class CardSide(
    val profileId: String,
    val name: String,
    val note: String = "",
    val images: List<String> = emptyList(),
    val updatedAt: Long = 0L,
) {
    val isEmpty: Boolean get() = note.isBlank() && images.isEmpty()
}

/** Both lists together, with the newest version of each person's side. */
fun mergeSides(here: List<CardSide>, incoming: List<CardSide>): List<CardSide> =
    (here + incoming).groupBy { it.profileId }.map { (_, sides) -> sides.maxBy { it.updatedAt } }

/**
 * The ID of a timeline (F140): a hash of its name, the time it was made and the phone's model. It is worked
 * out once and then kept, so a new name or phone doesn't change it. It says who someone is, but doesn't
 * prove it: that is what the key in a [ProfileCode] is for.
 */
object ProfileId {
    private const val LENGTH = 16

    fun of(name: String, createdAt: Long, phone: String): String =
        sha256("$name\n$createdAt\n$phone".toByteArray()).take(LENGTH).uppercase()

    /** The fixed ID of a timeline that ships with the app, which is the same on every phone. */
    fun builtIn(id: String): String = of(id, 0L, "Timeline")

    /** In groups of four, which are easier to read and type. */
    fun format(id: String): String = id.chunked(4).joinToString("-")

    /** The ID in [text], with or without dashes, or null if it isn't one. */
    fun parse(text: String): String? =
        text.filterNot { it == '-' || it.isWhitespace() }.uppercase()
            .takeIf { it.length == LENGTH && it.all { char -> char in '0'..'9' || char in 'A'..'F' } }
}

internal fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/**
 * What the QR code of a timeline holds (F142): its ID, name and kind, and the public key that share files for
 * it are locked with. [encode] gives it as text, which can also be sent as a message.
 */
data class ProfileCode(val id: String, val key: String, val name: String, val kind: ProfileKind) {
    fun encode(): String = listOf(PREFIX, id, key, kind.name, URLEncoder.encode(name, "UTF-8")).joinToString(":")

    companion object {
        private const val PREFIX = "TIMELINE1"
        private const val MAX_NAME = 200

        fun parse(text: String): ProfileCode? {
            val parts = text.trim().split(':')
            if (parts.size != 5 || parts[0] != PREFIX) return null
            val id = ProfileId.parse(parts[1]) ?: return null
            val name = runCatching { URLDecoder.decode(parts[4], "UTF-8") }.getOrNull()?.take(MAX_NAME) ?: return null
            if (parts[2].isEmpty() || name.isBlank()) return null
            return ProfileCode(id, parts[2], name, parseKind(parts[3]))
        }
    }
}

package io.github.toaakash.timeline.data

import java.io.File
import java.util.UUID

/** A private folder of files that cards and journal entries refer to by name only. */
interface MediaStore {
    val dir: File

    fun file(name: String): File = File(dir, File(name).name)

    fun exists(name: String): Boolean = file(name).isFile

    fun delete(name: String) {
        file(name).delete()
    }

    /** Copies [name] under a new name, so that two owners never share a file. Null if it is missing. */
    fun duplicate(name: String): String? {
        val source = file(name)
        if (!source.isFile) return null
        val copy = "${UUID.randomUUID()}.${source.extension}"
        return runCatching { source.copyTo(file(copy)) }.map { copy }.getOrNull()
    }

    /**
     * Deletes files that nothing in [used] mentions. Files newer than [olderThan] stay, because a card
     * that is still being written may hold them.
     */
    fun removeUnused(used: Set<String>, olderThan: Long) {
        dir.listFiles().orEmpty()
            .filter { it.isFile && it.name !in used && it.lastModified() < olderThan }
            .forEach { it.delete() }
    }
}

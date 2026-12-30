package io.github.toaakash.timeline.data

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * A bundle as a zip (F104): `timeline.json` first, then `images/<name>` and `audio/<name>`. Names in the
 * zip are only ever looked up from the JSON and are checked first, so a crafted file can't write outside
 * the app's folders.
 */
object BundleArchive {
    private const val JSON = "timeline.json"
    private const val IMAGES = "images/"
    private const val AUDIO = "audio/"
    private const val MAX_JSON_BYTES = 200L * 1024 * 1024
    private const val MAX_MEDIA_BYTES = 200L * 1024 * 1024
    private val SAFE_NAME = Regex("[A-Za-z0-9_-]{1,100}\\.[A-Za-z0-9]{1,5}")

    enum class Kind(internal val folder: String) { Image(IMAGES), Audio(AUDIO) }

    /** Writes a bundle to [out] without closing it. Files that are missing are skipped. */
    fun write(json: String, images: List<File>, audio: List<File>, out: OutputStream) =
        write(json, images.associateBy { it.name }, audio.associateBy { it.name }, out)

    /** The same, with the name that each file gets in the zip. */
    fun write(json: String, images: Map<String, File>, audio: Map<String, File>, out: OutputStream) {
        val zip = ZipOutputStream(out)
        zip.putNextEntry(ZipEntry(JSON))
        zip.write(json.toByteArray())
        zip.closeEntry()
        // Photos and audio are compressed already, so don't spend time on them again.
        zip.setLevel(Deflater.NO_COMPRESSION)
        fun add(folder: String, name: String, file: File) {
            if (!file.isFile) return
            zip.putNextEntry(ZipEntry(folder + name))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        images.forEach { (name, file) -> add(IMAGES, name, file) }
        audio.forEach { (name, file) -> add(AUDIO, name, file) }
        zip.finish()
        zip.flush()
    }

    fun readJson(archive: File): String = ZipFile(archive).use { zip ->
        val entry = zip.getEntry(JSON) ?: throw IOException("No $JSON in the bundle")
        String(zip.getInputStream(entry).use { it.readAtMost(MAX_JSON_BYTES) })
    }

    /** Copies one photo or voice note out of the zip. False if it isn't there or its name isn't allowed. */
    fun extract(archive: ZipFile, kind: Kind, name: String, target: File): Boolean {
        if (!SAFE_NAME.matches(name)) return false
        val entry = archive.getEntry(kind.folder + name) ?: return false
        target.parentFile?.mkdirs()
        archive.getInputStream(entry).use { input ->
            target.outputStream().use { input.copyAtMost(MAX_MEDIA_BYTES, it) }
        }
        return true
    }

    private fun InputStream.readAtMost(limit: Long): ByteArray =
        java.io.ByteArrayOutputStream().also { copyAtMost(limit, it) }.toByteArray()

    private fun InputStream.copyAtMost(limit: Long, out: OutputStream) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) return
            total += read
            if (total > limit) throw IOException("The bundle has a file that is too big")
            out.write(buffer, 0, read)
        }
    }
}

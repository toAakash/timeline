package io.github.toaakash.timeline.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.DateTimeException
import java.util.UUID
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A bundle that has been read and checked, ready to import. [archive] is null for one from before 1.0.3. */
class OpenedBundle(val file: BundleFile, internal val archive: File?)

/** What came of opening a file to import. */
sealed interface OpenResult {
    data class Ready(val bundle: OpenedBundle) : OpenResult

    /** The file is protected: ask for its password, again if [wrong]. */
    data class NeedsPassword(val wrong: Boolean) : OpenResult

    data object Invalid : OpenResult
}

/** Writes and reads bundles with everything they carry: the data, the photos and the voice notes. */
class BackupService(
    context: Context,
    private val repository: TimelineRepository,
    private val images: ImageStore,
    private val audio: AudioStore,
) {
    private val appContext = context.applicationContext
    private val workDir = File(appContext.cacheDir, "import")

    /** Writes an export to [out] and closes it, protected if there is a [password]. */
    suspend fun export(timelineIds: List<String>?, password: CharArray?, out: OutputStream) =
        withContext(Dispatchers.IO) {
            val target = if (password == null) out.buffered() else BackupCrypto.encrypting(out.buffered(), password)
            target.use {
                val json = repository.exportBundle(timelineIds, System.currentTimeMillis())
                val file = TimelineBundle.decode(json)
                BundleArchive.write(
                    json = json,
                    images = TimelineBundle.images(file).map(images::file),
                    audio = TimelineBundle.voiceNotes(file).map(audio::file),
                    out = it,
                )
            }
        }

    /** Reads the file at [uri], which can be a zip, a protected backup or the JSON of an older version. */
    suspend fun open(uri: Uri, password: CharArray?): OpenResult = withContext(Dispatchers.IO) {
        try {
            workDir.deleteRecursively()
            workDir.mkdirs()
            val picked = File(workDir, "picked")
            val input = appContext.contentResolver.openInputStream(uri) ?: return@withContext OpenResult.Invalid
            input.use { from -> picked.outputStream().use { from.copyTo(it) } }

            val start = picked.inputStream().use { stream -> ByteArray(8).let { it.copyOf(stream.read(it).coerceAtLeast(0)) } }
            val plain = if (BackupCrypto.isProtected(start)) {
                if (password == null) return@withContext OpenResult.NeedsPassword(wrong = false)
                File(workDir, "opened").also { opened ->
                    picked.inputStream().use { from -> opened.outputStream().use { BackupCrypto.decrypt(from, password, it) } }
                    picked.delete()
                }
            } else {
                picked
            }
            val zipped = plain.inputStream().use { it.read() == 'P'.code && it.read() == 'K'.code }
            val json = if (zipped) BundleArchive.readJson(plain) else plain.readText()
            val file = TimelineBundle.decode(json)
            TimelineBundle.preview(file) // Fails here, and not on screen, if a date is impossible.
            OpenResult.Ready(OpenedBundle(file, plain.takeIf { zipped }))
        } catch (_: WrongPasswordException) {
            OpenResult.NeedsPassword(wrong = true)
        } catch (_: IOException) {
            OpenResult.Invalid
        } catch (_: IllegalArgumentException) {
            OpenResult.Invalid // Not JSON, or not a bundle.
        } catch (_: DateTimeException) {
            OpenResult.Invalid
        } catch (_: SecurityException) {
            OpenResult.Invalid // The file can no longer be read.
        }
    }

    /**
     * Imports [bundle]. Its files are copied in first, under new names, and only then is the data saved in
     * one go, so a failure leaves nothing behind (F25). False if it failed.
     */
    suspend fun import(bundle: OpenedBundle, conflict: ImportConflict): Boolean = withContext(Dispatchers.IO) {
        val media = HashMap<String, String>()
        val added = ArrayList<File>()
        val done = runCatching {
            bundle.archive?.let { archive ->
                val backgrounds = TimelineBundle.uploadedPhotos(bundle.file)
                ZipFile(archive).use { zip ->
                    fun copyIn(store: MediaStore, kind: BundleArchive.Kind, name: String) {
                        // The same background photo again is the one that is already here.
                        if (name in backgrounds && store.exists(name)) {
                            media[name] = name
                            return
                        }
                        val target = store.file("${UUID.randomUUID()}.${name.substringAfterLast('.').take(5)}")
                        added.add(target)
                        if (BundleArchive.extract(zip, kind, name, target)) media[name] = target.name
                    }
                    TimelineBundle.images(bundle.file).forEach { copyIn(images, BundleArchive.Kind.Image, it) }
                    TimelineBundle.voiceNotes(bundle.file).forEach { copyIn(audio, BundleArchive.Kind.Audio, it) }
                }
            }
            repository.applyImport(bundle.file, conflict, media)
        }.isSuccess
        if (!done) added.forEach { it.delete() }
        workDir.deleteRecursively()
        done
    }

    /** Whether some background photos of [file] are neither in the bundle nor on this phone. */
    fun missesBackgrounds(bundle: OpenedBundle): Boolean =
        bundle.archive == null && TimelineBundle.uploadedPhotos(bundle.file).any { !images.exists(it) }
}

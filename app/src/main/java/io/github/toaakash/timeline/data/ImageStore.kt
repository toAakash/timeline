package io.github.toaakash.timeline.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import io.github.toaakash.timeline.timeline.PhotoTint
import io.github.toaakash.timeline.timeline.tintOf
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Card photos, kept in the app's private storage (N5). A picked photo is copied in once,
 * downscaled and re-encoded as JPEG, and from then on a card refers to it by file name only, so it
 * keeps working if the original is deleted from the gallery.
 */
class ImageStore(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "images")

    fun file(name: String): File = File(dir, File(name).name)

    fun delete(name: String) {
        file(name).delete()
        cache.evictAll()
    }

    /** Copies the image at [uri] into the store and returns its file name, or null if unreadable. */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { importBlocking(uri) }.getOrNull()
    }

    /** A decoded copy of [name] no bigger than [maxEdgePx] on its longest side, from cache if possible. */
    suspend fun load(name: String, maxEdgePx: Int): Bitmap? =
        cached(name, maxEdgePx) ?: withContext(Dispatchers.IO) {
            runCatching { decodeFile(file(name), maxEdgePx) }.getOrNull()
                ?.also { cache.put(key(name, maxEdgePx), it) }
        }

    fun cached(name: String, maxEdgePx: Int): Bitmap? = cache.get(key(name, maxEdgePx))

    /**
     * A picked photo decoded for the background cropper: upright, and no bigger than
     * [CROP_MAX_EDGE] on its long side. Null if it cannot be read.
     */
    suspend fun decodeForCrop(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { decodeUri(uri, CROP_MAX_EDGE) }.getOrNull()
    }

    /**
     * Saves the [width] x [height] region of [source] at ([left], [top]) as a background picture and
     * returns its file name, or null if it could not be written.
     */
    suspend fun saveBackground(source: Bitmap, left: Int, top: Int, width: Int, height: Int): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val x = left.coerceIn(0, source.width - 1)
                val y = top.coerceIn(0, source.height - 1)
                val region = Bitmap.createBitmap(
                    source, x, y,
                    width.coerceIn(1, source.width - x),
                    height.coerceIn(1, source.height - y),
                )
                val longest = max(region.width, region.height)
                val scaled = if (longest > BACKGROUND_MAX_EDGE) {
                    val scale = BACKGROUND_MAX_EDGE.toFloat() / longest
                    Bitmap.createScaledBitmap(
                        region,
                        (region.width * scale).toInt().coerceAtLeast(1),
                        (region.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                } else {
                    region
                }
                saveJpeg(scaled)
            }.getOrNull()
        }

    /** The colours of a stored photo, worked out from a small copy (F56), or null if it can't be read. */
    suspend fun tint(name: String): PhotoTint? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeFile(file(name), TINT_EDGE) ?: return@runCatching null
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            tintOf(pixels)
        }.getOrNull()
    }

    fun exists(name: String): Boolean = file(name).isFile

    private fun importBlocking(uri: Uri): String? = decodeUri(uri, STORED_MAX_EDGE)?.let(::saveJpeg)

    private fun decodeUri(uri: Uri, maxEdge: Int): Bitmap? {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(max(bounds.outWidth, bounds.outHeight), maxEdge)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null
        val rotation = resolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0

        val longest = max(decoded.width, decoded.height)
        val scale = if (longest > maxEdge) maxEdge.toFloat() / longest else 1f
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(rotation.toFloat())
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    }

    private fun saveJpeg(bitmap: Bitmap): String {
        dir.mkdirs()
        val name = "${UUID.randomUUID()}.jpg"
        FileOutputStream(file(name)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        return name
    }

    private fun exifRotation(stream: java.io.InputStream): Int =
        when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

    private fun decodeFile(file: File, maxEdgePx: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(max(bounds.outWidth, bounds.outHeight), maxEdgePx)
        }
        return BitmapFactory.decodeFile(file.path, options)
    }

    private fun key(name: String, maxEdgePx: Int) = "$name@$maxEdgePx"

    private companion object {
        const val STORED_MAX_EDGE = 1600
        const val CROP_MAX_EDGE = 2048
        const val BACKGROUND_MAX_EDGE = 2000
        const val TINT_EDGE = 96
        const val JPEG_QUALITY = 85

        val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap) = value.byteCount
        }
    }
}

/** The largest power-of-two subsampling that keeps the image at least [targetEdge] on its long side. */
internal fun sampleSizeFor(longestEdge: Int, targetEdge: Int): Int {
    var sample = 1
    while (longestEdge / (sample * 2) >= targetEdge) sample *= 2
    return sample
}

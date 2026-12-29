package io.github.toaakash.timeline.data

import android.content.Context
import android.media.MediaMetadataRetriever
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Voice notes (F107), kept in the app's private storage as AAC in .m4a files. */
class AudioStore(context: Context) : MediaStore {
    override val dir = File(context.applicationContext.filesDir, "audio")

    fun newName(): String {
        dir.mkdirs()
        return "${UUID.randomUUID()}.m4a"
    }

    /** How long a voice note is, or null if it can't be read. */
    suspend fun durationMillis(name: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file(name).path)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }
}

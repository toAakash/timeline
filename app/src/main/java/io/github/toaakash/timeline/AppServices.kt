package io.github.toaakash.timeline

import android.content.Context
import io.github.toaakash.timeline.data.AudioStore
import io.github.toaakash.timeline.data.BackupService
import io.github.toaakash.timeline.data.ImageStore
import io.github.toaakash.timeline.data.LegacyPrefs
import io.github.toaakash.timeline.data.TimelineDatabase
import io.github.toaakash.timeline.data.TimelineRepository

/** What the screens, the reminders, the widget and the automatic backup all work with. */
class AppServices private constructor(context: Context) {
    val images = ImageStore(context)
    val audio = AudioStore(context)
    val repository = TimelineRepository(
        dao = TimelineDatabase.get(context).timelineDao(),
        legacy = { LegacyPrefs.read(context) },
    )
    val backups = BackupService(context, repository, images, audio)

    companion object {
        @Volatile
        private var instance: AppServices? = null

        fun get(context: Context): AppServices = instance ?: synchronized(this) {
            instance ?: AppServices(context.applicationContext).also { instance = it }
        }
    }
}

package io.github.toaakash.timeline

import android.content.Context
import android.os.Build
import io.github.toaakash.timeline.data.AudioStore
import io.github.toaakash.timeline.data.BackupService
import io.github.toaakash.timeline.data.ImageStore
import io.github.toaakash.timeline.data.LegacyPrefs
import io.github.toaakash.timeline.data.PhoneShareKeys
import io.github.toaakash.timeline.data.ShareService
import io.github.toaakash.timeline.data.TimelineDatabase
import io.github.toaakash.timeline.data.TimelineRepository
import io.github.toaakash.timeline.share.NearbyShare
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** What the screens, the reminders, the widget and the automatic backup all work with. */
class AppServices private constructor(context: Context) {
    val images = ImageStore(context)
    val audio = AudioStore(context)
    val repository = TimelineRepository(
        dao = TimelineDatabase.get(context).timelineDao(),
        legacy = { LegacyPrefs.read(context) },
        phone = Build.MODEL,
    )
    val backups = BackupService(context, repository, images, audio)
    val shares = ShareService(context, repository, images, audio, PhoneShareKeys(context))

    // Lives as long as the app, so that turning the phone doesn't break a transfer.
    val nearby = NearbyShare(context, shares, CoroutineScope(SupervisorJob() + Dispatchers.Main))

    companion object {
        @Volatile
        private var instance: AppServices? = null

        fun get(context: Context): AppServices = instance ?: synchronized(this) {
            instance ?: AppServices(context.applicationContext).also { instance = it }
        }
    }
}

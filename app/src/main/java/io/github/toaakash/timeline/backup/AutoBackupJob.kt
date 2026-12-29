package io.github.toaakash.timeline.backup

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import io.github.toaakash.timeline.AppServices
import java.io.IOException
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Runs the automatic backup in the background, about as often as the user chose (F113). */
class AutoBackupJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            runAutoBackup(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    /** Android needs the phone back. Try again later. */
    override fun onStopJob(params: JobParameters): Boolean {
        scope.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ID = 1

        /** Starts, changes or stops the schedule to match the settings. It survives a restart. */
        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val state = AutoBackupStore(context).load()
            if (!state.isOn) return scheduler.cancel(ID)
            val job = JobInfo.Builder(ID, ComponentName(context, AutoBackupJob::class.java))
                .setPeriodic(TimeUnit.DAYS.toMillis(state.frequency.days.toLong()))
                .setRequiresBatteryNotLow(true)
                .setPersisted(true)
                .build()
            scheduler.schedule(job)
        }
    }
}

/** Writes one backup into the chosen folder, then removes the oldest ones. True if it worked. */
suspend fun runAutoBackup(context: Context): Boolean = withContext(Dispatchers.IO) {
    val store = AutoBackupStore(context)
    val folder = store.load().folder ?: return@withContext false
    val worked = try {
        writeBackup(context, folder, store.password())
        true
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        // The folder can be gone, full or no longer shared with the app. The settings say so.
        false
    }
    store.setResult(System.currentTimeMillis(), worked)
    worked
}

private suspend fun writeBackup(context: Context, folder: Uri, password: CharArray?) {
    val resolver = context.contentResolver
    val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
    val name = autoBackupName(LocalDateTime.now(), isProtected = password != null)
    val type = if (password == null) "application/zip" else "application/octet-stream"
    val document = DocumentsContract.createDocument(resolver, parent, type, name)
        ?: throw IOException("Could not create a file in the folder")
    var finished = false
    try {
        val out = resolver.openOutputStream(document) ?: throw IOException("Could not write to the folder")
        AppServices.get(context).backups.export(null, password, out)
        finished = true
    } finally {
        // Half a backup is worse than none.
        if (!finished) runCatching { DocumentsContract.deleteDocument(resolver, document) }
    }
    // The backup itself worked, so trouble with the old ones doesn't count.
    runCatching { removeOldBackups(context, folder) }
}

private fun removeOldBackups(context: Context, folder: Uri) {
    val resolver = context.contentResolver
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
    val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
    val idByName = HashMap<String, String>()
    resolver.query(children, columns, null, null, null)?.use { rows ->
        while (rows.moveToNext()) idByName[rows.getString(1) ?: continue] = rows.getString(0)
    }
    backupsToDelete(idByName.keys.toList()).forEach { name ->
        DocumentsContract.deleteDocument(
            resolver,
            DocumentsContract.buildDocumentUriUsingTree(folder, idByName.getValue(name)),
        )
    }
}

package app.ultimatelauncher.backup

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.net.toUri
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How often the launcher saves a backup by itself. */
enum class BackupFrequency(@param:StringRes val label: Int, val days: Long) {
    OFF(R.string.scheduled_backup_off, 0),
    DAILY(R.string.scheduled_backup_daily, 1),
    WEEKLY(R.string.scheduled_backup_weekly, 7),
}

/** Saves backups in a folder of the user, which can also be one in the cloud. */
object ScheduledBackup {
    private const val JOB = 1030
    private const val MAX_FILES = 5
    private const val NAME = "Ultimate Launcher auto backup "

    /** The first versions saved files with another ending. */
    private val ENDINGS = listOf(".${BackupWriter.FILE_EXTENSION}", ".lawnchairbackup")

    /** Makes Android do what the settings say. */
    fun update(context: Context) {
        val settings = UltimateSettings.get(context)
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val days = settings.scheduledBackupFrequency.value.days
        if (days == 0L || settings.scheduledBackupFolder.value.isEmpty()) return scheduler.cancel(JOB)
        val service = ComponentName(context, ScheduledBackupService::class.java)
        val interval = TimeUnit.DAYS.toMillis(days)
        // Starting again would also start the time again
        if (scheduler.getPendingJob(JOB)?.run { intervalMillis == interval && this.service == service } == true) return
        scheduler.schedule(JobInfo.Builder(JOB, service).setPeriodic(interval).setPersisted(true).setRequiresBatteryNotLow(true).build())
    }

    /**
     * Android starts the first one right away. It does this again after the user stopped the launcher in the
     * settings of the phone, and too many new backups would replace all the older ones.
     */
    fun isDue(context: Context): Boolean {
        val settings = UltimateSettings.get(context)
        val age = System.currentTimeMillis() - (settings.lastScheduledBackup.value.toLongOrNull() ?: 0)
        return age < 0 || age > TimeUnit.DAYS.toMillis(settings.scheduledBackupFrequency.value.days) / 2
    }

    /** The user can take the permission away, or delete the folder. */
    fun canWrite(context: Context, folder: Uri) = context.contentResolver.persistedUriPermissions.any { it.isWritePermission && it.uri == folder }

    /** Saves a backup now, and deletes the oldest ones. */
    suspend fun run(context: Context) {
        val settings = UltimateSettings.get(context)
        val picture = drawHomePicture(context) ?: throw IOException("The home screen can't be drawn")
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val folder = settings.scheduledBackupFolder.value.toUri()
            val id = DocumentsContract.getTreeDocumentId(folder)
            val time = SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.ROOT).format(Date())
            val parent = DocumentsContract.buildDocumentUriUsingTree(folder, id)
            val file = DocumentsContract.createDocument(resolver, parent, "application/octet-stream", NAME + time + ENDINGS[0])
                ?: throw IOException("Can't make a file in $folder")
            var isDone = false
            try {
                BackupWriter.write(context, file, setOf(BackupPart.HOME), picture)
                isDone = true
            } finally {
                if (!isDone) runCatching { DocumentsContract.deleteDocument(resolver, file) }
            }
            settings.lastScheduledBackup.set(System.currentTimeMillis().toString())
            findOld(list(resolver, folder), time).forEach { DocumentsContract.deleteDocument(resolver, it.uri) }
        }
    }

    internal class SavedFile(val name: String, val uri: Uri, val isEmpty: Boolean)

    /** Returns what can be deleted after a backup at this [time]. */
    internal fun findOld(files: List<SavedFile>, time: String): List<SavedFile> {
        // One stays empty if Android stops the launcher in the middle, and must not take the place of a good one
        val (empty, whole) = files.partition { it.isEmpty && time !in it.name }
        // The time in the name brings them in the right order
        return empty + whole.sortedBy { it.name }.dropLast(MAX_FILES)
    }

    /** The backups in the folder. Everything else in it belongs to the user. */
    private fun list(resolver: ContentResolver, folder: Uri): List<SavedFile> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val files = resolver.query(children, arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_SIZE), null, null, null)
        return files?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0) ?: continue
                    if (!name.startsWith(NAME) || ENDINGS.none { it in name }) continue
                    val isEmpty = !cursor.isNull(2) && cursor.getLong(2) == 0L
                    add(SavedFile(name, DocumentsContract.buildDocumentUriUsingTree(folder, cursor.getString(1)), isEmpty))
                }
            }
        }.orEmpty()
    }
}

/** Android starts this when it's time for a backup. */
class ScheduledBackupService : JobService() {

    private val scope = MainScope()

    override fun onStartJob(params: JobParameters): Boolean {
        if (!ScheduledBackup.isDue(this)) return false
        scope.launch {
            try {
                ScheduledBackup.run(applicationContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The app that has the folder can throw everything
                Log.e("ScheduledBackup", "Can't save the backup", e)
            }
            jobFinished(params, false)
        }
        return true
    }

    /** True starts it again later. */
    override fun onStopJob(params: JobParameters): Boolean {
        scope.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

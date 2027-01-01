package app.ultimatelauncher.backup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import app.ultimatelauncher.modes.LayoutModes
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps earlier versions of the home screen, so that the user can go back after a change.
 *
 * Each version is a backup in the storage of the app. The launcher makes one a few seconds after the user left it,
 * if an icon, a widget or a folder is different then.
 */
class LayoutHistory private constructor(private val context: Context) {

    /** Why there's a version. The [id] is in the name of its file. */
    enum class Reason(val id: String, @param:StringRes val label: Int?) {
        CHANGE("auto", null),
        RESTORE("before_restore", R.string.layout_history_before_restore),
        DELETE_PAGE("before_delete", R.string.layout_history_before_delete),
        PRESET("before_preset", R.string.layout_history_before_preset),
    }

    /** @property mode is the number of the mode that it belongs to. The oldest versions don't have one. */
    class Version(private val file: File, val time: Long, val reason: Reason, val mode: Int?) {
        val source: Uri get() = Uri.fromFile(file)

        /** Reads the picture of the home screen in half of its size. */
        fun loadPicture(): Bitmap? = ZipFile(file).use { zip ->
            val entry = zip.getEntry(BackupFiles.PICTURE) ?: zip.getEntry(BackupFiles.OLD_PICTURE) ?: return null
            zip.getInputStream(entry).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }
        }

        internal fun delete() = file.delete()
    }

    private val folder = File(context.filesDir, "layout_history")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val saving = Mutex()
    private var nextSave: Job? = null

    private val currentMode get() = LayoutModes.getInstance(context).state.value.currentId

    /** The newest one is the first. */
    fun list(): List<Version> = folder.listFiles().orEmpty().mapNotNull(::findVersion).sortedByDescending { it.time }

    private fun findVersion(file: File): Version? {
        val (time, reason, mode) = FILE_NAME.matchEntire(file.name)?.destructured ?: return null
        return Version(file, time.toLong(), Reason.entries.first { it.id == reason }, mode.toIntOrNull())
    }

    /** The user left the launcher. */
    fun onLeave() {
        nextSave?.cancel()
        nextSave = scope.launch {
            delay(DELAY)
            runSafely {
                val description = describeLayout()
                if (description != null && description != withContext(Dispatchers.IO) { readDescription() }) save(Reason.CHANGE)
            }
        }
    }

    /** The user is back. Saving would make the launcher slower. */
    fun onReturn() {
        nextSave?.cancel()
    }

    /** Saves the home screen before something large changes it. */
    suspend fun saveBefore(reason: Reason) {
        nextSave?.cancel()
        runSafely { save(reason) }
    }

    /** A copy that can't be saved must never stop the launcher. */
    private suspend fun runSafely(block: suspend () -> Unit) = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Log.e(TAG, "Can't save the layout", e)
    } catch (e: RuntimeException) {
        Log.e(TAG, "Can't save the layout", e)
    }

    private suspend fun save(reason: Reason) = saving.withLock {
        // A copy without a picture is better than none
        val picture = drawHomePicture(context)
        val description = describeLayout()
        val mode = currentMode
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            val unfinished = File(folder, "new.tmp")
            BackupWriter.write(context, Uri.fromFile(unfinished), setOf(BackupPart.HOME), picture, hasOwnFiles = false)
            unfinished.renameTo(File(folder, "${System.currentTimeMillis()}-${reason.id}-$mode.zip"))
            if (description != null) getDescriptionFile(mode).writeText(description)
            // The oldest one could be what the user is about to restore
            if (reason != Reason.RESTORE) list().drop(MAX_VERSIONS).forEach { it.delete() }
        }
    }

    // Finding changes. Each mode has a layout of its own, so another mode isn't a change

    private fun getDescriptionFile(mode: Int) = File(folder, "signature-$mode")

    private fun readDescription(): String? = getDescriptionFile(currentMode).takeIf { it.exists() }?.readText()

    /** Returns a short text that is another one if anything on the home screen is different. */
    private suspend fun describeLayout(): String? = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) {
        val controller = LauncherAppState.getInstance(context).model.modelDbController
        val profile = LauncherAppState.getIDP(context)
        controller.query(COLUMNS, null, null, Favorites._ID)?.use { items ->
            var hash = 0L
            while (items.moveToNext()) {
                for (column in COLUMNS.indices) hash = hash * 31 + (items.getString(column)?.hashCode() ?: 0)
            }
            "${items.count}:$hash:${profile.numColumns}x${profile.numRows}+${profile.numDatabaseHotseatIcons}"
        }
    }

    companion object {
        private const val TAG = "LayoutHistory"
        private const val MAX_VERSIONS = 20
        private const val DELAY = 5_000L
        private val FILE_NAME = Regex("(\\d+)-(${Reason.entries.joinToString("|") { it.id }})(?:-(\\d+))?\\.zip")

        private val COLUMNS = arrayOf(
            Favorites.ITEM_TYPE,
            Favorites.CONTAINER,
            Favorites.SCREEN,
            Favorites.CELLX,
            Favorites.CELLY,
            Favorites.SPANX,
            Favorites.SPANY,
            Favorites.RANK,
            Favorites.TITLE,
            Favorites.INTENT,
            Favorites.APPWIDGET_PROVIDER,
        )

        @Volatile
        private var instance: LayoutHistory? = null

        fun getInstance(context: Context): LayoutHistory = instance ?: synchronized(this) {
            instance ?: LayoutHistory(context.applicationContext).also { instance = it }
        }
    }
}

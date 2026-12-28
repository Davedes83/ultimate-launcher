package app.ultimatelauncher.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import app.ultimatelauncher.data.LauncherDatabase
import app.ultimatelauncher.modes.ModesDatabase
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.themes.SavedThemes
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherFiles
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/** The names of the files in a backup, and where they belong on the phone. */
internal object BackupFiles {
    const val INFO = "backup.json"
    const val OLD_INFO = "info.pb"

    /** The first page, drawn when the backup was made. */
    const val PICTURE = "picture.webp"
    const val OLD_PICTURE = "screenshot.png"

    const val WALLPAPER = "wallpaper"
    const val OLD_WALLPAPER = "wallpaper.png"
    const val VIDEO = "video_wallpaper"

    // Databases
    const val LAYOUT = "launcher.db"
    const val APPS = "preferences"
    const val MODES = ModesDatabase.FILE_NAME

    // Settings
    const val SHARED_SETTINGS = "${LauncherFiles.SHARED_PREFERENCES_KEY}.xml"
    const val OWN_SETTINGS = "${UltimateSettings.FILE_NAME}.xml"

    /** Only in backups from before version 0.8. The settings take it over at the next start. */
    const val OLDEST_SETTINGS = "preferences.preferences_pb"

    // Pictures and fonts of the user
    private const val OWN = "files/"
    private val OWN_FOLDERS = listOf("icons", "customFonts", "googleFonts", "modes", SavedThemes.FOLDER)
    private val OWN_FILES = listOf("dock_picture")

    /** All pictures and fonts of the user, by their name in the backup. */
    fun listOwn(context: Context): Map<String, File> {
        val inFolders = OWN_FOLDERS.flatMap { folder ->
            File(context.filesDir, folder).listFiles().orEmpty().filter { it.isFile }.map { "$OWN$folder/${it.name}" to it }
        }
        val others = OWN_FILES.map { OWN + it to File(context.filesDir, it) }.filter { (_, file) -> file.exists() }
        return (inFolders + others).toMap()
    }

    /**
     * Returns where one of these files belongs, inside of the folder with the files of the app. It's null for
     * everything else, because a backup can come from somebody else and must not reach other files.
     */
    fun findOwnPath(name: String): String? {
        val path = name.removePrefix(OWN).takeIf { it != name } ?: return null
        val parts = path.split('/')
        val isKnown = when (parts.size) {
            1 -> parts[0] in OWN_FILES
            2 -> parts[0] in OWN_FOLDERS && parts[1].isNotBlank() && parts[1] != "." && parts[1] != ".."
            else -> false
        }
        return path.takeIf { isKnown }
    }

    fun getSharedPreferencesFolder(context: Context) = File(context.dataDir, "shared_prefs")

    fun getDatabasesFolder(context: Context): File = context.getDatabasePath(LAYOUT).parentFile!!

    /** Copies the databases to the [folder]. The launcher can't change them in the meantime. */
    suspend fun copyDatabases(context: Context, folder: File) {
        withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) {
            val controller = LauncherAppState.getInstance(context).model.modelDbController
            // The database is only open after the first use
            val layout = controller.db ?: throw IOException("There's no layout")
            layout.writeEverythingToFile()
            File(layout.path).copyTo(File(folder, LAYOUT), overwrite = true)
            // It's closed after each use
            context.getDatabasePath(MODES).takeIf { it.exists() }?.copyTo(File(folder, MODES), overwrite = true)
        }
        withContext(Dispatchers.IO) {
            val apps = LauncherDatabase.get(context).openHelper.writableDatabase
            apps.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            // Nothing can be written until the copy is done
            apps.beginTransactionNonExclusive()
            try {
                context.getDatabasePath(APPS).takeIf { it.exists() }?.copyTo(File(folder, APPS), overwrite = true)
            } finally {
                apps.endTransaction()
            }
        }
    }

    /** SQLite can keep the newest changes in a second file. */
    private fun SQLiteDatabase.writeEverythingToFile() = rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
}

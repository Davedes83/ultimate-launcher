package app.ultimatelauncher.backup

import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import android.widget.Toast
import app.ultimatelauncher.data.LauncherDatabase
import app.ultimatelauncher.grid.HomeGrid
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.put
import app.ultimatelauncher.video.VideoWallpaper
import com.android.launcher3.LauncherAppState
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.model.DeviceGridState
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Puts the content of a backup in the place of what the launcher has now.
 *
 * The running launcher has its settings and databases open, and would write over new ones. So [prepare] only puts
 * the new files in a folder next to them, already changed for this phone. After that, the launcher has to be started
 * again, and [finish] moves the files to their place before anything reads them.
 *
 * Nothing can go wrong half way: the folder isn't used until everything in it is complete, and a move that was
 * interrupted goes on at the next start.
 */
object Restorer {
    private const val TAG = "Restorer"

    /** The files in the folder have the same path as where they belong in the storage of the app. */
    private const val FOLDER = "restore"
    private const val DATABASES = "databases"
    private const val SETTINGS = "shared_prefs"
    private const val FILES = "files"

    /** This file is there once the folder is complete. It has the names of the databases that stay. */
    private const val READY = "ready"

    /** This file is there once the old files are gone. */
    private const val CLEARED = "cleared"

    private fun getFolder(context: Context) = File(context.filesDir, FOLDER)

    // While the launcher is running

    /**
     * Prepares the chosen [parts] of a [backup]. A wallpaper is shown right away. For a video, the user still has to
     * say yes to Android, see [VideoWallpaper.createSetIntent].
     */
    suspend fun prepare(context: Context, backup: Backup, parts: Set<BackupPart>, keepsMissingApps: Boolean) = withContext(Dispatchers.IO) {
        if (backup.isFromOther) return@withContext prepareOther(context, backup, keepsMissingApps)
        val folder = makeFolder(context)
        val hasHome = BackupPart.HOME in parts
        val hasWallpaper = BackupPart.WALLPAPER in parts
        Backup.read(context, backup.source) { name, input ->
            val ownPath = BackupFiles.findOwnPath(name)
            when {
                hasHome && ownPath != null -> input.saveTo(File(folder, "$FILES/$ownPath"))

                hasHome && name == BackupFiles.OLDEST_SETTINGS -> input.saveTo(File(folder, "$FILES/datastore/$name"))

                hasHome && name in listOf(BackupFiles.LAYOUT, BackupFiles.APPS, BackupFiles.MODES) -> input.saveTo(File(folder, "$DATABASES/$name"))

                hasHome && name in listOf(BackupFiles.SHARED_SETTINGS, BackupFiles.OWN_SETTINGS) -> input.saveTo(File(folder, "$SETTINGS/$name"))

                hasWallpaper && (name == BackupFiles.WALLPAPER || name == BackupFiles.OLD_WALLPAPER) ->
                    WallpaperManager.getInstance(context).setStream(input, null, true, WallpaperManager.FLAG_SYSTEM)

                hasWallpaper && name == BackupFiles.VIDEO -> VideoWallpaper.save(context, input)
            }
        }
        if (hasHome) prepareHome(context, folder, backup.info, keepsMissingApps, keptDatabases = emptySet()) else folder.deleteRecursively()
    }

    /** Only the home screen is replaced, and most settings stay. */
    private suspend fun prepareOther(context: Context, backup: Backup, keepsMissingApps: Boolean) = Backup.withTemporaryFolder(context) { files ->
        val other = OtherLayout(context, backup.source, files)
        val folder = makeFolder(context)
        val firstId = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) { LauncherAppState.getInstance(context).model.modelDbController.generateNewItemId() }
        other.write(File(folder, "$DATABASES/${BackupFiles.LAYOUT}"), firstId)

        val settings = UltimateSettings.get(context)
        settings.flush()
        listOf(BackupFiles.SHARED_SETTINGS, BackupFiles.OWN_SETTINGS)
            .forEach { File(BackupFiles.getSharedPreferencesFolder(context), it).copyTo(File(folder, "$SETTINGS/$it")) }
        changeSettings(context, folder, BackupFiles.SHARED_SETTINGS) {
            // Without these, the size of the new layout is used
            this -= listOf(settings.workspaceColumns.key, settings.workspaceRows.key, settings.hotseatColumns.key)
            this -= listOf(LauncherPrefs.WORKSPACE_SCREEN_ORDER.sharedPrefKey, LauncherPrefs.ADDED_PAGES.sharedPrefKey)
            other.iconPack?.let { this[settings.iconPackPackage.key] = it }
        }
        changeSettings(context, folder, BackupFiles.OWN_SETTINGS) {
            this -= settings.defaultHomePage.key
            if (other.coversTop) this[settings.enableSmartspace.key] = false
        }
        prepareHome(context, folder, BackupInfo(grid = other.grid), keepsMissingApps, keptDatabases = setOf(BackupFiles.APPS, BackupFiles.MODES))
    }

    private fun makeFolder(context: Context): File {
        val folder = getFolder(context)
        // One that was never finished could still be there
        File(folder, READY).delete()
        folder.deleteRecursively()
        listOf(DATABASES, SETTINGS, FILES).forEach { File(folder, it).mkdirs() }
        return folder
    }

    private fun InputStream.saveTo(file: File) {
        file.parentFile?.mkdirs()
        file.outputStream().use(::copyTo)
    }

    private fun prepareHome(context: Context, folder: File, info: BackupInfo, keepsMissingApps: Boolean, keptDatabases: Set<String>) {
        val databases = File(folder, DATABASES)
        val layout = File(databases, BackupFiles.LAYOUT)
        val preparer = LayoutPreparer(context, keepsMissingApps)
        if (!layout.exists() || !preparer.prepare(layout)) throw IOException("There's no layout")
        File(databases, BackupFiles.MODES).takeIf { it.exists() }?.let(preparer::prepare)

        // A newer version of the launcher could have added something that this one can't open
        val apps = File(databases, BackupFiles.APPS)
        if (apps.exists() && apps.readDatabaseVersion() > LauncherDatabase.VERSION) apps.delete()

        val newWidgets = info.widgets - preparer.keptWidgets
        SavedWidgets.remember(context, newWidgets)
        if (File(folder, "$SETTINGS/${BackupFiles.OWN_SETTINGS}").exists()) {
            changeSettings(context, folder, BackupFiles.OWN_SETTINGS) { forgetNumbers(newWidgets.keys) }
        }

        val name = changeSettings(context, folder, BackupFiles.SHARED_SETTINGS) { setGrid(context, info.grid) }
        if (!layout.renameTo(File(databases, name))) throw IOException("Can't rename the layout")

        File(folder, READY).writeText(keptDatabases.joinToString("\n"))
    }

    private fun File.readDatabaseVersion() = try {
        SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version }
    } catch (e: SQLiteException) {
        throw IOException("$name can't be opened", e)
    }

    /** Lets Android read and write the file with settings, under another name than the one in use. */
    private fun <T> changeSettings(context: Context, folder: File, name: String, change: MutableMap<String, Any?>.() -> T): T {
        val source = File(folder, "$SETTINGS/$name")
        val temporaryName = "restore_${UUID.randomUUID()}"
        val temporaryFile = File(BackupFiles.getSharedPreferencesFolder(context), "$temporaryName.xml")
        try {
            // Older backups don't have a file if nothing was set
            if (source.exists()) source.copyTo(temporaryFile)
            val settings: SharedPreferences = context.getSharedPreferences(temporaryName, Context.MODE_PRIVATE)
            val old = settings.all
            if (source.exists() && old.isEmpty() && source.length() > EMPTY_FILE_SIZE) throw IOException("$name can't be read")
            val new = old.toMutableMap()
            val result = new.change()
            val isSaved = settings.edit().run {
                clear()
                new.forEach { (key, value) -> put(key, value) }
                commit()
            }
            if (!isSaved) throw IOException("$name can't be saved")
            temporaryFile.copyTo(source, overwrite = true)
            return result
        } finally {
            context.deleteSharedPreferences(temporaryName)
        }
    }

    /** Returns the name that the layout must have. It depends on the size of the grid. */
    private fun MutableMap<String, Any?>.setGrid(context: Context, grid: BackupGrid?): String {
        val settings = UltimateSettings.get(context)

        // Old backups don't have a size that was the default in their version
        fun find(setting: Setting<Int>, size: Int?): Int {
            val value = (this[setting.key] as? Number)?.toInt() ?: size ?: throw IOException("The size of the grid isn't known")
            this[setting.key] = value
            return value
        }
        val columns = find(settings.workspaceColumns, grid?.columns)
        val rows = find(settings.workspaceRows, grid?.rows)
        val dock = find(settings.hotseatColumns, grid?.dock)
        val name = HomeGrid(rows, columns, dock).databaseName

        // The launcher compares these with the settings, to find out if it has to move everything to another grid
        this[DeviceGridState.KEY_WORKSPACE_SIZE] = "$columns,$rows"
        this[DeviceGridState.KEY_HOTSEAT_COUNT] = dock
        this[DeviceGridState.KEY_DB_FILE] = name
        // It remembers if there's no layout yet
        keys.removeAll { it.startsWith(NO_LAYOUT) }
        return name
    }

    private fun MutableMap<String, Any?>.forgetNumbers(widgets: Set<Int>) {
        val names = widgets.map { "#$it" }.toSet()
        (this[WITHOUT_GLASS] as? Set<*>)?.let { this[WITHOUT_GLASS] = it.filterIsInstance<String>().toSet() - names }
    }

    // At the next start

    /** Call this when the app starts, before anything reads the settings or a database. */
    fun finish(context: Context) {
        val folder = getFolder(context)
        if (!folder.exists()) return
        val ready = File(folder, READY)
        if (ready.exists()) {
            try {
                install(context, folder, keptDatabases = ready.readLines().filter { it.isNotEmpty() })
            } catch (e: IOException) {
                Log.e(TAG, "Can't restore the backup", e)
                Toast.makeText(context, R.string.backup_restore_error, Toast.LENGTH_LONG).show()
            }
        }
        // Without this file, the rest is never used
        ready.delete()
        folder.deleteRecursively()
    }

    private fun install(context: Context, folder: File, keptDatabases: List<String>) {
        val cleared = File(folder, CLEARED)
        if (!cleared.exists()) {
            // This also deletes the saved icons, which can look different with the new settings
            BackupFiles.getDatabasesFolder(context).listFiles().orEmpty()
                .filter { file -> keptDatabases.none { file.name.startsWith(it) } }
                .forEach { it.deleteRecursively() }
            cleared.createNewFile()
        }
        move(File(folder, DATABASES), BackupFiles.getDatabasesFolder(context))
        move(File(folder, FILES), context.filesDir)
        val settings = BackupFiles.getSharedPreferencesFolder(context)
        // Android would use an unfinished change in place of the new file
        File(folder, SETTINGS).listFiles().orEmpty().forEach { File(settings, "${it.name}.bak").delete() }
        move(File(folder, SETTINGS), settings)
    }

    private fun move(from: File, to: File) {
        to.mkdirs()
        from.listFiles().orEmpty().forEach { file ->
            val target = File(to, file.name)
            if (file.isDirectory) {
                move(file, target)
            } else if (!file.renameTo(target)) {
                throw IOException("Can't move $file")
            }
        }
    }

    private const val EMPTY_FILE_SIZE = 200
    private const val WITHOUT_GLASS = "widgets_without_glass"
    private const val NO_LAYOUT = "EMPTY_DATABASE_CREATED"
}

package app.ultimatelauncher.themes

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import app.ultimatelauncher.dock.DockPicture
import app.ultimatelauncher.dock.DockStyle
import app.ultimatelauncher.findApp
import app.ultimatelauncher.fonts.OwnFont
import app.ultimatelauncher.icons.IconPacks
import app.ultimatelauncher.settings.SettingsFile
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.LockScreenWallpaper
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.BuildConfig
import com.android.launcher3.Utilities
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * The themes of the user. Each one has up to three files with the same name: the description, the wallpaper and the
 * picture of the dock. The look before the last theme can also have the wallpaper of the lock screen. They're also in backups.
 */
class SavedThemes private constructor(private val context: Context) {
    private val settings = UltimateSettings.get(context)
    private val folder = File(context.filesDir, FOLDER)
    private val changes = Mutex()

    private val state = MutableStateFlow<List<Theme>?>(null)

    /** The newest one is the first. Null until they're loaded. */
    val themes: StateFlow<List<Theme>?> = state.asStateFlow()

    private val beforeState = MutableStateFlow<Theme?>(null)

    /** How everything looked before the user applied the last theme. */
    val before: StateFlow<Theme?> = beforeState.asStateFlow()

    suspend fun load() = change {}

    private suspend fun <T> change(block: () -> T): T = withContext(Dispatchers.IO) {
        changes.withLock {
            try {
                block()
            } finally {
                state.value = folder.listFiles().orEmpty()
                    .filter { it.name.endsWith(INFO) }
                    .map { it.name.removeSuffix(INFO) }
                    .filter { it != BEFORE }
                    .mapNotNull(::read)
                    .sortedByDescending { it.time }
                beforeState.value = read(BEFORE)
            }
        }
    }

    // Files

    /**
     * The keys are in files that people share, so they have to stay the same.
     *
     * @property next only for the look before another one: the one that came after it.
     * @property isOnLockScreen only for the look before another one, see [Theme.isOnLockScreen].
     */
    @Serializable
    private data class Info(val name: String = "", val look: JsonObject = JsonObject(emptyMap()), val art: WallpaperArt? = null, val iconPack: String? = null, val time: Long = 0, val app: String = "", val next: JsonObject? = null, val isOnLockScreen: Boolean = false)

    private fun getFile(id: String, end: String) = File(folder, id + end)

    private fun read(id: String): Theme? {
        val info = readInfo(id) ?: return null
        val picture = getFile(id, WALLPAPER).takeIf { it.exists() }
        val wallpaper = info.art?.takeIf { it.isValid }?.let(ThemeWallpaper::Art) ?: picture?.let(ThemeWallpaper::Picture)
        return Theme(id, info.name, Look.of(info.look).onlyValid(settings.look), wallpaper, getFile(id, DOCK).takeIf { it.exists() }, info.iconPack, info.time, info.isOnLockScreen, getFile(id, LOCK_SCREEN).takeIf { it.exists() })
    }

    private fun readInfo(id: String): Info? = try {
        SettingsFile.JSON.decodeFromString<Info>(getFile(id, INFO).readText())
    } catch (e: IOException) {
        Log.d(TAG, "There's no theme $id", e)
        null
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "The theme $id is broken", e)
        null
    }

    private fun write(id: String, info: Info) {
        folder.mkdirs()
        create(getFile(id, INFO)) { it.writeText(SettingsFile.JSON.encodeToString(info)) }
    }

    /** If there's no space left, for example, the [file] stays as it was. */
    private fun create(file: File, write: (File) -> Unit) {
        val new = File(file.path + ".new")
        try {
            write(new)
            if (!new.renameTo(file)) throw IOException("Can't create $file")
        } finally {
            new.delete()
        }
    }

    /** Half a theme is worse than none. */
    private inline fun createAll(id: String, write: () -> Unit) {
        var isDone = false
        try {
            write()
            isDone = true
        } finally {
            if (!isDone) delete(id)
        }
    }

    private fun Theme.toInfo(name: String = this.name, time: Long = System.currentTimeMillis()) = Info(name, look.toJson(), (wallpaper as? ThemeWallpaper.Art)?.art, iconPack, time, BuildConfig.VERSION_DISPLAY_NAME.substringBefore(' '))

    private fun newId(): String = System.currentTimeMillis().toString(36)

    private fun delete(id: String) = listOf(INFO, WALLPAPER, DOCK, LOCK_SCREEN).forEach { getFile(id, it).delete() }

    // Changes

    /** Saves how everything looks now. */
    @Throws(IOException::class)
    suspend fun saveNow(name: String): String = change { newId().also { saveNow(it, name) { file -> saveWallpaperPicture(file) } } }

    /**
     * For the way back after another theme. Somebody who tries several themes gets back to their own look, and not
     * to the theme before the last one.
     *
     * @param hasWallpaper whether the theme changes that too.
     * @param withLockScreen whether the theme changes that wallpaper too.
     */
    @Throws(IOException::class)
    suspend fun keepBefore(hasWallpaper: Boolean, withLockScreen: Boolean) = change {
        if (isNextInUse()) {
            keepWallpapers(hasWallpaper, withLockScreen)
        } else {
            delete(BEFORE)
            createAll(BEFORE) {
                saveNow(BEFORE, "") {}
                DockPicture.copyTo(context, getFile(BEFORE, DOCK))
                keepWallpapers(hasWallpaper, withLockScreen)
            }
        }
    }

    /** Also if it isn't the first theme, because the ones until now may have left the wallpapers as they were. */
    private fun keepWallpapers(hasWallpaper: Boolean, withLockScreen: Boolean) {
        val wallpaper = getFile(BEFORE, WALLPAPER)
        if (hasWallpaper && !wallpaper.exists() && canKeepWallpaper()) create(wallpaper, ::copyWallpaper)
        if (withLockScreen) keepLockScreen()
    }

    private fun keepLockScreen() {
        val info = readInfo(BEFORE) ?: return
        val picture = getFile(BEFORE, LOCK_SCREEN)
        if (info.isOnLockScreen || picture.exists()) return
        if (LockScreenWallpaper.isLikeHome(context)) {
            write(BEFORE, info.copy(isOnLockScreen = true))
        } else if (LockScreenWallpaper.canKeep(context)) {
            create(picture) { LockScreenWallpaper.copyTo(context, it) }
        }
    }

    /** Call this when the new theme is in use. */
    @Throws(IOException::class)
    suspend fun rememberNext() = change { readInfo(BEFORE)?.let { write(BEFORE, it.copy(next = Look.now(settings).toJson())) } }

    /** Whether everything still looks as the last theme made it. */
    suspend fun isLastThemeInUse(): Boolean = change { isNextInUse() }

    private fun isNextInUse() = readInfo(BEFORE)?.next?.let { Look.isStill(settings, Look.of(it)) } == true

    fun canKeepWallpaper() = WallpaperPicture.canCopy(context)

    suspend fun forgetBefore() = change { delete(BEFORE) }

    private fun saveNow(id: String, name: String, saveWallpaper: (File) -> Unit) {
        val look = Look.now(settings).let { if (ThemeWallpapers.get(context).areInUse) it else it.without(settings.themeWallpapers) }
        val pack = look[settings.iconPackPackage]
        val iconPack = IconPacks.INSTANCE.get(context)[pack]?.label.takeIf { pack.isNotEmpty() }
        // One that the launcher draws itself doesn't need a picture
        val art = look[settings.themeWallpapers]?.get(Utilities.isDarkTheme(context))
        createAll(id) {
            write(id, Info(name, look.toJson(), art, iconPack, System.currentTimeMillis(), BuildConfig.VERSION_DISPLAY_NAME.substringBefore(' ')))
            if (look[settings.dockStyle] == DockStyle.PICTURE) DockPicture.copyTo(context, getFile(id, DOCK))
            if (art == null) saveWallpaper(getFile(id, WALLPAPER))
        }
    }

    /** As large as the screen, because it can be shared. */
    private fun saveWallpaperPicture(file: File) {
        val picture = WallpaperPicture.load(context, context.getScreenSize().first) ?: return
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
    }

    /** Exactly as it is. The file is empty for the one that came with the phone. */
    private fun copyWallpaper(file: File) = file.outputStream().use { output -> WallpaperPicture.open(context)?.use { it.copyTo(output) } }

    /** Saves a theme that isn't one of these yet. */
    @Throws(IOException::class)
    suspend fun add(theme: Theme, name: String): String = change { newId().also { write(it, theme.toInfo(name)) } }

    @Throws(IOException::class)
    suspend fun rename(theme: Theme, name: String) = change { write(theme.id, theme.toInfo(name, theme.time)) }

    suspend fun delete(theme: Theme) = change { delete(theme.id) }

    // Sharing

    /** Fonts of the user stay on the phone, because they may not be free to share. */
    suspend fun export(theme: Theme, output: OutputStream) = withContext(Dispatchers.IO) {
        val fonts = with(settings) { listOf(mainFont, fontWorkspace, fontHeading, fontHeadingMedium, fontBody, fontBodyMedium) }
        val look = theme.look.without(*fonts.filter { theme.look[it] is OwnFont }.toTypedArray())
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(INFO_ENTRY))
            zip.write(SettingsFile.JSON.encodeToString(theme.copy(look = look).toInfo()).encodeToByteArray())
            listOf(WALLPAPER_ENTRY to (theme.wallpaper as? ThemeWallpaper.Picture)?.file, DOCK_ENTRY to theme.dockPicture).forEach { (name, file) ->
                if (file != null) {
                    zip.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zip) }
                }
            }
        }
    }

    /** Adds a theme from a file. Somebody else can have made it, so nothing in it is trusted. */
    suspend fun import(input: InputStream): Theme = change {
        val id = newId()
        folder.mkdirs()
        try {
            var info: Info? = null
            ZipInputStream(input.buffered()).use { zip ->
                generateSequence { zip.nextEntry }.take(MAX_ENTRIES).forEach { entry ->
                    when (entry.name) {
                        INFO_ENTRY -> info = SettingsFile.JSON.decodeFromString<Info>(zip.readAtMost(MAX_INFO).decodeToString())
                        WALLPAPER_ENTRY -> savePicture(zip.readAtMost(MAX_PICTURE), getFile(id, WALLPAPER))
                        DOCK_ENTRY -> savePicture(zip.readAtMost(MAX_PICTURE), getFile(id, DOCK))
                    }
                }
            }
            val found = info ?: throw IOException("This isn't a theme")
            val look = Look.of(found.look).onlyValid(settings.look).withinLimits(settings)
            write(id, Info(cleanName(found.name), look.toJson(), found.art, found.iconPack?.let(::cleanName), System.currentTimeMillis(), found.app.take(20)))
            read(id) ?: throw IOException("Can't read the theme again")
        } catch (e: IOException) {
            delete(id)
            throw e
        } catch (e: IllegalArgumentException) {
            delete(id)
            throw IOException("The theme is broken", e)
        }
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val result = java.io.ByteArrayOutputStream()
        val part = ByteArray(16 * 1024)
        while (true) {
            val count = read(part)
            if (count < 0) return result.toByteArray()
            result.write(part, 0, count)
            if (result.size() > limit) throw IOException("The file is too large")
        }
    }

    private fun savePicture(bytes: ByteArray, file: File) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth !in 1..MAX_SIDE || options.outHeight !in 1..MAX_SIDE) throw IOException("This isn't a picture")
        file.writeBytes(bytes)
    }

    companion object {
        private const val TAG = "SavedThemes"

        /** In the files of the app. */
        const val FOLDER = "themes"
        const val FILE_EXTENSION = "launchertheme"
        private const val BEFORE = "before"

        // Ends of the names of the files
        private const val INFO = ".json"
        private const val WALLPAPER = ".wallpaper"
        private const val DOCK = ".dock"
        private const val LOCK_SCREEN = ".lock"

        // In a shared theme
        private const val INFO_ENTRY = "theme.json"
        private const val WALLPAPER_ENTRY = "wallpaper"
        private const val DOCK_ENTRY = "dock_picture"

        // Limits for themes of others
        private const val MAX_ENTRIES = 10
        private const val MAX_INFO = 256 * 1024
        private const val MAX_PICTURE = 40 * 1024 * 1024
        private const val MAX_SIDE = 10_000
        private const val MAX_NAME = 40

        private const val QUALITY = 94

        fun cleanName(name: String) = name.filterNot { it.isISOControl() }.trim().take(MAX_NAME)

        @SuppressLint("StaticFieldLeak") // It's the context of the app
        @Volatile
        private var instance: SavedThemes? = null

        fun get(context: Context): SavedThemes = instance ?: synchronized(this) {
            instance ?: SavedThemes(context.findApp()).also { instance = it }
        }
    }
}

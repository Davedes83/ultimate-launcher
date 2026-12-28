package app.ultimatelauncher.themes

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import androidx.annotation.WorkerThread
import app.ultimatelauncher.crash.Trouble
import app.ultimatelauncher.findApp
import app.ultimatelauncher.home.HomeRestarts
import app.ultimatelauncher.settings.SettingsFile
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.OwnWallpaper
import app.ultimatelauncher.wallpaper.WallpaperLook
import com.android.launcher3.Utilities
import java.io.File
import java.io.IOException
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.ForkJoinWorkerThread
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/** The wallpaper of a theme while the launcher is light, and the one while it's dark. */
@Serializable
data class ArtPair(val light: WallpaperArt, val dark: WallpaperArt) {
    val isValid get() = light.isValid && dark.isValid

    operator fun get(isDark: Boolean) = if (isDark) dark else light

    fun toText() = SettingsFile.JSON.encodeToString(this)

    companion object {
        fun parse(text: String): ArtPair? = SettingsFile.JSON.decodeFromString<ArtPair>(text).takeIf { it.isValid }
    }
}

/**
 * Changes the wallpaper of a theme together with the dark mode of the phone, as long as it's still the wallpaper of
 * the theme. See [UltimateSettings.themeWallpapers].
 */
class ThemeWallpapers private constructor(private val context: Context) : ComponentCallbacks {
    private val settings = UltimateSettings.get(context)
    private val folder = File(context.cacheDir, "theme_wallpapers")

    /** How many themes are about to change everything. */
    private val changes = AtomicInteger()
    private val isBusy get() = changes.get() > 0

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** For what nobody waits for. */
    private val quiet by lazy { ForkJoinPool(2, { pool -> QuietThread(pool) }, null, true) }
    private val waiting = Handler(Looper.getMainLooper())

    /** Whether the wallpaper is still one of these. */
    val areInUse: Boolean get() = settings.themeWallpapers.value?.let { nameOf(it.light) == OwnWallpaper.findName(context) || nameOf(it.dark) == OwnWallpaper.findName(context) } == true

    private fun start() {
        context.registerComponentCallbacks(this)
        WallpaperLook.get(context).addListener(::update)
        settings.launcherTheme.onChange(::update)
        update()
    }

    override fun onConfigurationChanged(newConfig: Configuration) = update()

    @Deprecated("Deprecated in Java")
    override fun onLowMemory() = Unit

    suspend fun <T> whileBusy(block: suspend () -> T): T {
        changes.incrementAndGet()
        try {
            return block()
        } finally {
            changes.decrementAndGet()
            update()
        }
    }

    /** Shows the right one of the two wallpapers. */
    private fun update() {
        scope.launch {
            val pair = settings.themeWallpapers.value
            if (pair == null || isBusy) return@launch
            val change = scope.launch(Dispatchers.IO) { change(pair) }
            // The home screen starts again for the other mode anyway, and then it has the new wallpaper and its colors too
            if (areInUse && !isShown(pair)) {
                HomeRestarts.holdBack {
                    withTimeoutOrNull(PATIENCE) {
                        change.join()
                        delay(COLORS)
                    }
                }
            }
        }
    }

    private fun isShown(pair: ArtPair) = OwnWallpaper.findName(context) == nameOf(pair[Utilities.isDarkTheme(context)])

    @Synchronized
    private fun change(pair: ArtPair) {
        if (isBusy || settings.themeWallpapers.value != pair) return
        if (!areInUse) {
            // The user has chosen another wallpaper, which stays the same in both modes
            settings.themeWallpapers.reset()
            return
        }
        val isDark = Utilities.isDarkTheme(context)
        try {
            if (!isShown(pair)) show(pair[isDark], OwnWallpaper.isOnLockScreen(context))
            prepareLater(pair, !isDark)
        } catch (e: IOException) {
            Log.e(TAG, "Can't change the wallpaper", e)
        } catch (e: RuntimeException) {
            // Some work policies don't allow it
            Log.e(TAG, "Can't change the wallpaper", e)
        }
    }

    /** Makes the [art] the wallpaper of the phone, also on the lock screen if the user wants that. */
    @WorkerThread
    @Synchronized
    @Throws(IOException::class)
    fun show(art: WallpaperArt, withLockScreen: Boolean) {
        val picture = findFile(art).also { if (!it.exists()) save(art.paint(), it) }
        Trouble.note("wallpaper painted")
        OwnWallpaper.set(context, nameOf(art), withLockScreen) { output -> picture.inputStream().use { it.copyTo(output) } }
    }

    /**
     * Painting a large picture takes a moment, so the other one is already there when the mode changes. The home screen starts
     * again after a new theme and needs the whole processor, so this waits until that's over.
     */
    private fun prepareLater(pair: ArtPair, isDark: Boolean) {
        val file = findFile(pair[isDark])
        waiting.removeCallbacksAndMessages(null)
        if (file.exists()) return
        waiting.postDelayed({ quiet.execute { prepare(pair, isDark, file) } }, WAIT)
    }

    private fun prepare(pair: ArtPair, isDark: Boolean, file: File) {
        fun isWanted() = !isBusy && !file.exists() && settings.themeWallpapers.value == pair
        if (!isWanted()) return
        val picture = pair[isDark].paint()
        try {
            synchronized(this) { if (isWanted()) save(picture, file) }
        } catch (e: IOException) {
            Log.e(TAG, "Can't save the wallpaper", e)
        }
    }

    private fun WallpaperArt.paint(): Bitmap {
        val (width, height) = context.getScreenSize()
        return paint(width, height)
    }

    private fun findFile(art: WallpaperArt): File {
        val (width, height) = context.getScreenSize()
        return File(folder, "${nameOf(art).hashCode().toUInt()}_${width}x$height.jpg")
    }

    private fun save(picture: Bitmap, file: File) {
        folder.mkdirs()
        // Only these two are needed
        folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(1).forEach { it.delete() }
        val new = File(folder, "new")
        new.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        if (!new.renameTo(file)) throw IOException("Can't save the wallpaper")
    }

    /** Everything else is more important. */
    private class QuietThread(pool: ForkJoinPool) : ForkJoinWorkerThread(pool) {
        override fun onStart() {
            super.onStart()
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        }
    }

    companion object {
        private const val TAG = "ThemeWallpapers"
        private const val QUALITY = 97
        private const val WAIT = 15_000L
        private const val PATIENCE = 4_000L
        private const val COLORS = 1_000L

        /** For [OwnWallpaper], to find out later whether it's still this one. */
        internal fun nameOf(art: WallpaperArt) = SettingsFile.JSON.encodeToString(art)

        @Volatile
        private var instance: ThemeWallpapers? = null

        fun get(context: Context): ThemeWallpapers = instance ?: synchronized(this) {
            instance ?: ThemeWallpapers(context.findApp()).also {
                instance = it
                it.start()
            }
        }
    }
}

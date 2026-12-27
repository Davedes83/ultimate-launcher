package app.ultimatelauncher.themes

import android.app.WallpaperManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.annotation.StringRes
import app.ultimatelauncher.crash.Trouble
import app.ultimatelauncher.dock.DockPicture
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.home.HomeRestarts
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.wallpaper.LockScreenWallpaper
import app.ultimatelauncher.wallpaper.OwnWallpaper
import com.android.launcher3.R
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield

/** @property text tells the user about it. */
enum class ThemeResult(@param:StringRes val text: Int) {
    DONE(R.string.theme_applied),

    /** Everything else has changed. */
    NO_WALLPAPER(R.string.theme_wallpaper_error),

    /** There would have been no way back. */
    NOTHING_CHANGED(R.string.theme_not_applied),
}

/** Puts a [Theme] on the home screen. That's never left half done, new colors make Android start the settings again meanwhile. */
object ThemeChanger {
    private const val TAG = "ThemeChanger"

    /** How long the look and the user wait for the wallpaper. */
    private const val PATIENCE = 5_000L

    private const val COLORS = 1_000L

    /** Goes on if Android needs longer for the wallpaper. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Each one uses the files that the last one leaves or deletes, so they come one after the other. */
    private val changes = Mutex()

    /** Android can still be busy with the one of the last theme. */
    private val wallpapers = Mutex()
    private val busy = MutableStateFlow(false)

    /** Whether a theme is on its way to the home screen, or the look from before. */
    val isBusy: StateFlow<Boolean> = busy.asStateFlow()

    suspend fun apply(context: Context, theme: Theme, withWallpaper: Boolean): ThemeResult = withContext(NonCancellable) {
        val wallpaper = changeAlone {
            val saved = SavedThemes.get(context)
            val settings = UltimateSettings.get(context)
            val hasWallpaper = withWallpaper && theme.wallpaper != null
            val withLockScreen = hasWallpaper && settings.themeLockScreen.value
            if (!tryTo("keep the look from before") { saved.keepBefore(hasWallpaper, withLockScreen) }) return@changeAlone null
            use(context, theme.withAllIconsThemed(settings), hasWallpaper, withLockScreen).also {
                tryTo("remember the theme") { saved.rememberNext() }
            }
        }
        when {
            wallpaper == null -> ThemeResult.NOTHING_CHANGED
            withTimeoutOrNull(PATIENCE) { wallpaper.await() } == false -> ThemeResult.NO_WALLPAPER
            else -> ThemeResult.DONE
        }
    }

    /**
     * Goes back to the look before the last theme.
     *
     * @return false if only the wallpaper couldn't be changed. Then the user can try it again.
     */
    suspend fun undo(context: Context): Boolean = withContext(NonCancellable) {
        changeAlone {
            val saved = SavedThemes.get(context)
            // After a second tap it's already back
            val before = saved.before.value ?: return@changeAlone true
            val wallpaper = use(context, before, hasWallpaper = before.wallpaper != null, withLockScreen = before.isOnLockScreen)
            // Its picture is one of the files that go away
            wallpaper.await().also { isDone -> if (isDone) saved.forgetBefore() }
        }
    }

    private suspend fun <T> changeAlone(change: suspend () -> T): T = changes.withLock {
        busy.value = true
        try {
            change()
        } finally {
            busy.value = false
        }
    }

    /** With themed icons, all icons have to follow the theme. Some apps don't have a picture for that, so the launcher makes one. */
    private fun Theme.withAllIconsThemed(s: UltimateSettings) = if (look[s.themedIcons] || look[s.drawerThemedIcons]) copy(look = look.with(s.forceIconMonochrome, true)) else this

    /**
     * The look doesn't wait long for the wallpaper, because Android can need half a minute to say that a new one is there.
     *
     * @return whether the wallpaper could be changed, as soon as that's known.
     */
    private suspend fun use(context: Context, theme: Theme, hasWallpaper: Boolean, withLockScreen: Boolean): Deferred<Boolean> {
        Trouble.watch()
        Trouble.note("theme ${theme.id} ${(theme.wallpaper as? ThemeWallpaper.Art)?.art?.kind}, wallpaper $hasWallpaper, lock screen $withLockScreen")
        val wallpaper = CompletableDeferred<Boolean>()
        val look = CompletableDeferred<Unit>()
        scope.launch {
            // Nothing else may change the wallpaper until the look is there too
            ThemeWallpapers.get(context).whileBusy {
                wallpaper.complete(wallpapers.withLock { setWallpapers(context, theme, hasWallpaper, withLockScreen) })
                look.await()
            }
        }
        try {
            HomeRestarts.holdBack {
                // First the wallpaper, because the texts have to fit to it
                val isDone = withTimeoutOrNull(PATIENCE) { wallpaper.await() }
                Trouble.note("wallpaper done: ${isDone ?: "not yet"}")
                setLook(context, theme, isWallpaperNew = hasWallpaper && isDone != false)
                Trouble.note("look done")
                // Android makes its own colors out of the new wallpaper, and the home screen needs these as well
                if (hasWallpaper) delay(COLORS)
            }
        } finally {
            look.complete(Unit)
        }
        return wallpaper
    }

    private fun setWallpapers(context: Context, theme: Theme, hasWallpaper: Boolean, withLockScreen: Boolean): Boolean {
        val settings = UltimateSettings.get(context)
        val isDark = theme.isDark(settings, GlassTone.isPhoneDark(context))
        val isDone = !hasWallpaper || setWallpaper(context, theme.getWallpaper(settings, isDark), withLockScreen)
        val isLockScreenDone = theme.lockPicture?.let { tryTo("change the lock screen") { LockScreenWallpaper.set(context, it) } } ?: true
        return isDone && isLockScreenDone
    }

    private suspend fun setLook(context: Context, theme: Theme, isWallpaperNew: Boolean) {
        val settings = UltimateSettings.get(context)
        val look = theme.look.onlyInstalled(context, settings).let {
            // The wallpaper that stays can also have two versions
            if (isWallpaperNew) it else it.with(settings.themeWallpapers, settings.themeWallpapers.value)
        }.withPersonal(context, settings)
        withContext(Dispatchers.IO) { theme.dockPicture?.let { tryTo("take the picture of the dock") { DockPicture.replace(context, it) } } }
        withContext(Dispatchers.Main) {
            look.restore(settings.look)
            settings.lookBefore.reset()
            // Some parts of the launcher only learn about it with the next messages
            repeat(2) { yield() }
        }
    }

    /** Many themes don't say where At a Glance is, for example. Then it's where the user had it before trying themes. */
    private fun Look.withPersonal(context: Context, s: UltimateSettings): Look {
        val (known, unknown) = Look.getPersonal(s).filterNot { it in this }.partition { SavedThemes.get(context).before.value?.look?.contains(it) == true }
        return withOnes(SavedThemes.get(context).before.value?.look ?: Look.NONE, known).withOnes(Look.now(s), unknown)
    }

    private fun setWallpaper(context: Context, wallpaper: ThemeWallpaper?, withLockScreen: Boolean): Boolean = tryTo("change the wallpaper") {
        when (wallpaper) {
            null -> Unit

            is ThemeWallpaper.Art -> ThemeWallpapers.get(context).show(wallpaper.art, withLockScreen)

            is ThemeWallpaper.Picture -> if (!wallpaper.file.exists()) {
                throw FileNotFoundException(wallpaper.file.path)
            } else if (wallpaper.file.length() == 0L) {
                // The one that came with the phone
                WallpaperManager.getInstance(context).clear(if (withLockScreen) WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK else WallpaperManager.FLAG_SYSTEM)
            } else {
                OwnWallpaper.set(context, withLockScreen = withLockScreen) { output -> wallpaper.file.inputStream().use { it.copyTo(output) } }
            }
        }
    }

    private inline fun tryTo(task: String, block: () -> Unit): Boolean = try {
        block()
        true
    } catch (e: IOException) {
        Log.e(TAG, "Can't $task", e)
        false
    } catch (e: RuntimeException) {
        // Some work policies don't allow another wallpaper
        Log.e(TAG, "Can't $task", e)
        false
    }

    /** Whether this [look] needs an icon pack that the phone doesn't have. */
    fun needsIconPack(context: Context, look: Look): Boolean = isMissing(context, look, UltimateSettings.get(context).iconPackPackage)

    private fun isMissing(context: Context, look: Look, pack: Setting<String>): Boolean {
        val name = look[pack].ifEmpty { return false }
        return try {
            context.packageManager.getApplicationInfo(name, 0)
            false
        } catch (_: PackageManager.NameNotFoundException) {
            true
        }
    }

    private fun Look.onlyInstalled(context: Context, s: UltimateSettings): Look {
        val missing = listOf(s.iconPackPackage, s.themedIconPackPackage).filter { isMissing(context, this, it) }
        return without(*missing.toTypedArray())
    }
}

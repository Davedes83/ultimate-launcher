package app.ultimatelauncher.themes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import androidx.annotation.WorkerThread
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import java.io.File
import kotlin.math.max

/**
 * How everything looks, with a name.
 *
 * @property id the name of its files, or a name of its own if it doesn't have any.
 * @property dockPicture only if the dock shows a picture of the user.
 * @property iconPack the name of the icon pack for people who don't have it.
 * @property isOnLockScreen only for the look before another one: whether its wallpaper was on the lock screen too.
 * @property lockPicture only for the look before another one, if the lock screen had a wallpaper of its own.
 */
data class Theme(
    val id: String,
    val name: String,
    val look: Look,
    val wallpaper: ThemeWallpaper? = null,
    val dockPicture: File? = null,
    val iconPack: String? = null,
    val time: Long = 0,
    val isOnLockScreen: Boolean = false,
    val lockPicture: File? = null,
)

/** Whether the launcher is dark with this theme, now or while the phone is in the mode [isPhoneDark]. */
fun Theme.isDark(s: UltimateSettings, isPhoneDark: Boolean) = when (look[s.launcherTheme]) {
    ThemeChoice.DARK -> true
    ThemeChoice.LIGHT -> false
    else -> isPhoneDark
}

/** The wallpaper for one of the modes. Most themes of the user only have one for both. */
fun Theme.getWallpaper(s: UltimateSettings, isDark: Boolean): ThemeWallpaper? = look[s.themeWallpapers]?.let { ThemeWallpaper.Art(it[isDark]) } ?: wallpaper

/** The same theme, but always light, always dark, or like the phone. See [ThemeChoice]. */
fun Theme.withMode(s: UltimateSettings, mode: String): Theme {
    val art = (wallpaper as? ThemeWallpaper.Art)?.art
    val new = look.with(s.launcherTheme, mode)
    return copy(look = if (art == null || look[s.themeWallpapers] != null) new else new.with(s.themeWallpapers, art.toPair()))
}

/** The wallpaper of a [Theme]. */
sealed interface ThemeWallpaper {

    /** Returns null if the picture is broken. */
    @WorkerThread
    fun load(width: Int, height: Int): Bitmap?

    /** The launcher draws it. */
    data class Art(val art: WallpaperArt) : ThemeWallpaper {
        override fun load(width: Int, height: Int) = art.paint(width, height)
    }

    data class Picture(val file: File) : ThemeWallpaper {
        override fun load(width: Int, height: Int): Bitmap? {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            options.inJustDecodeBounds = false
            options.inSampleSize = Integer.highestOneBit(minOf(options.outWidth / width, options.outHeight / height).coerceAtLeast(1))
            return BitmapFactory.decodeFile(file.path, options)?.cropTo(width, height)
        }
    }
}

/** The middle of the picture in another size, so that it fills all of it. */
internal fun Bitmap.cropTo(width: Int, height: Int): Bitmap {
    val scale = max(width / this.width.toFloat(), height / this.height.toFloat())
    val matrix = Matrix().apply {
        setScale(scale, scale)
        postTranslate((width - this@cropTo.width * scale) / 2, (height - this@cropTo.height * scale) / 2)
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { Canvas(it).drawBitmap(this, matrix, Paint(Paint.FILTER_BITMAP_FLAG)) }
}

/** The size of the screen, held upright. */
internal fun Context.getScreenSize(): Pair<Int, Int> {
    val mode = getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(android.view.Display.DEFAULT_DISPLAY).mode
    return listOf(mode.physicalWidth, mode.physicalHeight).sorted().let { it[0] to it[1] }
}

package app.ultimatelauncher.wallpaper

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.drawable.toDrawable
import app.ultimatelauncher.glass.GlassWallpaper
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Utilities

/** Makes the wallpaper a bit darker while the launcher is dark. Android itself never changes it. */
object WallpaperDim {
    private const val COLOR = 0x52000000

    /** What lies on the wallpaper, or a clear color. */
    @ColorInt
    fun getColor(context: Context): Int {
        val isOn = UltimateSettings.get(context).dimWallpaper.value && Utilities.isDarkTheme(context.applicationContext)
        return if (isOn) COLOR else Color.TRANSPARENT
    }

    /** The home screen starts again when the theme or the setting changes, so it only needs this when it starts. */
    fun start(homeScreen: Activity) {
        val color = getColor(homeScreen)
        // Without one, nothing has to be drawn at all
        if (color != Color.TRANSPARENT) homeScreen.window.setBackgroundDrawable(color.toDrawable())
        GlassWallpaper.updateDim(homeScreen)
    }

    /** The same for a [picture] of the wallpaper. */
    fun apply(picture: Bitmap, @ColorInt color: Int): Bitmap {
        if (color == Color.TRANSPARENT) return picture
        val result = if (picture.isMutable) picture else picture.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(result).drawColor(color)
        return result
    }
}

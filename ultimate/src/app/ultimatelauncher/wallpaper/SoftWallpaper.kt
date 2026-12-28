package app.ultimatelauncher.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.View
import androidx.annotation.WorkerThread
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import app.ultimatelauncher.glass.BoxBlur
import app.ultimatelauncher.glass.GlassWallpaper
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.video.VideoWallpaper
import com.android.launcher3.Launcher
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Blurs the whole wallpaper, so icons and texts stand out more. Android can't do it for a launcher, so a blurred
 * picture of the wallpaper lies on the real one. Nothing is drawn as long as the launcher can't see the wallpaper.
 */
class SoftWallpaper private constructor(private val home: View, private val strength: Float) :
    Drawable(),
    DefaultLifecycleObserver {

    private val context = home.context
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var picture: Bitmap? = null
    private var isLoading = false
    private val onWallpaperChanged = WallpaperLook.Listener(::load)

    override fun onCreate(owner: LifecycleOwner) {
        WallpaperLook.get(context).addListener(onWallpaperChanged)
        GlassWallpaper.follow(this)
    }

    /** The user may be back from allowing it. */
    override fun onStart(owner: LifecycleOwner) {
        if (picture == null) load()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        WallpaperLook.get(context).removeListener(onWallpaperChanged)
        GlassWallpaper.unfollow(this)
    }

    private fun load() {
        if (isLoading) return
        isLoading = true
        val dim = WallpaperDim.getColor(context)
        UI_HELPER_EXECUTOR.execute {
            val new = createPicture()?.let { WallpaperDim.apply(it, dim) }
            MAIN_EXECUTOR.execute {
                isLoading = false
                picture = new
                invalidateSelf()
            }
        }
    }

    @WorkerThread
    private fun createPicture(): Bitmap? {
        // It would stand still
        if (VideoWallpaper.isInUse(context)) return null
        // In relation to the width of the screen. More steps for a slight blur, where they can be seen
        val radius = MAX_RADIUS * strength.pow(1.5f)
        val width = (PIXELS / radius).coerceIn(MIN_WIDTH, MAX_WIDTH).roundToInt()
        return WallpaperPicture.load(context, width)?.let { BoxBlur.apply(it, (width * radius).roundToInt().coerceAtLeast(1)) }
    }

    override fun draw(canvas: Canvas) {
        val picture = picture ?: return
        val screen = WallpaperMap.Screen(home.width.toFloat(), home.height.toFloat(), GlassWallpaper.getOffset(), home.layoutDirection == View.LAYOUT_DIRECTION_RTL)
        canvas.drawBitmap(picture, screen.place(picture.width, picture.height), paint)
    }

    override fun setAlpha(alpha: Int) = Unit

    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    companion object {
        private const val MAX_RADIUS = 0.07f

        /** The radius in the small picture. */
        private const val PIXELS = 5f
        private const val MIN_WIDTH = 72f
        private const val MAX_WIDTH = 720f

        /** @param home the view that is behind everything else on the home screen. */
        fun start(launcher: Launcher, home: View) {
            val settings = UltimateSettings.get(launcher)
            if (!settings.enableWallpaperBlur.value || settings.wallpaperBlur.value == 0) return
            val wallpaper = SoftWallpaper(home, settings.wallpaperBlur.value / 100f)
            home.background = wallpaper
            launcher.lifecycle.addObserver(wallpaper)
        }
    }
}

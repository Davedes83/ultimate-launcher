package app.ultimatelauncher.glass

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import androidx.annotation.UiThread
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.video.VideoWallpaper
import app.ultimatelauncher.wallpaper.WallpaperDim
import app.ultimatelauncher.wallpaper.WallpaperLook
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.Utilities
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR
import java.util.EnumMap

/**
 * The wallpaper as it looks through glass. All the glass on the screen shares these pictures, and they're
 * only made for the kinds of glass that are in use.
 */
@UiThread
object GlassWallpaper {
    /**
     * How much the glass blurs.
     *
     * @property width of the part of the picture that is on the screen. A strong blur doesn't need many pixels.
     * @property radius in pixels of this picture.
     */
    enum class Blur(val width: Int, val radius: Int) {
        LIGHT(720, 2),
        MEDIUM(216, 6),
        STRONG(72, 5),
        ;

        companion object {
            /** Returns null if this kind of glass doesn't blur anything. */
            fun of(kind: GlassKind) = when (kind) {
                GlassKind.NONE, GlassKind.COLOR, GlassKind.THEME, GlassKind.CLEAR -> null
                GlassKind.GLASS -> MEDIUM
                GlassKind.FROSTED -> STRONG
                GlassKind.LIQUID -> LIGHT
            }
        }
    }

    private val users = mutableSetOf<GlassLayer>()

    /** Other pictures that move together with the wallpaper. */
    private val followers = mutableSetOf<Drawable>()
    private val pictures = EnumMap<Blur, Bitmap>(Blur::class.java)
    private val loading = mutableSetOf<Blur>()

    /** Increases with each wallpaper, so that a late picture of the last one isn't used. */
    private var version = 0
    private var couldRead = false
    private var dim = Color.TRANSPARENT
    private var isListening = false

    /** The main colors, for glass that can't show the wallpaper. */
    var colors: IntArray = intArrayOf(Color.WHITE, Color.LTGRAY)
        private set

    /** Which part of a wide wallpaper is on the screen, from 0 for the left to 1 for the right. */
    private var offset = 0f

    private val pictureZoom by lazy(::findZoom)
    private var isVideo = false

    /** Android shows a picture a bit larger, so that it can zoom out behind apps. It doesn't do that with a video. */
    val zoom get() = if (isVideo) 1f else pictureZoom

    fun add(user: GlassLayer, context: Context) {
        val isFirst = users.isEmpty()
        users += user
        listen(context.applicationContext)
        if (isFirst) refresh(context)
        user.blur?.let { if (it !in pictures) load(it, context.applicationContext) }
    }

    fun remove(user: GlassLayer) {
        users -= user
    }

    fun follow(picture: Drawable) {
        followers += picture
    }

    fun unfollow(picture: Drawable) {
        followers -= picture
    }

    /** Returns null as long as it isn't loaded, and if Android doesn't show it to the launcher. */
    fun getPicture(blur: Blur): Bitmap? = pictures[blur]

    fun getOffset() = offset

    /** Call this when the pages move, because the wallpaper behind them doesn't, or only a bit. */
    @JvmStatic
    fun onPagesMoved(offset: Float) {
        this.offset = offset
        if (users.isNotEmpty()) users.forEach { it.onRelease() }
        followers.forEach { it.invalidateSelf() }
    }

    /** Call this when the whole home screen moves in front of the wallpaper. */
    @JvmStatic
    fun onHomeMoved() = onPagesMoved(offset)

    /** Call this when the user comes back, maybe from the settings of Android with the access to the wallpaper. */
    @JvmStatic
    fun refresh(context: Context) {
        if (users.isEmpty()) return
        val app = context.applicationContext
        UI_HELPER_EXECUTOR.execute {
            val canRead = WallpaperPicture.canRead(app)
            MAIN_EXECUTOR.execute { if (canRead != couldRead) reload(app) }
        }
    }

    /** Call this when the theme or the setting for the [WallpaperDim] may have changed. */
    fun updateDim(context: Context) {
        if (isListening && WallpaperDim.getColor(context) != dim) reload(context.applicationContext)
    }

    private fun listen(context: Context) {
        if (isListening) return
        isListening = true
        dim = WallpaperDim.getColor(context)
        couldRead = WallpaperLook.get(context).canRead
        readColors(context)
        WallpaperLook.get(context).addListener { reload(context) }
    }

    private fun reload(context: Context) {
        version++
        dim = WallpaperDim.getColor(context)
        couldRead = WallpaperLook.get(context).canRead
        loading.clear()
        // The old pictures stay until there are new ones, so nothing flashes
        val inUse = users.mapNotNull { it.blur }.toSet()
        pictures.keys.retainAll(inUse)
        inUse.forEach { load(it, context) }
        readColors(context)
        onChanged()
    }

    private fun load(blur: Blur, context: Context) {
        if (!loading.add(blur)) return
        val wanted = version
        val dim = dim
        UI_HELPER_EXECUTOR.execute {
            val picture = WallpaperPicture.load(context, blur.width)?.let { BoxBlur.apply(it, blur.radius) }?.let { WallpaperDim.apply(it, dim) }
            val isNowVideo = VideoWallpaper.isInUse(context)
            MAIN_EXECUTOR.execute {
                if (wanted == version) {
                    loading -= blur
                    isVideo = isNowVideo
                    if (picture == null) pictures.remove(blur) else pictures[blur] = picture
                    onChanged()
                }
            }
        }
    }

    private fun readColors(context: Context) {
        val new = WallpaperLook.get(context).mainColors
        colors = (if (new.isEmpty()) listOf(Color.WHITE, Color.LTGRAY) else listOf(new.first(), new.last()))
            .map { ColorUtils.compositeColors(dim, it) }.toIntArray()
    }

    private fun onChanged() = users.toList().forEach { it.onWallpaperChanged() }

    @SuppressLint("DiscouragedApi") // Android has no other way to ask for it
    private fun findZoom(): Float {
        if (!Utilities.ATLEAST_R) return 1f
        val system = android.content.res.Resources.getSystem()
        val id = system.getIdentifier("config_wallpaperMaxScale", "dimen", "android")
        if (id == 0 || !Utilities.ATLEAST_Q) return 1f
        return runCatching { system.getFloat(id) }.getOrDefault(1f).coerceIn(1f, 1.5f)
    }
}

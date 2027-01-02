package app.ultimatelauncher.settings.pages

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.glass.GlassTone
import app.ultimatelauncher.themes.HomePlan
import app.ultimatelauncher.themes.Theme
import app.ultimatelauncher.themes.ThemePainter
import app.ultimatelauncher.wallpaper.WallpaperLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The small home screens that show what themes look like. Each is only drawn once while the settings are open. Together they can need 90 MB. */
internal object ThemePictures {
    private const val COUNT = 40
    private const val KEEP_MS = 60_000L
    private val handler = Handler(Looper.getMainLooper())

    /** @property wallpaper is only for themes that don't bring their own one. */
    private data class Key(val theme: Theme, val isDark: Boolean, val width: Int, val plan: HomePlan?, val wallpaper: Pair<Int, Int>?)

    private val pictures = LruCache<Key, Bitmap>(COUNT)

    /** Several at the same time would keep the phone from drawing the page. */
    private val painter = Dispatchers.Default.limitedParallelism(2)

    private fun keyOf(context: Context, theme: Theme, isDark: Boolean, width: Int, plan: HomePlan?) = Key(theme, isDark, width, plan, if (theme.wallpaper == null) WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM) to WallpaperLook.get(context).version.value else null)

    fun onSettingsVisible() = handler.removeCallbacksAndMessages(null)

    /** The user often comes right back, for example from the home screen with a new theme. */
    fun onSettingsHidden() {
        onSettingsVisible()
        handler.postDelayed(pictures::evictAll, KEEP_MS)
    }

    fun find(context: Context, theme: Theme, isDark: Boolean, width: Int, plan: HomePlan?): Bitmap? = pictures[keyOf(context, theme, isDark, width, plan)]

    suspend fun paint(context: Context, theme: Theme, isDark: Boolean, width: Int, plan: HomePlan?): Bitmap {
        val key = keyOf(context, theme, isDark, width, plan)
        return pictures[key] ?: withContext(painter) { ThemePainter.paint(context, theme, isDark, width, plan) }.also { pictures.put(key, it) }
    }
}

/** The settings themselves can have another mode. */
@Composable
private fun isPhoneDark(): Boolean {
    LocalConfiguration.current
    return GlassTone.isPhoneDark(LocalContext.current)
}

/** A small home screen with the [theme]. The one before stays until it's ready. */
@Composable
internal fun ThemePicture(theme: Theme, width: Dp, modifier: Modifier = Modifier, corners: Int = 18, isPhoneDark: Boolean = isPhoneDark(), plan: HomePlan? = null) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { width.roundToPx() }
    // The theme can be the same as before on another wallpaper
    val wallpaper = if (theme.wallpaper == null) WallpaperLook.get(context).version.collectAsState().value else 0
    val picture by produceState(ThemePictures.find(context, theme, isPhoneDark, pixels, plan), theme, isPhoneDark, pixels, plan, wallpaper) { value = ThemePictures.paint(context, theme, isPhoneDark, pixels, plan) }
    val shape = RoundedCornerShape(corners.dp)
    Box(modifier.width(width).aspectRatio(1 / ThemePainter.RATIO).clip(shape).border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), shape)) {
        Crossfade(picture) { shown -> if (shown != null) Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

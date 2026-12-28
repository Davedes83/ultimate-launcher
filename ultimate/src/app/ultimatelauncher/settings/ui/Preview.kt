package app.ultimatelauncher.settings.ui

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import app.ultimatelauncher.pages.HomePreview
import app.ultimatelauncher.wallpaper.OwnWallpaper
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.InvariantDeviceProfile
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The home screen as it would be with a [profile], in front of the wallpaper. Only the lowest [part] of it is shown. */
@Composable
fun HomeScreenPreview(profile: InvariantDeviceProfile, modifier: Modifier = Modifier, part: Float = 1f) {
    val context = LocalContext.current
    val screen = profile.getDeviceProfile(context).deviceProperties
    val ratio = screen.widthPx.toFloat() / screen.heightPx.coerceAtLeast(1)
    Box(
        modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .showLowestPart(part)
            .aspectRatio(ratio, matchHeightConstraintsFirst = part == 1f)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .hideFromReaders(),
    ) {
        Image(rememberDrawablePainter(rememberWallpaper()), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // The view is drawn once, so another profile needs a new one
        key(profile) {
            val view = remember { HomePreview(context, profile).hideFromReaders() }
            DisposableEffect(Unit) { onDispose { view.close() } }
            AndroidView({ view }, Modifier.fillMaxSize())
        }
    }
}

private fun Modifier.showLowestPart(part: Float) = if (part == 1f) {
    this
} else {
    clipToBounds().layout { measurable, constraints ->
        val content = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val height = (content.height * part).roundToInt()
        layout(content.width, height) { content.place(0, height - content.height) }
    }
}

/** Null if Android doesn't let the launcher see it. */
@Composable
internal fun rememberWallpaper(): Drawable? {
    val context = LocalContext.current.applicationContext
    val wallpaper by produceState<Drawable?>(null) {
        value = withContext(Dispatchers.IO) { loadWallpaper(context) }
    }
    return wallpaper
}

@SuppressLint("MissingPermission") // It's checked
private fun loadWallpaper(context: Context): Drawable? = runCatching {
    val manager = WallpaperManager.getInstance(context)
    // A live wallpaper has a picture that all apps may see
    manager.wallpaperInfo?.loadThumbnail(context.packageManager) ?: OwnWallpaper.find(context)?.let { Drawable.createFromPath(it.path) } ?: if (WallpaperPicture.canRead(context)) manager.drawable else null
}.getOrNull()

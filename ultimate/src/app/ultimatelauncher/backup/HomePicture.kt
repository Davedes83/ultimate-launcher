package app.ultimatelauncher.backup

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.view.ContextThemeWrapper
import android.view.View.MeasureSpec
import app.ultimatelauncher.pages.HomePreview
import com.android.launcher3.LauncherAppState
import com.android.launcher3.R
import com.android.launcher3.icons.BitmapRenderer
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Usually it takes less than a second. */
private val TIMEOUT = 10.seconds

/** Draws the main page as it is now, without the wallpaper. Null if the launcher can't load it. */
suspend fun drawHomePicture(app: Context): Bitmap? = withContext(Dispatchers.Main) {
    val context = ContextThemeWrapper(app.upright(), R.style.Theme_Settings)
    val profile = LauncherAppState.getIDP(context)
    val view = HomePreview(context, profile, hasExampleGlance = true, app = context)
    try {
        val isReady = withTimeoutOrNull(TIMEOUT) {
            suspendCancellableCoroutine<Unit> { waiting -> view.doWhenReady { if (waiting.isActive) waiting.resume(Unit) } }
        }
        if (isReady == null) return@withContext null
        val screen = profile.getDeviceProfile(context).deviceProperties
        view.measure(exactly(screen.widthPx), exactly(screen.heightPx))
        view.layout(0, 0, screen.widthPx, screen.heightPx)
        BitmapRenderer.createHardwareBitmap(screen.widthPx, screen.heightPx, view::draw)
    } finally {
        view.close()
    }
}

private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)

/** The picture is the same however the phone is held. */
private fun Context.upright(): Context {
    val current = resources.configuration
    val sides = listOf(current.screenWidthDp, current.screenHeightDp).sorted()
    return createConfigurationContext(
        Configuration(current).apply {
            orientation = Configuration.ORIENTATION_PORTRAIT
            screenWidthDp = sides[0]
            screenHeightDp = sides[1]
        },
    )
}

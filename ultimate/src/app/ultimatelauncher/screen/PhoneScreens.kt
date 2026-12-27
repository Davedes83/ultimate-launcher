package app.ultimatelauncher.screen

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Insets
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.util.ArrayMap
import android.util.Log
import android.view.Display
import android.view.Display.DEFAULT_DISPLAY
import android.view.DisplayCutout
import android.view.Surface
import android.view.WindowManager
import androidx.annotation.Keep
import androidx.core.content.edit
import app.ultimatelauncher.settings.SettingsFile
import com.android.launcher3.Utilities
import com.android.launcher3.dagger.LauncherAppSingleton
import com.android.launcher3.util.WindowBounds
import com.android.launcher3.util.window.CachedDisplayInfo
import com.android.launcher3.util.window.WindowManagerProxy
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.serialization.Serializable

/**
 * The screens of the phone. Launcher3 already knows how to measure one, but on older versions of Android some things work
 * in another way, and a foldable has more than one.
 */
@Keep
@LauncherAppSingleton
class PhoneScreens @Inject constructor() : WindowManagerProxy(Utilities.ATLEAST_T) {

    /**
     * Also has the other screens of a foldable. Otherwise it would be a phone while it's folded and a tablet while it's
     * open, and the home screen would be built again every time.
     */
    override fun estimateInternalDisplayBounds(context: Context): ArrayMap<CachedDisplayInfo, List<WindowBounds>> {
        val result = super.estimateInternalDisplayBounds(context)
        if (isFoldable(context) && getDisplay(context)?.displayId == DEFAULT_DISPLAY) {
            val current = result.keys.single()
            val all = readFromAndroid(context).takeIf { it.size > 1 && current in it } ?: remember(context, current)
            (all - current).forEach { result[it] = estimateWindowBounds(context, it) }
        }
        return result
    }

    /** All screens. Android may not allow asking, and these are without the user's own display size. */
    private fun readFromAndroid(context: Context): List<CachedDisplayInfo> {
        if (!Utilities.ATLEAST_T) return emptyList()
        return try {
            context.getSystemService(WindowManager::class.java).getPossibleMaximumWindowMetrics(DEFAULT_DISPLAY)
                .map { getDisplayInfo(it, Surface.ROTATION_0) }
        } catch (e: RuntimeException) {
            unknown(e)
        } catch (e: LinkageError) {
            unknown(e)
        }
    }

    private fun unknown(reason: Throwable): List<CachedDisplayInfo> {
        Log.i("PhoneScreens", "Android doesn't tell the other screens: $reason")
        return emptyList()
    }

    /** Adds the [current] screen to the ones that were used before, and returns all of them. */
    @Synchronized
    private fun remember(context: Context, current: CachedDisplayInfo): List<CachedDisplayInfo> {
        // It has to work before the phone is unlocked for the first time
        val file = context.createDeviceProtectedStorageContext().getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val saved = file.getString(SCREENS, null)
        val old = try {
            saved?.let { SettingsFile.JSON.decodeFromString<List<Screen>>(it) }.orEmpty()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
        val now = Screen(current)
        // One with the same shape is the same screen with another resolution
        val all = (listOf(now) + old.filterNot { it.hasShapeOf(now) }).take(MAX_SCREENS)
        if (all != old) file.edit { putString(SCREENS, SettingsFile.JSON.encodeToString(all)) }
        return listOf(current) + all.drop(1).map(Screen::toInfo)
    }

    @Serializable
    private data class Screen(val width: Int, val height: Int, val left: Int, val top: Int, val right: Int, val bottom: Int) {
        fun hasShapeOf(other: Screen) = abs(shape - other.shape) < 0.01f

        private val shape get() = minOf(width, height).toFloat() / maxOf(width, height)

        /** Has to be equal to the one that Launcher3 makes when the screen is in use. */
        fun toInfo(): CachedDisplayInfo {
            val insets = Insets.of(left, top, right, bottom)
            val cutout = if (insets == Insets.NONE) null else DisplayCutout(insets, null, null, null, null)
            return CachedDisplayInfo(Point(width, height), Surface.ROTATION_0, cutout)
        }

        companion object {
            operator fun invoke(info: CachedDisplayInfo): Screen {
                val cutout = getSafeInsets(info.cutout)
                return Screen(info.size.x, info.size.y, cutout.left, cutout.top, cutout.right, cutout.bottom)
            }
        }
    }

    // Older versions of Android

    override fun getRealBounds(context: Context, info: CachedDisplayInfo): WindowBounds = if (Utilities.ATLEAST_R) {
        super.getRealBounds(context, info)
    } else {
        // There is one for each rotation
        estimateWindowBounds(context, info)[info.rotation]
    }

    override fun rotateCutout(cutout: DisplayCutout?, width: Int, height: Int, from: Int, to: Int): DisplayCutout? = if (Utilities.ATLEAST_Q) super.rotateCutout(cutout, width, height, from, to) else null

    override fun getDisplay(context: Context): Display? = if (Utilities.ATLEAST_R) {
        super.getDisplay(context)
    } else {
        context.getSystemService(DisplayManager::class.java).getDisplay(DEFAULT_DISPLAY)
    }

    /** The screen can already be gone. */
    override fun getRotation(context: Context) = getDisplay(context)?.rotation ?: Surface.ROTATION_0

    companion object {
        private const val FILE = "screens"
        private const val SCREENS = "screens"
        private const val MAX_SCREENS = 4

        @JvmStatic
        fun isFoldable(context: Context) = Utilities.ATLEAST_R && context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
    }
}

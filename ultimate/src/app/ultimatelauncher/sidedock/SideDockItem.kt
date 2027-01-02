package app.ultimatelauncher.sidedock

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.OpenApp
import app.ultimatelauncher.gestures.ActionPictures
import app.ultimatelauncher.gestures.OpenShortcut
import app.ultimatelauncher.gestures.PanelFolder
import app.ultimatelauncher.gestures.ShowWidget
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherAppState
import com.android.launcher3.Utilities
import com.android.launcher3.icons.BitmapInfo
import com.android.launcher3.icons.IconCache
import com.android.launcher3.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Something in the dynamic panel, with all that is needed to show it.
 *
 * @property picture the icon of an app, or the one that the user chose.
 * @property contents what's in a folder, or null for everything else.
 */
class SideDockItem(val action: Action, val name: String, private val picture: BitmapInfo?, val contents: List<SideDockItem>? = null) {

    /** The [picture], the first apps of a folder, or a round icon with the symbol of the action. */
    fun createIcon(context: Context, look: SideDockLook, size: Int): Drawable {
        // Like on the home screen. An icon that the user chose has no other version.
        val flags = if (UltimateSettings.get(context).themedIcons.value) BitmapInfo.FLAG_THEMED else 0
        if (picture != null) return picture.newIcon(context, flags, Utilities.getIconShapeOrNull(context)).also { SymbolColor.fit(it, context, look.color, hasDarkText = look.textColor != Color.WHITE) }
        if (!contents.isNullOrEmpty()) return createFolderIcon(context, look, size, contents)
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ColorUtils.setAlphaComponent(look.textColor, 0x26))
        }
        val symbol = AppCompatResources.getDrawable(context, action.icon)!!.mutate().apply { setTint(look.textColor) }
        return LayerDrawable(arrayOf(circle, symbol)).apply {
            setLayerSize(1, size / 2, size / 2)
            setLayerGravity(1, Gravity.CENTER)
        }
    }

    private fun createFolderIcon(context: Context, look: SideDockLook, size: Int, contents: List<SideDockItem>): Drawable {
        val plate = GradientDrawable().apply {
            cornerRadius = size * 0.3f
            setColor(ColorUtils.setAlphaComponent(look.textColor, 0x26))
        }
        val small = size * 2 / 5
        val space = (size - 2 * small) / 3
        val icons = contents.take(4).map { it.createIcon(context, look, small) }
        return LayerDrawable((listOf(plate) + icons).toTypedArray()).apply {
            icons.indices.forEach { index ->
                setLayerSize(index + 1, small, small)
                setLayerGravity(index + 1, Gravity.TOP or Gravity.START)
                setLayerInsetRelative(index + 1, space + index % 2 * (small + space), space + index / 2 * (small + space), 0, 0)
            }
        }
    }

    /** Whether it looks the same. */
    fun isLike(other: SideDockItem): Boolean = action == other.action && name == other.name && picture?.icon === other.picture?.icon && picture?.themedBitmap === other.picture?.themedBitmap && contents.orEmpty().isLike(other.contents.orEmpty())

    companion object {
        /** The ones from the last time, so that the dock isn't empty while they are loaded again. */
        var last: List<SideDockItem> = emptyList()
            private set

        /** Apps that aren't installed are left out. They come back if the user installs them again. */
        suspend fun loadAll(context: Context): List<SideDockItem> {
            val actions = UltimateSettings.get(context).sideDockItems.value
            val icons = LauncherAppState.getInstance(context).iconCache
            // Icons can only be loaded on this thread
            val items = withContext(MODEL_EXECUTOR.asCoroutineDispatcher()) { actions.mapNotNull { load(context, icons, it) } }
            last = items
            return items
        }

        private fun load(context: Context, icons: IconCache, action: Action): SideDockItem? {
            val own = SideDockIcons.load(context, action)
            val app = when (action) {
                is OpenApp -> findApp(context, icons, action.app) ?: return null
                is OpenShortcut -> findApp(context, icons, action.app) ?: return null
                is ShowWidget -> ActionPictures.findApp(context, action)
                is PanelFolder -> return SideDockItem(action, action.getName(context), own, action.apps.mapNotNull { load(context, icons, it) })
                else -> null
            }
            val name = if (action is OpenApp) app?.title?.toString() ?: action.name else action.getName(context)
            return SideDockItem(action, name, own ?: app?.bitmap)
        }

        private fun List<SideDockItem>.isLike(other: List<SideDockItem>) = size == other.size && zip(other).all { (a, b) -> a.isLike(b) }

        private fun findApp(context: Context, icons: IconCache, key: ComponentKey): AppInfo? {
            val activity = context.getSystemService(LauncherApps::class.java).resolveActivity(AppInfo.makeLaunchIntent(key.componentName), key.user) ?: return null
            val isThemed = UltimateSettings.get(context).themedIcons.value
            return AppInfo(context, activity, key.user).also {
                icons.getTitleAndIcon(it, DEFAULT_LOOKUP_FLAG.withThemeIcon(isThemed))
            }
        }
    }
}

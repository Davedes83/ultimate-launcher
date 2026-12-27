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
import app.ultimatelauncher.gestures.OpenShortcut
import app.ultimatelauncher.icons.SymbolColor
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.LauncherAppState
import com.android.launcher3.icons.IconCache
import com.android.launcher3.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/** Something in the dynamic panel, with all that is needed to show it. */
class SideDockItem(val action: Action, val name: String, private val app: AppInfo?) {

    /** The icon of an app, or a round one with the symbol of the action. */
    fun createIcon(context: Context, look: SideDockLook, size: Int): Drawable {
        if (app != null) return app.newIcon(context).also { SymbolColor.fit(it, context, look.color, hasDarkText = look.textColor != Color.WHITE) }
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

    /** Whether it looks the same. */
    fun isLike(other: SideDockItem) = action == other.action && name == other.name && app?.bitmap?.icon === other.app?.bitmap?.icon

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
            val key = when (action) {
                is OpenApp -> action.app
                is OpenShortcut -> action.app
                else -> return SideDockItem(action, action.getName(context), null)
            }
            val app = findApp(context, icons, key) ?: return null
            val name = if (action is OpenApp) app.title?.toString() ?: action.name else action.getName(context)
            return SideDockItem(action, name, app)
        }

        private fun findApp(context: Context, icons: IconCache, key: ComponentKey): AppInfo? {
            val activity = context.getSystemService(LauncherApps::class.java).resolveActivity(AppInfo.makeLaunchIntent(key.componentName), key.user) ?: return null
            val isThemed = UltimateSettings.get(context).themedIcons.value
            return AppInfo(context, activity, key.user).also {
                icons.getTitleAndIcon(it, DEFAULT_LOOKUP_FLAG.withThemeIcon(isThemed))
            }
        }
    }
}

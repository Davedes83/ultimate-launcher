package app.ultimatelauncher.backup

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.core.content.edit
import app.lawnchair.widget.stack.WidgetStackProvider
import app.ultimatelauncher.glass.GlassWidgets
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.widget.LauncherWidgetHolder
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Android gives every widget a number, and the launcher remembers with it what is in a stack and which widgets have
 * no glass. After a backup was restored on another phone, all widgets get new numbers. This brings the old and the
 * new ones together.
 */
object SavedWidgets {
    private const val TAG = "SavedWidgets"
    private const val KEY = "restored_widgets"

    /** What is special about the widgets on the home screens of all modes. */
    internal fun collect(context: Context): Map<Int, SavedWidget> {
        val manager = AppWidgetManager.getInstance(context)
        return GlassWidgets.findIds(context, LauncherWidgetHolder.APPWIDGET_HOST_ID).mapNotNull { id ->
            val info = manager.getAppWidgetInfo(id) ?: return@mapNotNull null
            val hasGlass = GlassWidgets.hasGlass(context, id, info.provider)
            val stack = if (info.provider == WidgetStackProvider.componentName) collectStack(context, id) else null
            if (hasGlass && stack == null) null else id to SavedWidget(hasGlass, stack)
        }.toMap()
    }

    private fun collectStack(context: Context, id: Int): SavedStack {
        val stacks = WidgetStacks.getInstance(context)
        val contents = stacks[id].value
        val widgets = contents.widgetIds.mapNotNull { stacks.host.getInfo(it) }.map { ComponentKey(it.provider, it.profile).toString() }
        return SavedStack(contents.rotation.name, widgets + contents.missing)
    }

    /** Keeps the [widgets] by their old numbers until the launcher adds them again. */
    internal fun remember(context: Context, widgets: Map<Int, SavedWidget>) = LauncherPrefs.getDevicePrefs(context).edit(commit = true) {
        if (widgets.isEmpty()) remove(KEY) else putString(KEY, Json.encodeToString(widgets))
    }

    /** The widget [oldId] of a restored home screen was added again, now as [newId]. */
    @JvmStatic
    fun onNewId(context: Context, oldId: Int, newId: Int, provider: ComponentName) {
        val file = LauncherPrefs.getDevicePrefs(context)
        val text = file.getString(KEY, null) ?: return
        val widgets = try {
            Json.decodeFromString<Map<Int, SavedWidget>>(text)
        } catch (e: SerializationException) {
            Log.w(TAG, "The restored widgets can't be read", e)
            emptyMap()
        }
        val widget = widgets[oldId] ?: return
        remember(context, widgets - oldId)
        MAIN_EXECUTOR.execute {
            if (!widget.hasGlass) GlassWidgets.setGlass(context, newId, provider, isOn = false)
            widget.stack?.let { WidgetStacks.getInstance(context).restore(newId, it) }
        }
    }

    /** The widget [oldId] was waiting to be added, and Android has forgotten this number. */
    @JvmStatic
    fun move(context: Context, oldId: Int, newId: Int, provider: ComponentName) = MAIN_EXECUTOR.execute {
        if (!GlassWidgets.hasGlass(context, oldId, provider)) {
            GlassWidgets.setGlass(context, oldId, provider, isOn = true)
            GlassWidgets.setGlass(context, newId, provider, isOn = false)
        }
        if (provider == WidgetStackProvider.componentName) WidgetStacks.getInstance(context).move(oldId, newId)
    }

    /** Whether the launcher has the widget [id] on the home screen, and it's still the one of the [provider]. */
    internal fun isAdded(context: Context, id: Int, provider: String): Boolean {
        if (id <= AppWidgetManager.INVALID_APPWIDGET_ID) return false
        return AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider == ComponentName.unflattenFromString(provider)
    }
}

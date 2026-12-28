package app.ultimatelauncher.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.view.View
import android.widget.Toast
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.lawnchair.widget.stack.WidgetStackProvider
import app.ultimatelauncher.glass.GlassWidgets
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.widgets.ExtraWidgetHost.Companion.needsSettings
import app.ultimatelauncher.widgets.stack.StackContents
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.model.data.LauncherAppWidgetInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.widget.LauncherAppWidgetHostView
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Turns a widget on the home screen into a stack, in the same place and size. */
internal object WidgetToStack {
    private var running: Job? = null

    /** The launcher's own widgets only work on the home screen itself, and one of them is the stack. */
    fun isPossible(launcher: Launcher, widget: LauncherAppWidgetHostView): Boolean {
        val provider = widget.appWidgetInfo?.provider ?: return false
        return launcher is LifecycleOwner && provider.packageName != launcher.packageName
    }

    /**
     * Android doesn't let a widget move into a stack, so the stack gets a new one of the same kind. The old one is
     * only removed once Android and the user have agreed to everything.
     */
    fun start(launcher: Launcher, item: LauncherAppWidgetInfo) {
        if (running?.isActive == true) return
        running = (launcher as LifecycleOwner).lifecycleScope.launch {
            val stacks = WidgetStacks.getInstance(launcher)
            val holder = launcher.appWidgetHolder
            val info = AppWidgetManager.getInstance(launcher).getAppWidgetInfo(item.appWidgetId) ?: return@launch
            val stackInfo = stacks.host.findProvider(ComponentKey(WidgetStackProvider.componentName, item.user)) ?: return@launch
            val hadGlass = GlassWidgets.hasGlass(launcher, item.appWidgetId, info.provider)

            if (info.needsSettings()) Toast.makeText(launcher, R.string.stack_widgets_settings, Toast.LENGTH_LONG).show()
            val widgetId = stacks.host.addWidget(launcher, info) ?: return@launch
            val stackId = holder.allocateAppWidgetId()
            // The home screen may have been built again while a question was open
            val isAllowed = stacks.host.bind(launcher, stackId, stackInfo)
            val old = launcher.workspace.getViewByItemId(item.id)
            if (!isAllowed || old == null) {
                stacks.host.deleteWidget(widgetId)
                holder.deleteAppWidgetId(stackId)
                return@launch
            }

            if (!hadGlass) GlassWidgets.setGlass(launcher, widgetId, info.provider, isOn = false)
            stacks.update(stackId) { StackContents(widgetIds = listOf(widgetId)) }
            replace(launcher, old, stackId, stackInfo)
            launcher.startActivity(SettingsActivity.createIntent(launcher, Route.WidgetStack(stackId)))
        }
    }

    private fun replace(launcher: Launcher, old: View, stackId: Int, stackInfo: AppWidgetProviderInfo) {
        val item = old.tag as LauncherAppWidgetInfo
        val stack = LauncherAppWidgetInfo(stackId, stackInfo.provider, LauncherAppWidgetProviderInfo.fromProviderInfo(launcher, stackInfo), null).apply {
            spanX = item.spanX
            spanY = item.spanY
            minSpanX = item.minSpanX
            minSpanY = item.minSpanY
            user = stackInfo.profile
        }
        val place = launcher.cellPosMapper.mapModelToPresenter(item)
        launcher.removeItem(old, item, true, "it was put into a stack")
        launcher.modelWriter.addItemToDatabase(stack, item.container, place.screenId, place.cellX, place.cellY)
        launcher.bindAppWidget(stack)
    }
}

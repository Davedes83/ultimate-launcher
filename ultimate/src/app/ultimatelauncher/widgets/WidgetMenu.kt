package app.ultimatelauncher.widgets

import android.appwidget.AppWidgetProviderInfo
import android.view.View
import app.ultimatelauncher.glass.GlassWidgets
import app.ultimatelauncher.popup.HeldItemMenu
import app.ultimatelauncher.popup.HeldItemMenu.option
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.AppWidgetResizeFrame
import com.android.launcher3.CellLayout
import com.android.launcher3.DropTarget.DragObject
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.dragndrop.DragOptions
import com.android.launcher3.dragndrop.DragView
import com.android.launcher3.model.data.LauncherAppWidgetInfo
import com.android.launcher3.util.PackageManagerHelper
import com.android.launcher3.views.OptionsPopupView.OptionItem
import com.android.launcher3.widget.LauncherAppWidgetHostView
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.android.launcher3.widget.PendingAppWidgetHostView
import com.android.launcher3.widget.util.WidgetDragScaleUtils

/** The menu of a widget on the home screen, which opens when it's held. */
object WidgetMenu {

    /** Shows the menu and lets the widget only move once the finger is further away. */
    @JvmStatic
    fun show(widget: LauncherAppWidgetHostView, drag: DragOptions) {
        val launcher = Launcher.getLauncher(widget.context)
        val item = widget.tag as? LauncherAppWidgetInfo ?: return
        // The pages are smaller while they are edited
        if (!launcher.isInState(LauncherState.NORMAL)) return
        val options = getOptions(launcher, widget, item)
        if (options.isEmpty()) return
        val menu = HeldItemMenu.show(launcher, widget, options) ?: return
        // The menu of a big widget is on top of it, and so is the widget while it's held
        menu.elevation = widget.resources.getDimension(R.dimen.deep_shortcuts_elevation)
        drag.preDragCondition = MoveCondition(widget, menu)
        // The page gets smaller when the widget starts to move
        val change = WidgetDragScaleUtils.getWidgetDragScalePx(launcher, launcher.deviceProfile, widget.width.toFloat(), widget.height.toFloat(), item)
        if (widget.width > 0) drag.preDragEndScale = 1 + change / widget.width
    }

    private fun getOptions(launcher: Launcher, widget: LauncherAppWidgetHostView, item: LauncherAppWidgetInfo): List<OptionItem> {
        val isLocked = UltimateSettings.get(launcher).lockHomeScreen.value
        val isReady = widget !is PendingAppWidgetHostView
        val provider = item.providerName
        return listOfNotNull(
            option(launcher, R.string.widget_edit, R.drawable.ic_edit) {
                launcher.dropTargetHandler.reconfigureWidget(widget.appWidgetId, item)
            }.takeIf { isReady && hasSettings(widget) },
            option(launcher, R.string.action_resize, R.drawable.ic_resize) { resize(widget) }
                .takeIf { !isLocked && isReady && canBeResized(widget) },
            option(launcher, R.string.stack_widgets, R.drawable.ic_stack) { WidgetToStack.start(launcher, item) }
                .takeIf { !isLocked && isReady && WidgetToStack.isPossible(launcher, widget) },
            getGlassOption(launcher, widget, item).takeIf { !isLocked },
            option(launcher, R.string.remove_drop_target_label, R.drawable.ic_remove_no_shadow) { remove(launcher, widget, item) }
                .takeIf { !isLocked },
            option(launcher, R.string.app_info_drop_target_label, R.drawable.ic_info_no_shadow) {
                PackageManagerHelper.startDetailsActivityForInfo(launcher, item, Utilities.getViewBounds(widget), null)
            }.takeIf { isReady && provider != null && provider.packageName != launcher.packageName },
        )
    }

    private fun hasSettings(widget: LauncherAppWidgetHostView): Boolean {
        val info = widget.appWidgetInfo ?: return false
        return LauncherAppWidgetProviderInfo.fromProviderInfo(widget.context, info).isReconfigurable
    }

    /** Whether the [widget] gets a frame to change its size. */
    @JvmStatic
    fun canBeResized(widget: LauncherAppWidgetHostView): Boolean {
        val info = widget.appWidgetInfo ?: return false
        return info.resizeMode != AppWidgetProviderInfo.RESIZE_NONE || UltimateSettings.get(widget.context).forceWidgetResize.value
    }

    private fun resize(widget: LauncherAppWidgetHostView) {
        val page = widget.parent?.parent as? CellLayout ?: return
        AppWidgetResizeFrame.showForWidget(widget, page)
    }

    private fun remove(launcher: Launcher, widget: LauncherAppWidgetHostView, item: LauncherAppWidgetInfo) {
        AbstractFloatingView.closeAllOpenViews(launcher)
        launcher.dropTargetHandler.run {
            prepareToUndoDelete()
            onDeleteComplete(item, widget)
        }
    }

    private fun getGlassOption(launcher: Launcher, widget: LauncherAppWidgetHostView, item: LauncherAppWidgetInfo): OptionItem? {
        val provider = widget.appWidgetInfo?.provider ?: return null
        if (widget is PendingAppWidgetHostView || !UltimateSettings.get(launcher).widgetGlass.isOn || !GlassWidgets.canHaveGlass(launcher, provider)) return null
        val hasGlass = GlassWidgets.hasGlass(launcher, widget.appWidgetId, provider)
        val title = if (hasGlass) R.string.glass_widget_turn_off else R.string.glass_widget_turn_on
        return option(launcher, title, if (hasGlass) R.drawable.ic_glass_off else R.drawable.ic_glass_on) {
            GlassWidgets.setGlass(launcher, widget.appWidgetId, provider, !hasGlass)
            // The glass has changed the widget, so it has to be made again
            launcher.removeItem(widget, item, false, "its glass was turned on or off")
            launcher.bindAppWidget(item)
        }
    }

    private class MoveCondition(private val widget: View, menu: AbstractFloatingView) : HeldItemMenu.MoveCondition(widget, menu) {
        private var held: DragView<*>? = null

        override fun onPreDragStart(dragObject: DragObject) {
            held = dragObject.dragView
        }

        override fun onPreDragEnd(dragObject: DragObject, dragStarted: Boolean) {
            // The widget itself is below the finger and not a picture of it. It isn't put back when the drag
            // is cancelled, for example because the screen turns off
            if (!dragStarted && widget.parent === held) held?.detachContentView(true)
            held = null
            super.onPreDragEnd(dragObject, dragStarted)
        }
    }
}

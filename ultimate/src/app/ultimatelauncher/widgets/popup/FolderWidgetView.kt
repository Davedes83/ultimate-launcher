package app.ultimatelauncher.widgets.popup

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.folder.Folder
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.views.BaseDragLayer
import com.android.launcher3.widget.LauncherAppWidgetProviderInfo
import com.android.launcher3.widget.RoundedCornerEnforcement
import com.android.launcher3.widget.util.WidgetSizes
import kotlin.math.min
import kotlin.math.roundToInt

/** The widget that is shown with an open folder. It's above the folder, or below it if there is more space. */
class FolderWidgetView private constructor(
    private val launcher: HomeActivity,
    widgetId: Int,
    info: AppWidgetProviderInfo,
) : FrameLayout(launcher) {

    private val gap = (GAP_DP * resources.displayMetrics.density).roundToInt()
    private val cardPadding = (PADDING_DP * resources.displayMetrics.density).roundToInt()
    private val spans = LauncherAppWidgetProviderInfo.fromProviderInfo(launcher, info)
    private val wantedSize = WidgetSizes.getWidgetSizePx(launcher.deviceProfile, spans.spanX, spans.spanY)
    private val host = PopupWidgets.getInstance(launcher).host

    init {
        // The home screen would show through a widget without its own background
        val radius = RoundedCornerEnforcement.computeEnforcedRadius(launcher) + cardPadding
        background = GradientDrawable().apply {
            setColor(LauncherColors.folder(launcher))
            cornerRadius = radius
        }
        setPadding(cardPadding, cardPadding, cardPadding, cardPadding)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
        clipToOutline = true
        host.startUpdates(this)
        val view = host.createView(launcher, widgetId, info)
        WidgetSizes.updateWidgetSizeRanges(view, launcher, spans.spanX, spans.spanY)
        addView(view)
    }

    /**
     * Decides where the widget goes in the [area] for folders.
     *
     * @param folderTop where the folder would be without a widget.
     * @return where the folder has to be, so that the widget has enough space.
     */
    fun place(area: Rect, folderLeft: Int, folderTop: Int, folderWidth: Int, folderHeight: Int): Int {
        val space = area.height() - folderHeight - gap
        val minHeight = (MIN_HEIGHT_DP * resources.displayMetrics.density).roundToInt()
        if (space < minHeight) {
            visibility = GONE
            return folderTop
        }
        visibility = VISIBLE
        val width = min(wantedSize.width + 2 * cardPadding, area.width())
        val height = min(wantedSize.height + 2 * cardPadding, space)
        val hasSpaceBelow = folderTop + folderHeight + gap + height <= area.bottom
        val hasSpaceAbove = folderTop - gap - height >= area.top
        val isBelow = hasSpaceBelow && !hasSpaceAbove
        val newFolderTop = if (isBelow) folderTop else maxOf(folderTop, area.top + height + gap)

        val params = layoutParams as? BaseDragLayer.LayoutParams ?: BaseDragLayer.LayoutParams(width, height)
        params.width = width
        params.height = height
        params.customPosition = true
        params.x = (folderLeft + (folderWidth - width) / 2).coerceIn(area.left, area.right - width)
        params.y = if (isBelow) newFolderTop + folderHeight + gap else newFolderTop - gap - height
        layoutParams = params
        return newFolderTop
    }

    fun open() {
        if (parent != null) return
        launcher.dragLayer.addView(this)
        alpha = 0f
        scaleX = START_SCALE
        scaleY = START_SCALE
        animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(OPEN_DELAY_MS).setDuration(OPEN_MS).start()
    }

    fun close(animate: Boolean) {
        if (animate) {
            animate().alpha(0f).scaleX(START_SCALE).scaleY(START_SCALE).setStartDelay(0).setDuration(CLOSE_MS)
                .withEndAction(::remove).start()
        } else {
            animate().cancel()
            remove()
        }
    }

    private fun remove() {
        launcher.dragLayer.removeView(this)
        host.stopUpdates(this)
    }

    companion object {
        private const val GAP_DP = 12
        private const val PADDING_DP = 8
        private const val MIN_HEIGHT_DP = 80
        private const val START_SCALE = 0.9f
        private const val OPEN_DELAY_MS = 100L
        private const val OPEN_MS = 220L
        private const val CLOSE_MS = 120L

        /** Returns `null` if the user didn't choose a widget for the [folder]. */
        @JvmStatic
        fun create(folder: Folder, context: Context): FolderWidgetView? {
            val launcher = context as? HomeActivity ?: return null
            if (folder.isInAppDrawer || launcher.dragController.isDragging) return null
            val key = getWidget(launcher, folder.info.id) ?: return null
            val widgets = PopupWidgets.getInstance(launcher)
            val widgetId = widgets.getWidgetId(key) ?: return null
            return FolderWidgetView(launcher, widgetId, widgets.host.getInfo(widgetId) ?: return null)
        }

        fun getWidget(context: Context, folderId: Int): ComponentKey? = UltimateSettings.get(context).folderWidgets[folderId]

        fun setWidget(context: Context, folderId: Int, widget: ComponentKey?) {
            UltimateSettings.get(context).folderWidgets[folderId] = widget
        }

        /** Forgets the widgets of deleted folders, because a new folder can get the same id. */
        fun removeUnused(context: Context, folderIds: Set<Int>) {
            val prefs = UltimateSettings.get(context)
            val unused = prefs.folderWidgets.value.keys - folderIds
            if (unused.isEmpty()) return
            (unused - LayoutModes.getOtherFolderIds(context)).forEach { prefs.folderWidgets[it] = null }
        }
    }
}

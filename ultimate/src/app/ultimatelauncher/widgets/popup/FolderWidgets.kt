package app.ultimatelauncher.widgets.popup

import android.content.Context
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import app.ultimatelauncher.folder.FolderCards
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.folder.Folder
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.min
import kotlin.math.roundToInt

/** The widget of an open folder. It's above the folder, or below it if there is more space. */
class FolderWidgets private constructor(private val launcher: HomeActivity, private val folder: Folder, private val view: FolderWidgetView) {

    private val density = launcher.resources.displayMetrics.density
    private val gap = (GAP_DP * density).roundToInt()
    private val leastHeight = (MIN_HEIGHT_DP * density).roundToInt()

    init {
        view.setOnHold { view.startResizing(folder::updateWidgetPlaces) }
    }

    /**
     * Decides where the widget goes in the [area] for folders.
     *
     * @param folderTop where the folder would be without it.
     * @return where the folder has to be, so that it has enough space.
     */
    fun place(area: Rect, folderLeft: Int, folderTop: Int, folderWidth: Int, folderHeight: Int): Int {
        val space = area.height() - folderHeight - gap
        view.visibility = if (space >= leastHeight) View.VISIBLE else View.GONE
        if (space < leastHeight) return folderTop

        val wanted = view.wantedSize
        val width = min(wanted.width, area.width())
        val height = min(wanted.height, space)
        val hasSpaceBelow = folderTop + folderHeight + gap + height <= area.bottom
        val hasSpaceAbove = folderTop - gap - height >= area.top
        val isBelow = hasSpaceBelow && !hasSpaceAbove
        val newTop = if (isBelow) folderTop else maxOf(folderTop, area.top + height + gap)
        view.isAboveFolder = !isBelow
        val params = view.layoutParams as? BaseDragLayer.LayoutParams ?: BaseDragLayer.LayoutParams(width, height)
        params.width = width
        params.height = height
        params.customPosition = true
        params.x = (folderLeft + (folderWidth - width) / 2).coerceIn(area.left, area.right - width)
        params.y = if (isBelow) newTop + folderHeight + gap else newTop - gap - height
        view.layoutParams = params
        return newTop
    }

    fun open() {
        if (view.parent != null) return
        view.showNext()
        launcher.dragLayer.addView(view)
        view.open()
    }

    fun close(animate: Boolean) {
        view.stopResizing()
        view.close(animate) { launcher.dragLayer.removeView(view) }
    }

    /** Whether a touch belongs to the widget. */
    fun takes(ev: MotionEvent) = view.visibility == View.VISIBLE && launcher.dragLayer.isEventOverView(view, ev)

    fun startsBeside(ev: MotionEvent) = view.startsBeside(ev)

    fun onTouchBeside(ev: MotionEvent) = view.onTouchBeside(ev)

    /** Returns true if the size was being changed. The first touch somewhere else only ends that. */
    fun stopResizing(): Boolean = view.isResizing.also { view.stopResizing() }

    companion object {
        private const val GAP_DP = 12
        const val MIN_HEIGHT_DP = 80

        /** Returns `null` if the user didn't choose a widget for the [folder]. */
        @JvmStatic
        fun create(folder: Folder, context: Context): FolderWidgets? {
            val launcher = context as? HomeActivity ?: return null
            if (folder.isInAppDrawer || launcher.dragController.isDragging) return null
            return createView(launcher, folder.info.id)?.let { FolderWidgets(launcher, folder, it) }
        }

        fun createView(launcher: HomeActivity, folderId: Int): FolderWidgetView? = FolderCards.prepare(launcher, folderId)?.let { FolderWidgetView(launcher, launcher.deviceProfile, it) }
    }
}

package app.ultimatelauncher.folder

import android.graphics.Point
import android.graphics.Rect
import android.view.View
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Launcher
import com.android.launcher3.folder.Folder
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.touch.ItemClickHandler

/** Folders that look like their first app. A tap opens this app, and a swipe up opens the folder. */
object FolderCover {

    @JvmStatic
    fun isOn(folder: FolderInfo): Boolean = folder.hasOption(FolderInfo.FLAG_COVER_MODE)

    /** The app that the folder looks like, or null if it looks like a folder. */
    @JvmStatic
    fun findApp(icon: FolderIcon): WorkspaceItemInfo? = if (isOn(icon.mInfo) && icon.card == null && icon.outerFolder == null) FolderSorting.sort(icon.context, icon.mInfo).firstOrNull() as? WorkspaceItemInfo else null

    /** Returns false if the folder has to open instead. */
    @JvmStatic
    fun openApp(icon: FolderIcon, view: View): Boolean {
        val app = findApp(icon) ?: return false
        ItemClickHandler.onClickAppShortcut(view, app, Launcher.getLauncher(view.context))
        return true
    }

    /**
     * Where the first app starts when the folder opens: with the middle of its icon in the middle of the closed folder.
     *
     * @param icon the place of the picture in its view, which is scaled by [scale] around its pivot.
     * @param offsetX how much further the content of the folder starts, before [folderScale].
     */
    @JvmStatic
    fun getStart(view: View, icon: Rect, scale: Float, radius: Int, folderScale: Float, offsetX: Int, offsetY: Int): Point {
        fun place(offset: Int, pivot: Float, middle: Float) = ((radius + offset) / folderScale - pivot - scale * (middle - pivot)).toInt()
        return Point(place(offsetX, view.pivotX, icon.exactCenterX()), place(offsetY, view.pivotY, icon.exactCenterY()))
    }

    /** How the first app has to move and shrink inside a closing folder to end as the icon on the home screen. */
    class Landing(@JvmField val app: WorkspaceItemInfo, @JvmField val x: Float, @JvmField val y: Float, @JvmField val scale: Float)

    /**
     * While it closes, the folder moves by [moveX] and [moveY], and its content shrinks to [contentScale].
     * Null if the folder doesn't look like an app, or if the app is on another page.
     */
    fun findLanding(folder: Folder, moveX: Float, moveY: Float, contentScale: Float): Landing? {
        val icon = folder.folderIcon
        val app = findApp(icon) ?: return null
        if (folder.content.currentPage != 0) return null
        val view = folder.getItemsOnPage(0).firstOrNull { it.tag === app } as? BubbleTextView ?: return null

        val activity = Launcher.getLauncher(icon.context)
        val size = activity.deviceProfile.iconSizePx
        val end = floatArrayOf((icon.width - size) / 2f, icon.paddingTop.toFloat())
        val endSize = size * activity.dragLayer.getDescendantCoordRelativeToSelf(icon, end)
        val content = floatArrayOf(0f, 0f).also { activity.dragLayer.getDescendantCoordRelativeToSelf(folder.content, it) }
        val start = floatArrayOf(0f, 0f).also { activity.dragLayer.getDescendantCoordRelativeToSelf(view, it) }
        val picture = Rect().also(view::getIconBounds)
        val scale = endSize / (contentScale * view.iconSize)

        /** Solves "content + move + contentScale * (start + result + pivot + scale * (edge - pivot)) = end". */
        fun solve(end: Float, content: Float, move: Float, start: Float, pivot: Float, edge: Int) = (end - content - move) / contentScale - start - pivot - scale * (edge - pivot)
        return Landing(
            app = app,
            x = solve(end[0], content[0] - folder.translationX, moveX, start[0] - content[0], view.pivotX, picture.left),
            y = solve(end[1], content[1] - folder.translationY, moveY, start[1] - content[1], view.pivotY, picture.top),
            scale = scale,
        )
    }
}

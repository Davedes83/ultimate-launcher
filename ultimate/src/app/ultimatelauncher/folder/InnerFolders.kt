package app.ultimatelauncher.folder

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import app.ultimatelauncher.home.launcherNullable
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.BubbleTextView
import com.android.launcher3.DropTarget.DragObject
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.Utilities
import com.android.launcher3.Workspace
import com.android.launcher3.dagger.LauncherComponentProvider
import com.android.launcher3.folder.Folder
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.logging.InstanceIdSequence
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.widget.PendingAddShortcutInfo
import java.util.function.Predicate
import kotlin.math.abs
import kotlin.math.hypot

/** Folders inside of other folders on the home screen. They can't have folders themselves. */
object InnerFolders {

    /** Whether the [item] can be moved into the [folder]. */
    @JvmStatic
    fun accepts(context: Context, folder: FolderInfo, item: ItemInfo): Boolean {
        if (item !is FolderInfo) return FolderInfo.willAcceptItemType(item.itemType)
        // Folders in the app drawer have no place on the home screen
        val isOnHome = folder.container != ItemInfo.NO_ID && item.container != ItemInfo.NO_ID
        return isOnHome && UltimateSettings.get(context).foldersInFolders.value && item !== folder && !folder.isInner && !item.hasFolders()
    }

    private fun FolderInfo.hasFolders() = getContents().any { it is FolderInfo }

    // Dragging inside of an open folder

    /** The folder below the finger that takes what's dragged, if it's dropped now. */
    @JvmStatic
    fun findTarget(folder: Folder, drag: DragObject, center: FloatArray): FolderIcon? = findIcon(folder, drag) { icon, x, y ->
        hypot(center[0] - x, center[1] - y) < icon.activity.deviceProfile.folderChildIconSizePx * 0.5f
    }

    /** Whether the finger is in the place of such a folder, but maybe still at its edge. */
    @JvmStatic
    fun isClose(folder: Folder, drag: DragObject, center: FloatArray): Boolean = findIcon(folder, drag) { icon, x, y ->
        abs(center[0] - x) < icon.width / 2f && abs(center[1] - y) < icon.height / 2f
    } != null

    /** The app below the finger that turns into a folder together with what's dragged, if it's dropped now. */
    @JvmStatic
    fun findAppTarget(folder: Folder, drag: DragObject, center: FloatArray): BubbleTextView? {
        if (drag.dragInfo is PendingAddShortcutInfo || !canCreate(folder.context, folder.info, drag.dragInfo)) return null
        val places = folder.content.currentCellLayout?.shortcutsAndWidgets ?: return null
        val reach = (folder.context.launcherNullable ?: return null).deviceProfile.folderChildIconSizePx * 0.45f
        val bounds = Rect()
        return (0 until places.childCount).map(places::getChildAt).filterIsInstance<BubbleTextView>().firstOrNull { app ->
            if (!app.isVisible || app.tag === drag.dragInfo || app.tag !in folder.info.getContents()) return@firstOrNull false
            app.getIconBounds(bounds)
            val middle = floatArrayOf(bounds.exactCenterX(), bounds.exactCenterY())
            Utilities.getDescendantCoordRelativeToAncestor(app, folder, middle, false)
            hypot(center[0] - middle[0], center[1] - middle[1]) < reach
        }
    }

    /** Whether the [item] and an app in the [folder] can become a folder inside of it. */
    fun canCreate(context: Context, folder: FolderInfo, item: ItemInfo): Boolean {
        if (folder.container == ItemInfo.NO_ID || folder.isInner || !FolderInfo.willAcceptItemType(item.itemType)) return false
        // With a single one left, there would be nothing else in the folder
        return UltimateSettings.get(context).foldersInFolders.value && folder.getContents().count { it !== item } >= 2
    }

    private fun findIcon(folder: Folder, drag: DragObject, isWanted: (FolderIcon, Float, Float) -> Boolean): FolderIcon? {
        // Something from the widget list may still have questions before it's there
        if (drag.dragInfo is PendingAddShortcutInfo) return null
        val places = folder.content.currentCellLayout?.shortcutsAndWidgets ?: return null
        val plate = Rect()
        return (0 until places.childCount).map(places::getChildAt).filterIsInstance<FolderIcon>().firstOrNull { icon ->
            if (!icon.acceptDrop(drag.dragInfo)) return@firstOrNull false
            icon.getPreviewBounds(plate)
            val middle = floatArrayOf(plate.exactCenterX(), plate.exactCenterY())
            Utilities.getDescendantCoordRelativeToAncestor(icon, folder, middle, false)
            isWanted(icon, middle[0], middle[1])
        }
    }

    // Changes

    /** Puts a new folder with both where the [app] is. Only call this if [canCreate]. */
    fun combine(outer: Folder, app: ItemInfo, item: ItemInfo): FolderInfo {
        val inner = FolderInfo()
        outer.addFolderContent(inner, outer.info.getContents().indexOf(app), false)
        outer.removeFolderContent(false, app, item)
        val folder = outer.getInnerIcon(inner).folder
        folder.addFolderContent(app)
        folder.addFolderContent(item)
        return inner
    }

    /** Moves the [item] from the [outer] folder into the [inner] one. */
    fun put(outer: Folder, inner: FolderInfo, item: ItemInfo) {
        // If only the inner one is left, the outer one goes away
        outer.getInnerIcon(inner).folder.addFolderContent(item)
        outer.removeFolderContent(false, item)
    }

    /** Names a new folder after what's in it, like on the home screen. */
    fun suggestName(outer: Folder, inner: FolderInfo) = LauncherComponentProvider.get(outer.context).folderNameSuggestionLoader.getSuggestedFolderName(inner.getAppContents()) { names ->
        if (inner in outer.info.getContents()) outer.getInnerIcon(inner).setLabelSuggestion(names, InstanceIdSequence().newInstanceId())
    }

    /** Moves the [item] out of the [folder] to the next free place. Returns false if there is none. */
    fun moveToHome(launcher: Launcher, folder: Folder, item: ItemInfo): Boolean {
        val cell = IntArray(2)
        val screen = launcher.accessibilityDelegate.findSpaceOnWorkspace(item, cell)
        if (screen == -1) return false
        // First of all, because a folder with a single app goes away, and everything that the database still has in it
        launcher.modelWriter.moveItemInDatabase(item, CONTAINER_DESKTOP, screen, cell[0], cell[1])
        folder.removeFolderContent(false, item)
        // A new page isn't ready before the next frame
        launcher.workspace.post { launcher.inflateAndBindItemWithAnimation(item) }
        return true
    }

    /** Puts the last app of a folder where the folder was. Returns false if the folder isn't there anymore. */
    @JvmStatic
    fun dissolve(inner: Folder): Boolean = dissolve(inner.outer ?: return false, inner.info)

    private fun dissolve(outer: Folder, inner: FolderInfo): Boolean {
        val launcher = outer.context.launcherNullable ?: return false
        val rank = outer.info.getContents().indexOf(inner)
        if (rank < 0) return false
        val last = inner.getContents().firstOrNull()
        inner.getContents().clear()
        // The outer folder never has too few in between
        if (last != null) outer.addFolderContent(last, rank, false)
        outer.removeFolderContent(false, inner)
        launcher.modelWriter.deleteCollectionAndContentsFromDatabase(inner)
        return true
    }

    /** Apps can be gone since the last time. */
    @JvmStatic
    fun tidy(outer: Folder) = outer.info.innerFolders.filter { it.getContents().size <= 1 }.forEach { dissolve(outer, it) }

    private val FolderInfo.innerFolders get() = getContents().filterIsInstance<FolderInfo>()

    /** Removes apps from all folders in the [outer] one. */
    @JvmStatic
    fun removeMatching(outer: Folder, matcher: Predicate<ItemInfo>) = outer.info.innerFolders.forEach { inner ->
        val apps = inner.getContents().filter(matcher::test)
        if (apps.isNotEmpty()) outer.getInnerIcon(inner).folder.removeFolderContent(false, *apps.toTypedArray())
    }

    /** The icon of a folder that is inside of another one. */
    @JvmStatic
    fun findIcon(workspace: Workspace<*>, id: Int): FolderIcon? {
        val outer = workspace.mapOverItems { info, view -> view is FolderIcon && info is FolderInfo && info.innerFolders.any { it.id == id } } as? FolderIcon ?: return null
        return outer.folder.getInnerIcon(outer.mInfo.innerFolders.first { it.id == id })
    }

    /** All folders that this one can be moved into. */
    fun findPlaces(launcher: Launcher, folder: FolderInfo): List<FolderIcon> = buildList {
        if (folder.isInner) return@buildList
        launcher.workspace.mapOverItems { _, view ->
            if (view is FolderIcon && accepts(launcher, view.mInfo, folder)) add(view)
            false
        }
    }

    fun move(launcher: Launcher, icon: FolderIcon, target: FolderIcon) {
        launcher.workspace.removeWorkspaceItem(icon)
        target.folder.addFolderContent(icon.mInfo)
    }

    // Look

    /** Behind the small icons of an inner folder, in the open folder around it. */
    @JvmStatic
    fun getPlateColor(background: Int) = if (ColorUtils.calculateLuminance(ColorUtils.setAlphaComponent(background, 255)) < 0.4) ON_DARK else ON_LIGHT

    private val ON_DARK = ColorUtils.setAlphaComponent(Color.WHITE, 0x33)
    private val ON_LIGHT = ColorUtils.setAlphaComponent(Color.BLACK, 0x1F)
}

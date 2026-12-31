package app.ultimatelauncher.folder

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.view.doOnNextLayout
import androidx.recyclerview.widget.RecyclerView
import app.ultimatelauncher.drawer.DrawerFolderView
import app.ultimatelauncher.drawer.DrawerFolders
import app.ultimatelauncher.drawer.DrawerItem
import app.ultimatelauncher.drawer.DrawerList
import app.ultimatelauncher.gestures.OpenFolder
import app.ultimatelauncher.gestures.slideUpDrawer
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Workspace
import com.android.launcher3.allapps.ActivityAllAppsContainerView.AdapterHolder
import com.android.launcher3.anim.AnimatorListeners.forEndCallback
import com.android.launcher3.folder.FolderIcon
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

// Opens a folder that the user chose for a gesture, wherever it is

/** Tells the user if the folder is gone. */
suspend fun HomeActivity.openFolder(folder: OpenFolder) {
    if (folder.isInDrawer) {
        if (!openInDrawer(folder)) tell(R.string.action_folder_gone_drawer)
    } else {
        if (!openOnHomeScreen(folder)) tell(R.string.action_folder_gone)
    }
}

private fun HomeActivity.tell(@StringRes text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

private suspend fun HomeActivity.openOnHomeScreen(folder: OpenFolder): Boolean {
    // Right after a start, the pages are still empty
    withTimeoutOrNull(LOADING) { while (isWorkspaceLoading) delay(LOOK_AGAIN) }
    val icon = folder.findIn(workspace.findFolders(), { it.mInfo.id }, { it.mInfo.title?.toString().orEmpty() }) ?: return false
    if (!isInState(LauncherState.NORMAL)) goHome()
    workspace.showPageOf(icon)
    icon.open()
    return true
}

/** The ones on all pages and in the dock, without those in other folders. */
private fun Workspace<*>.findFolders(): List<FolderIcon> = buildList {
    mapOverItems { _, view ->
        if (view is FolderIcon) add(view)
        false
    }
}

private suspend fun HomeActivity.goHome() = suspendCancellableCoroutine { waiting ->
    stateManager.goToState(LauncherState.NORMAL, true, forEndCallback(Runnable { if (waiting.isActive) waiting.resume(Unit) }))
}

/** A folder opens out of its icon, so that has to be on the screen. */
private suspend fun Workspace<*>.showPageOf(icon: FolderIcon) {
    // The dock isn't one of the pages
    val page = indexOfChild(getParentCellLayoutForView(icon) ?: return)
    if (page < 0 || !isPageInTransition && visiblePageIndices.contains(page)) return
    snapToPage(page)
    suspendCancellableCoroutine { waiting ->
        // The page is still in the middle of its last step
        setOnPageTransitionEndCallback { post { if (waiting.isActive) waiting.resume(Unit) } }
    }
}

/** Like a tap on the folder. One that looks like its first app opens too, and not that app. */
internal fun FolderIcon.open() {
    val folder = folder ?: return
    if (isAttachedToWindow && !folder.isOpen && !folder.isDestroyed && !RoundFolderView.open(this)) folder.animateOpen()
}

// App drawer

private suspend fun HomeActivity.openInDrawer(chosen: OpenFolder): Boolean {
    val list = appsView.personalAppList as? DrawerList<*> ?: return false
    val all = DrawerFolders.INSTANCE.get(this).all.filterNotNull().first()
    val key = DrawerList.getKey(chosen.findIn(all, { it.id }, { it.title })?.id ?: return false)
    val hasTab = list.tabs.any { it.key == key }
    // Folders without apps aren't shown, and neither are any of them next to categories
    if (!list.canOpen(key)) return false

    appsView.switchToTab(AdapterHolder.MAIN)
    if (hasTab) list.selectTab(key)
    slideUpDrawer()
    // The user can have changed their mind on the way
    if (!isInState(LauncherState.ALL_APPS) || appsView.isSearching) return true
    val apps = appsView.activeRecyclerView ?: return true
    if (hasTab) {
        apps.scrollToTop()
    } else {
        val position = list.findPosition(key)
        apps.show(position)
        (apps.findViewHolderForAdapterPosition(position)?.itemView as? DrawerFolderView<*>)?.open()
    }
    return true
}

private fun DrawerList<*>.canOpen(key: String) = tabs.any { it.key == key } || findPosition(key) >= 0

private fun DrawerList<*>.findPosition(key: String) = adapterItems.indexOfFirst { it is DrawerItem && it.key == key }

/** Goes on when the list is there. */
private suspend fun RecyclerView.show(position: Int) {
    if (position < 0) return
    suspendCancellableCoroutine { waiting ->
        // Nothing can be added to the screen in the middle of a layout
        doOnNextLayout { post { if (waiting.isActive) waiting.resume(Unit) } }
        scrollToPosition(position)
        requestLayout()
    }
}

private const val LOADING = 5_000L
private const val LOOK_AGAIN = 50L

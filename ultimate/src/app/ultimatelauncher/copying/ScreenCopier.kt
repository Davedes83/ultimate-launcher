package app.ultimatelauncher.copying

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import app.ultimatelauncher.copying.ScreenItem.Kind
import com.android.launcher3.Utilities
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** How much has been found so far. */
data class CopyProgress(val pages: Int, val apps: Int, val folders: Int, val widgets: Int)

/**
 * Opens another launcher, turns its pages, opens its folders and remembers what is there. It only taps on folders.
 *
 * @param screen how large it is.
 */
internal class ScreenCopier(
    private val service: AccessibilityService,
    private val launcher: String,
    private val launcherName: String,
    private val screen: Rect,
    private val onProgress: (CopyProgress) -> Unit,
) {
    private lateinit var apps: InstalledApps
    private lateinit var reader: ScreenReader

    private val contents = mutableMapOf<ScreenItem, List<ScreenItem>>()
    private val pictures = mutableMapOf<ScreenItem, IconColors>()
    private val seen = mutableListOf<ScreenPage>()

    /** What the other launcher told, for a report if something is missing. */
    val report = StringBuilder()

    /** Throws an [IllegalStateException] if the other launcher doesn't show up. */
    suspend fun copy(): CopiedScreen = withContext(Dispatchers.Default) {
        apps = InstalledApps(service, launcher)
        reader = ScreenReader(launcher, screen, apps, FolderNames(service, launcher))

        val first = open() ?: error("$launcher doesn't open")
        val pages = lookAtAll(findStart(first))
        val everything = pages.flatMap { it.items } + contents.values.flatten()
        CopiedScreen(
            launcherName,
            screen,
            pages.map { it.items },
            contents,
            everything.filter { it.kind == Kind.APP }.distinct().mapNotNull { item -> apps.find(item.name, pictures[item])?.let { item to it.flattenToString() } }.toMap(),
        )
    }

    // Pages

    /** Goes to the first page. The launcher can open with any of them. */
    private suspend fun findStart(page: ScreenPage): ScreenPage {
        val passed = mutableListOf(page)
        while (passed.size < MAX_PAGES) {
            val next = turn(passed.last(), forward = false) ?: break
            // Some launchers go on with the last page
            if (passed.any(next::isLike)) return next
            passed += next
        }
        // Before the first page, there can be another app with news
        returnTo(passed.last())
        return passed.last()
    }

    /** Reads this page and all that come after it. */
    private suspend fun lookAtAll(start: ScreenPage): List<ScreenPage> {
        var page = start
        while (true) {
            look(page)
            page = (if (seen.size < MAX_PAGES) turn(page, forward = true) else null) ?: break
            if (seen.any(page::isLike)) break
        }
        return seen
    }

    /** Returns null if there's no page in this direction. */
    private suspend fun turn(page: ScreenPage, forward: Boolean): ScreenPage? {
        val action = if (forward) AccessibilityAction.ACTION_SCROLL_FORWARD else AccessibilityAction.ACTION_SCROLL_BACKWARD
        val opposite = if (forward) AccessibilityAction.ACTION_SCROLL_BACKWARD else AccessibilityAction.ACTION_SCROLL_FORWARD
        repeat(MAX_EMPTY) {
            val pager = readRoot()?.let(reader::findPager)
            val actions = pager?.actionList.orEmpty()
            if (action !in actions || pager?.performAction(action.id) != true) {
                // If it offers the other direction, it's the last page
                return if (opposite in actions) null else swipe(page, forward)
            }
            val next = waitForPage { !it.isLike(page) }
            if (next?.isLike(page) == false) return next
            // A page with nothing to copy looks the same as this one, and there can be others after it
        }
        return null
    }

    /** For launchers that don't say that they have pages. */
    private suspend fun swipe(page: ScreenPage, forward: Boolean): ScreenPage? {
        // A page with nothing to copy looks the same, and a busy phone can miss a swipe
        repeat(3) {
            swipe(forward)
            val next = waitForPage { !it.isLike(page) } ?: return null
            if (!next.isLike(page)) return next
        }
        return null
    }

    private suspend fun returnTo(page: ScreenPage) {
        if (waitForPage(isWanted = page::isLike)?.isLike(page) == true) return
        // The page after this isn't always the same one
        var now = open() ?: return
        for (forward in listOf(false, true)) {
            for (count in 1..MAX_PAGES) {
                if (now.isLike(page)) return
                now = turn(now, forward) ?: break
            }
        }
    }

    /** Reads the folders of a [page]. */
    private suspend fun look(page: ScreenPage) {
        seen += page
        remember(page.items)
        report.append("== Page ${seen.size}\n").append(readRoot()?.let { ScreenReader.describe(it, launcher) })
        tell()
        page.items.filter { it.kind == Kind.FOLDER }.forEach { folder ->
            // The dock is the same on every page
            if (contents.keys.any(folder::isLike)) return@forEach
            contents[folder] = readFolder(folder, page)
            tell()
            returnTo(page)
        }
    }

    private suspend fun open(): ScreenPage? {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(launcher).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        withContext(Dispatchers.Main) { service.startActivity(home) }
        // It can go to another page after it's there
        delay(OPENING)
        return waitForPage(FIRST_TIMEOUT)
    }

    // Folders

    private suspend fun readFolder(folder: ScreenItem, page: ScreenPage): List<ScreenItem> {
        val home = readRoot() ?: return emptyList()
        val homePager = reader.findPager(home)
        val view = reader.find(home, folder)
        if (view?.performAction(AccessibilityNodeInfo.ACTION_CLICK) != true) tap(folder.bounds)
        fun ScreenPage.findNew(): List<ScreenItem> {
            val new = items.filter { item -> item.kind == Kind.APP && page.items.none(item::isLike) }
            // The name of the folder is also there, and an app can have the same one. But it isn't as high as the icons
            val height = new.maxOfOrNull { it.bounds.height() } ?: 0
            return new.filter { it.name != folder.name || it.bounds.height() > height * 0.6f }
        }
        val open = waitForPage { it.findNew().isNotEmpty() }
        if (open == null || open.findNew().isEmpty()) return emptyList()
        report.append("== Folder ${folder.name}\n").append(readRoot()?.let { ScreenReader.describe(it, launcher) })

        val found = open.findNew().inReadingOrder().toMutableList()
        remember(found)
        var last: ScreenPage = open
        while (found.size < MAX_IN_FOLDER) {
            val pager = readRoot()?.let(reader::findPager)?.takeIf { it != homePager } ?: break
            if (AccessibilityAction.ACTION_SCROLL_FORWARD !in pager.actionList || !pager.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) break
            val next = waitForPage { !it.isLike(last) }?.takeUnless { it.isLike(last) } ?: break
            // A list scrolls a part of the way, and then begins with the last ones from before
            val all = next.findNew().inReadingOrder()
            val known = (minOf(all.size, found.size) downTo 1).firstOrNull { count -> all.take(count).map { it.name } == found.takeLast(count).map { it.name } } ?: 0
            val new = all.drop(known)
            remember(new)
            found += new
            last = next
        }
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        return found
    }

    /** From row to row. The first and the last row of a list can be cut off. */
    private fun List<ScreenItem>.inReadingOrder(): List<ScreenItem> {
        val rows = mutableListOf<MutableList<ScreenItem>>()
        sortedBy { it.bounds.centerY() }.forEach { item ->
            val row = rows.lastOrNull()?.takeIf { item.bounds.centerY() - it.first().bounds.centerY() < SAME_ROW }
            if (row == null) rows += mutableListOf(item) else row += item
        }
        return rows.flatMap { row -> row.sortedBy { it.bounds.centerX() } }
    }

    // Reading

    private fun readRoot(): AccessibilityNodeInfo? {
        // Android updates what it remembers with events, and some launchers forget them
        if (Utilities.ATLEAST_T) service.clearCache()
        return service.rootInActiveWindow?.takeIf { it.packageName == launcher }
    }

    private fun readPage(): ScreenPage? = readRoot()?.let(reader::read)

    /** Waits until nothing moves. Returns the last page after some time, even if it isn't the wanted one. */
    private suspend fun waitForPage(timeout: Long = TIMEOUT, isWanted: (ScreenPage) -> Boolean = { it.items.isNotEmpty() }): ScreenPage? {
        val end = System.currentTimeMillis() + timeout
        var last: ScreenPage? = null
        while (System.currentTimeMillis() < end) {
            delay(PAUSE)
            val page = readPage()
            if (page != null && page.items == last?.items && isWanted(page)) return page
            last = page
        }
        return last
    }

    private fun tell() {
        val items = seen.flatMap { it.items }.filterNot { it.isInDock } + contents.values.flatten()
        fun count(kind: Kind) = items.count { it.kind == kind }
        onProgress(CopyProgress(seen.size, count(Kind.APP), count(Kind.FOLDER), count(Kind.WIDGET)))
    }

    /** Looks at the colors of the icons whose name belongs to more than one app. */
    private suspend fun remember(items: List<ScreenItem>) {
        val icons = items.filter { it.kind == Kind.APP && apps.isAmbiguous(it.name) && it !in pictures }
        if (icons.isEmpty()) return
        val picture = takePicture() ?: return
        icons.forEach { pictures[it] = IconColors.of(picture, it.bounds) }
    }

    private suspend fun takePicture(): Bitmap? {
        if (!Utilities.ATLEAST_R) return null
        // Android refuses it if the last one was just before
        delay(PICTURE_PAUSE)
        return suspendCancellableCoroutine { continuation ->
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                service.mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        val picture = result.hardwareBuffer.use { Bitmap.wrapHardwareBuffer(it, result.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false) }
                        continuation.resume(picture)
                    }

                    override fun onFailure(errorCode: Int) {
                        Log.w(TAG, "No picture: $errorCode")
                        continuation.resume(null)
                    }
                },
            )
        }
    }

    // Touches

    private suspend fun swipe(forward: Boolean) {
        val y = screen.top + screen.height() * 0.6f
        val left = screen.left + screen.width() * 0.12f
        val right = screen.left + screen.width() * 0.88f
        val path = Path().apply {
            moveTo(if (forward) right else left, y)
            lineTo(if (forward) left else right, y)
        }
        touch(path, 220)
    }

    private suspend fun tap(place: Rect) = touch(Path().apply { moveTo(place.exactCenterX(), place.exactCenterY()) }, 40)

    private suspend fun touch(path: Path, duration: Long) = suspendCancellableCoroutine { continuation ->
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, duration)).build()
        val callback = object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) = continuation.resume(true)

            override fun onCancelled(gestureDescription: GestureDescription?) = continuation.resume(false)
        }
        if (!service.dispatchGesture(gesture, callback, null)) continuation.resume(false)
    }

    private companion object {
        const val TAG = "ScreenCopier"
        const val MAX_PAGES = 20
        const val MAX_EMPTY = 4
        const val MAX_IN_FOLDER = 200
        const val SAME_ROW = 30
        const val PAUSE = 160L
        const val TIMEOUT = 2500L
        const val OPENING = 900L
        const val FIRST_TIMEOUT = 12_000L
        const val PICTURE_PAUSE = 400L
    }
}

package app.ultimatelauncher.copying

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.ultimatelauncher.copying.ScreenItem.Kind

/** Finds the icons, folders and widgets in what the window of another launcher tells about itself. */
internal class ScreenReader(private val launcher: String, private val screen: Rect, private val apps: InstalledApps, private val folders: FolderNames) {

    fun read(root: AccessibilityNodeInfo): ScreenPage {
        val items = mutableListOf<ScreenItem>()
        val places = mutableSetOf<Rect>()
        root.forEachVisible { node, isInDock ->
            val bounds = node.bounds
            places += bounds
            val item = node.toItem(bounds, isInDock)
            if (item != null) items += item
            item == null && !node.isSearchBar(bounds)
        }
        return ScreenPage(items.distinct(), places)
    }

    /** Finds what shows the [item], to open it. */
    fun find(root: AccessibilityNodeInfo, item: ScreenItem): AccessibilityNodeInfo? {
        var found: AccessibilityNodeInfo? = null
        root.forEachVisible { node, isInDock ->
            if (found == null && node.toItem(node.bounds, isInDock)?.isLike(item) == true) found = node
            found == null && !node.isSearchBar(node.bounds)
        }
        return found
    }

    /** Finds what scrolls from page to page: the largest one that isn't in a widget. */
    fun findPager(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val found = mutableListOf<AccessibilityNodeInfo>()
        root.forEachVisible { node, _ ->
            if (node.isScrollable) found += node
            !node.isWidget
        }
        return found.maxByOrNull { it.bounds.run { width() * height() } }?.takeIf { it.bounds.width() > screen.width() / 2 }
    }

    /** [onNode] returns whether what is in the node is needed too. */
    private fun AccessibilityNodeInfo.forEachVisible(isInDock: Boolean = false, depth: Int = 0, onNode: (AccessibilityNodeInfo, Boolean) -> Boolean) {
        if (depth > MAX_DEPTH || !isVisibleToUser) return
        val isDock = isInDock || viewIdResourceName?.substringAfter('/') in DOCKS
        if (!onNode(this, isDock)) return
        repeat(childCount) { index -> getChild(index)?.forEachVisible(isDock, depth + 1, onNode) }
    }

    private val AccessibilityNodeInfo.bounds get() = Rect().also(::getBoundsInScreen)

    private val AccessibilityNodeInfo.isWidget get() = className?.endsWith("AppWidgetHostView") == true || packageName != null && packageName != launcher

    /** The buttons in it can have the same names as apps. */
    private fun AccessibilityNodeInfo.isSearchBar(bounds: Rect) = isClickable && bounds.width() > screen.width() * WIDE && bounds.height() < screen.height() * 0.12f

    private fun AccessibilityNodeInfo.toItem(bounds: Rect, isInDock: Boolean): ScreenItem? {
        // The middle of what is only partly there would be wrong
        if (bounds.isEmpty || !screen.contains(bounds.centerX(), bounds.centerY())) return null
        if (isWidget) {
            val app = findOtherPackage() ?: return null
            return ScreenItem(Kind.WIDGET, contentDescription?.toString().orEmpty(), bounds, app, isInDock)
        }
        // The name of an open folder can be the one of an app
        if (isEditable || !isClickable && !isLongClickable || bounds.width() > screen.width() * WIDE) return null
        val texts = findTexts()
        if (texts.isEmpty()) return null
        if (texts.all(apps::hasName)) return ScreenItem(Kind.APP, texts[0].trim(), bounds, isInDock = isInDock)
        // A folder can have the name of an app
        texts.firstNotNullOfOrNull(folders::find)?.let { name ->
            return ScreenItem(Kind.FOLDER, name, bounds, isInDock = isInDock)
        }
        return texts.firstNotNullOfOrNull(apps::findName)?.let { ScreenItem(Kind.APP, it, bounds, isInDock = isInDock) }
    }

    /** What is in a widget belongs to the app that the widget is from. */
    private fun AccessibilityNodeInfo.findOtherPackage(depth: Int = 0): String? {
        packageName?.toString()?.takeIf { it != launcher && it != "android" }?.let { return it }
        if (depth > MAX_DEPTH) return null
        return (0 until childCount).firstNotNullOfOrNull { getChild(it)?.findOtherPackage(depth + 1) }
    }

    /** The icon and the name can be in one view, or the view that can be tapped is around them. */
    private fun AccessibilityNodeInfo.findTexts(depth: Int = 0): List<String> {
        val own = listOfNotNull(text, contentDescription).map(CharSequence::toString).filter(String::isNotBlank)
        if (own.isNotEmpty() || depth > 3) return own
        return (0 until childCount).mapNotNull(::getChild).filterNot { it.isClickable }.flatMap { it.findTexts(depth + 1) }
    }

    companion object {
        private const val MAX_DEPTH = 40
        private const val WIDE = 0.7f
        private val DOCKS = setOf("hotseat", "dock", "hotseat_layout", "dock_view")

        /** For a report about a launcher that can't be copied. It has nothing of what is in widgets. */
        fun describe(node: AccessibilityNodeInfo, launcher: String, depth: Int = 0): String = buildString {
            if (!node.isVisibleToUser || depth > MAX_DEPTH) return@buildString
            val isOwn = node.packageName == launcher
            val bounds = Rect().also(node::getBoundsInScreen)
            append("  ".repeat(depth)).append(node.className?.toString()?.substringAfterLast('.')).append(' ').append(bounds.toShortString())
            node.viewIdResourceName?.takeIf { isOwn }?.let { append(" #").append(it.substringAfter('/')) }
            if (isOwn) listOf(node.text, node.contentDescription).forEach { if (!it.isNullOrBlank()) append(" \"").append(it).append('"') } else append(' ').append(node.packageName)
            if (node.isClickable) append(" click")
            if (node.isLongClickable) append(" hold")
            if (node.isScrollable) append(" scroll")
            append('\n')
            if (isOwn) repeat(node.childCount) { index -> node.getChild(index)?.let { append(describe(it, launcher, depth + 1)) } }
        }
    }
}

package app.ultimatelauncher.folder

import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.Launcher
import com.android.launcher3.Utilities
import com.android.launcher3.apppairs.AppPairIconDrawable
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.folder.PreviewItemDrawingParams
import com.android.launcher3.icons.DotRenderer
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.touch.ItemClickHandler
import kotlin.math.roundToInt

/**
 * Draws the apps on a folder icon when it's big or has another style than the usual grid. In a big
 * folder every app can be tapped, except in the last place if there are more apps than places:
 * that place shows some of the others, and opens the folder.
 */
class FolderArt(private val icon: FolderIcon) {

    private class Entry(val item: ItemInfo, val params: PreviewItemDrawingParams, val slot: FolderIconStyle.Slot, val opensFolder: Boolean)

    private var entries = emptyList<Entry>()

    /** The apps in a big folder that are behind its last place, and that place. */
    private var others = emptyList<ItemInfo>()
    private var othersSlot: FolderIconStyle.Slot? = null
    private val bounds = Rect()
    private val drawBounds = Rect()
    private val dot = DotRenderer.DrawParams()
    private var dotRenderer: DotRenderer? = null

    private val isBig get() = icon.card != null
    private var style = FolderIconStyle.GRID

    val isActive get() = isBig || style != FolderIconStyle.GRID

    /** Takes over the contents of the folder, and the chosen style. */
    fun update() {
        style = UltimateSettings.get(icon.context).folderIconStyle.value
        entries = if (isActive) createEntries() else emptyList()
        LauncherColors.setDotColors(icon.context, dot)
    }

    /** Sets the area of the folder's background, inside the folder icon. */
    fun setBounds(newBounds: Rect) {
        if (newBounds == bounds) return
        bounds.set(newBounds)
        if (isBig) update()
    }

    private fun createEntries(): List<Entry> {
        others = emptyList()
        othersSlot = null
        val items = FolderSorting.sort(icon.context, icon.mInfo)
        if (items.isEmpty()) return emptyList()
        if (!isBig) {
            return style.getSlots(items.size).zip(items) { slot, item -> Entry(item, load(item), slot, true) }
        }
        if (bounds.isEmpty) return emptyList()

        val places = getPlaces()
        val hasMore = items.size > places.size
        val direct = if (hasMore) places.size - 1 else items.size
        val result = places.zip(items.take(direct)) { slot, item -> Entry(item, load(item), slot, false) }.toMutableList()
        if (hasMore) {
            val place = places.last()
            others = items.drop(direct)
            othersSlot = place
            val size = place.size * 0.44f
            items.drop(direct).take(4).forEachIndexed { index, item ->
                val x = place.x + (index % 2 - 0.5f) * place.size * 0.54f
                val y = place.y + (index / 2 - 0.5f) * place.size * 0.54f
                result += Entry(item, load(item), FolderIconStyle.Slot(x, y, size), true)
            }
        }
        return result
    }

    /** The places for apps in a big folder, in pixels from its top left corner. */
    private fun getPlaces(): List<FolderIconStyle.Slot> {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val short = minOf(w, h)
        val columns = if (icon.cardColumns > 0) {
            icon.cardColumns
        } else if (w > h * 1.4f) {
            (w / h * 1.25f).toInt().coerceIn(2, 4)
        } else if (h > w * 1.4f) {
            1
        } else {
            3
        }
        val rows = if (icon.cardColumns > 0) {
            icon.cardColumns
        } else if (h > w * 1.4f) {
            (h / w * 1.25f).toInt().coerceIn(2, 4)
        } else if (w > h * 1.4f) {
            1
        } else {
            3
        }
        val padding = short * if (columns == rows) 0.05f else 0.08f
        val cellWidth = (w - 2 * padding) / columns
        val cellHeight = (h - 2 * padding) / rows
        val size = minOf(cellWidth, cellHeight) * 0.84f
        val isRtl = Utilities.isRtl(icon.resources)
        return List(columns * rows) {
            val column = if (isRtl) columns - 1 - it % columns else it % columns
            FolderIconStyle.Slot(padding + (column + 0.5f) * cellWidth, padding + (it / columns + 0.5f) * cellHeight, size)
        }
    }

    private fun load(item: ItemInfo) = PreviewItemDrawingParams(0f, 0f, 0f).also { icon.previewItemManager.setDrawable(it, item) }

    /** A big folder's places are in pixels, those of a style are relative to the size. */
    private fun getArea(slot: FolderIconStyle.Slot, out: RectF) {
        val scale = if (isBig) 1f else bounds.width().toFloat()
        val x = bounds.left + slot.x * scale
        val y = bounds.top + slot.y * scale
        val half = slot.size * scale / 2
        out.set(x - half, y - half, x + half, y + half)
    }

    fun draw(canvas: Canvas) {
        val area = RectF()
        for (entry in entries.asReversed()) {
            if (entry.params.hidden) continue
            val drawable = entry.params.drawable ?: continue
            getArea(entry.slot, area)
            area.round(drawBounds)
            canvas.save()
            canvas.rotate(entry.slot.rotation, area.centerX(), area.centerY())
            if (drawable is AppPairIconDrawable) {
                // It always has its usual size, whatever its bounds are
                val scale = area.width() / drawable.intrinsicWidth
                canvas.translate(area.left, area.top)
                canvas.scale(scale, scale)
            } else {
                drawable.bounds = drawBounds
            }
            drawable.draw(canvas)
            canvas.restore()
            if (isBig && !entry.opensFolder) drawDot(canvas, area, countNotifications(entry.item))
        }
        val slot = othersSlot ?: return
        if (!isBig) return
        getArea(slot, area)
        drawDot(canvas, area, others.sumOf(::countNotifications))
    }

    private fun countNotifications(item: ItemInfo): Int = if (item is FolderInfo) item.getContents().sumOf(::countNotifications) else icon.activity.getDotInfoForItem(item)?.notificationCount ?: 0

    /** All apps in a big folder have the same size, so there's only one kind of dot. */
    private fun drawDot(canvas: Canvas, area: RectF, count: Int) {
        if (count == 0) return
        val renderer = (dotRenderer ?: icon.activity.deviceProfile.mDotRendererWorkSpace).withIconSize(area.width().roundToInt())
        dotRenderer = renderer
        area.round(dot.iconBounds)
        dot.scale = 1f
        renderer.draw(canvas, dot, count)
    }

    fun hasDrawable(who: Drawable) = entries.any { it.params.drawable === who }

    /** Hides the app that's moving into the folder until it has arrived there. */
    fun setHidden(item: ItemInfo, isHidden: Boolean) {
        entries.firstOrNull { it.item === item }?.params?.hidden = isHidden
        icon.invalidate()
    }

    /** Puts the center of the app at [index] in [center] and returns its size, or 0 if it's not shown. */
    fun getCenter(index: Int, center: IntArray): Float {
        val entry = entries.getOrNull(index)
        val area = RectF(bounds)
        entry?.let { getArea(it.slot, area) }
        center[0] = area.centerX().toInt()
        center[1] = area.centerY().toInt()
        return if (entry == null) 0f else area.width()
    }

    /** Opens the app at this place of a big folder. Returns false if the folder should open. */
    fun openAppAt(x: Float, y: Float): Boolean {
        if (!isBig) return false
        val area = RectF()
        val entry = entries.firstOrNull {
            getArea(it.slot, area)
            area.inset(-area.width() * 0.08f, -area.height() * 0.08f)
            !it.opensFolder && area.contains(x, y)
        } ?: return false
        val launcher = Launcher.getLauncher(icon.context)
        when (val item = entry.item) {
            is WorkspaceItemInfo -> ItemClickHandler.onClickAppShortcut(icon, item, launcher)
            is AppInfo -> ItemClickHandler.startAppShortcutOrInfoActivity(icon, item, launcher)
            else -> return false
        }
        return true
    }
}

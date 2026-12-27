package app.ultimatelauncher.suggestions.view

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import app.ultimatelauncher.apps.ItemHost
import app.ultimatelauncher.grid.NamePlace
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.suggestions.SuggestedItems
import app.ultimatelauncher.suggestions.Suggestions
import app.ultimatelauncher.suggestions.keepPlaces
import com.android.launcher3.BubbleTextView
import com.android.launcher3.CellLayout
import com.android.launcher3.R
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.model.data.WorkspaceItemInfo
import com.android.launcher3.touch.ItemClickHandler
import com.android.launcher3.util.LauncherBindableItemsContainer.ItemOperator
import com.android.launcher3.views.ActivityContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Shows as many suggested apps as there's room for. They look like the other icons, and are in line with them. */
class SuggestedAppsView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    ViewGroup(context, attrs),
    ItemHost {

    private val suggestions = Suggestions.get(context)
    private val grid = SuggestedAppsGrid(this)
    private var scope: CoroutineScope? = null

    /** What is asked for: the number of apps, the page that they are on, and how often it was asked. */
    private data class Request(val count: Int = 0, val page: Int? = null, val time: Int = 0)

    private val request = MutableStateFlow(Request())

    private val hint = LayoutInflater.from(context).inflate(R.layout.suggested_apps_hint, this, false) as TextView

    init {
        clipChildren = false
        clipToPadding = false
        hint.isVisible = false
        hint.setOnClickListener { context.startActivity(SettingsActivity.createIntent(context, Route.Suggestions)) }
        addView(hint)
    }

    private val icons get() = children.filterIsInstance<BubbleTextView>()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scope = MainScope().also { scope ->
            scope.launch {
                combine(suggestions.now, request, ::Pair).collectLatest { (apps, request) ->
                    // Null as long as nobody knows them
                    if (apps != null && request.count > 0) show(SuggestedItems.load(context, apps, request.count, request.page))
                }
            }
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope?.cancel()
        scope = null
    }

    /** Other apps may be on the page now, and icons can change. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) request.value = request.value.let { it.copy(time = it.time + 1) }
    }

    private fun show(apps: List<WorkspaceItemInfo>) {
        val icons = icons.toMutableList()
        val items = apps.keepPlaces(icons.map { (it.tag as? ItemInfo)?.componentKey }) { it.componentKey }
        while (icons.size > items.size) removeView(icons.removeAt(icons.lastIndex))
        while (icons.size < items.size) icons += createIcon()
        icons.zip(items).forEach { (icon, item) ->
            if ((icon.tag as? ItemInfo)?.targetComponent != item.targetComponent) icon.reset()
            icon.applyFromWorkspaceItem(item)
        }
        hint.isVisible = items.isEmpty() && !suggestions.isOn
    }

    private fun createIcon(): BubbleTextView {
        val icon = LayoutInflater.from(context).inflate(R.layout.app_icon, this, false) as BubbleTextView
        icon.setOnClickListener(ItemClickHandler.INSTANCE)
        addView(icon)
        return icon
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        if (width == 0 || height == 0) return
        grid.update(width, height)
        val home: ActivityContext = ActivityContext.lookupContext(context)
        val names = NamePlace.find(home.deviceProfile, isOnPage = true, isBig = false)
        icons.forEach { icon ->
            icon.namePlace = names
            icon.setPaddingRelative(grid.iconPaddingX, grid.iconPaddingY, if (names == NamePlace.BESIDE) 0 else grid.iconPaddingX, 0)
            icon.measure(MeasureSpec.makeMeasureSpec(grid.iconWidth, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(grid.cellHeight, MeasureSpec.EXACTLY))
        }
        hint.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        request.value = request.value.copy(count = grid.columns * grid.rows, page = grid.page)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        icons.forEachIndexed { index, icon ->
            val column = (index % grid.columns).let { if (isRtl) grid.columns - 1 - it else it }
            val x = grid.getCenterX(column) - icon.measuredWidth / 2
            val y = grid.getTop(index / grid.columns)
            icon.layout(x, y, x + icon.measuredWidth, y + icon.measuredHeight)
        }
        hint.layout(0, 0, hint.measuredWidth, hint.measuredHeight)
    }

    /** So the icons get their notification dots, and apps close into them. */
    override fun mapOverItems(op: ItemOperator): View? = icons.firstOrNull { op.evaluate(it.tag as? ItemInfo, it) }
}

/** Where the icons are. On the home screen it's the grid of the page, without the space that a widget leaves free around it. */
private class SuggestedAppsGrid(private val view: View) {
    var columns = 1
    var rows = 1

    /** The page of the home screen, or null in a stack or a popup. */
    var page: Int? = null

    var iconWidth = 0
    var iconPaddingX = 0
    var iconPaddingY = 0
    var cellHeight = 0
    private var cellWidth = 0

    /** From the start of a cell to the next one. */
    private var stepX = 0
    private var stepY = 0

    /** The cells start this much before the view. */
    private var startX = 0
    private var startY = 0

    fun update(width: Int, height: Int) {
        val home: ActivityContext = ActivityContext.lookupContext(view.context)
        val profile = home.deviceProfile
        val cell = profile.cellSize
        val space = profile.cellLayoutBorderSpacePx
        // The page moves the widget itself, so it's the first of the parents that has a place in a grid
        val widget = generateSequence(view) { it.parent as? View }.firstOrNull { it.layoutParams is CellLayoutLayoutParams }
        val place = widget?.layoutParams as? CellLayoutLayoutParams
        page = (widget?.tag as? ItemInfo)?.screenId?.takeIf { widget.parent?.parent is CellLayout }
        columns = place?.cellHSpan ?: (width.toFloat() / cell.x).roundToInt()
        rows = place?.cellVSpan ?: (height.toFloat() / cell.y).roundToInt()
        columns = max(1, columns)
        rows = max(1, rows)

        fun getStep(size: Int, count: Int, space: Int, missing: Int) = (size + 2 * missing + space) / count
        startX = if (place == null) 0 else max(0, (cell.x * columns + space.x * (columns - 1) - width) / 2)
        startY = if (place == null) 0 else max(0, (cell.y * rows + space.y * (rows - 1) - height) / 2)
        stepX = getStep(width, columns, space.x, startX)
        stepY = getStep(height, rows, space.y, startY)
        cellWidth = stepX - space.x
        cellHeight = stepY - space.y

        // The first and the last name have a bit less room, so nothing is cut off
        iconWidth = min(cellWidth, 2 * min(getCenterX(0), width - getCenterX(columns - 1)))
        iconPaddingX = if (space.x > 0) 0 else max(0, profile.workspaceCellPaddingXPx - (cellWidth - iconWidth) / 2)
        val content = profile.getCellContentHeight(CellLayout.WORKSPACE)
        iconPaddingY = profile.cellYPaddingPx.takeIf { it >= 0 && place != null } ?: max(0, (cellHeight - content) / 2)
    }

    fun getCenterX(column: Int) = column * stepX + cellWidth / 2 - startX

    fun getTop(row: Int) = row * stepY - startY
}

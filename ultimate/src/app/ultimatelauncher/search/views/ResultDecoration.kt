package app.ultimatelauncher.search.views

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.ShortcutResult
import com.android.launcher3.BubbleTextView
import com.android.launcher3.R
import com.android.systemui.shared.system.BlurUtils
import kotlin.math.max

/** Draws the cards behind the rows, and marks the result that Enter opens. */
class ResultDecoration(private val appsView: SearchPanel) : RecyclerView.ItemDecoration() {
    private val resources = appsView.resources
    private val gap = resources.getDimensionPixelSize(R.dimen.search_card_gap)
    private val topPadding = resources.getDimensionPixelSize(R.dimen.search_list_top_padding)
    private val iconPadding = resources.getDimension(R.dimen.search_app_padding)
    private val cardColor: Int
    private val bestColor: Int
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val bounds = RectF()

    init {
        val context = appsView.context
        val hasBlur = BlurUtils.supportsBlursOnWindows()
        cardColor = LauncherColors.result(context, hasBlur)
        bestColor = LauncherColors.bestResult(context, hasBlur)
    }

    override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val item = (parent.getChildViewHolder(view) as? ResultViewHolder)?.item ?: return
        if (item.isInCard) outRect.set(0, gap, 0, gap)
        // The search box covers the edge of the list
        if (item.isAtTop) outRect.top += topPadding
    }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val hasFocus = appsView.searchUiManager.editText?.hasFocus() == true
        parent.children.forEach { view ->
            val item = (parent.getChildViewHolder(view) as? ResultViewHolder)?.item ?: return@forEach
            val isMarked = item.isBest && hasFocus
            if (!item.isInCard && !isMarked) return@forEach
            bounds.set(0f, 0f, view.width.toFloat(), view.height.toFloat())
            // On the wide cell of an app it only goes around the icon and the name
            if (view is BubbleTextView) bounds.inset(max(0f, (view.width - view.iconSize) / 2 - iconPadding), 0f)
            bounds.offset(view.x, view.y)
            paint.color = if (isMarked) bestColor else cardColor
            paint.alpha = (paint.alpha * view.alpha).toInt()
            path.reset()
            path.addRoundRect(bounds, getCorners(resources, item), Path.Direction.CW)
            canvas.drawPath(path, paint)
        }
    }

    companion object {
        private val SearchItem.isInCard get() = result is RowResult || result is ShortcutResult

        /** Only the outer corners of a card are round. */
        fun getCorners(resources: Resources, item: SearchItem): FloatArray {
            val outer = resources.getDimension(R.dimen.search_card_radius)
            val inner = resources.getDimension(R.dimen.search_card_inner_radius)
            val top = if (item.isFirstInGroup) outer else inner
            val bottom = if (item.isLastInGroup) outer else inner
            return floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
        }
    }
}

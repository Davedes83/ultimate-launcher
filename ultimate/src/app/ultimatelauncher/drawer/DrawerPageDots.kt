package app.ultimatelauncher.drawer

import android.content.Context
import android.graphics.Canvas
import androidx.recyclerview.widget.RecyclerView
import app.ultimatelauncher.util.PageDots
import com.android.launcher3.util.Themes

/** Draws a dot for each page of the app drawer below the apps. */
class DrawerPageDots(context: Context) : RecyclerView.ItemDecoration() {

    private val density = context.resources.displayMetrics.density
    private val dots = PageDots(density, findDrawerTextColor(context) ?: Themes.getAttrColor(context, android.R.attr.textColorPrimary))

    override fun onDrawOver(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val pages = parent.layoutManager as? DrawerPagesLayout ?: return
        if (pages.pageCount < 2) return
        val y = parent.height - parent.paddingBottom + HEIGHT_DP * density / 2
        dots.draw(c, parent.width / 2f, y, parent.width * MOST_WIDTH, pages.pageCount, pages.progress, parent.layoutDirection == RecyclerView.LAYOUT_DIRECTION_RTL)
    }

    companion object {
        /** The space that the dots need below the apps. */
        const val HEIGHT_DP = 24

        private const val MOST_WIDTH = 0.6f
    }
}

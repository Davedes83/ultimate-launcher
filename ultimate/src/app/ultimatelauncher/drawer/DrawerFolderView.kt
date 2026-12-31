package app.ultimatelauncher.drawer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.widget.FrameLayout
import app.ultimatelauncher.folder.open
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.views.ActivityContext
import kotlin.math.roundToInt

/** Shows a [DrawerItem]. */
@SuppressLint("ViewConstructor")
class DrawerFolderView<T>(private val activity: T, private val onHold: OnLongClickListener) : FrameLayout(activity) where T : Context, T : ActivityContext {

    private var item: DrawerItem? = null
    private var icon: FolderIcon? = null
    private val card = Rect()

    init {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        clipChildren = false
    }

    fun bind(newItem: DrawerItem) {
        val old = item
        item = newItem
        if (old != null && old.isSameAs(newItem) && old.isContentSame(newItem)) return
        icon?.closeFolder()
        removeAllViews()
        icon = FolderIcon.inflateDrawerIcon(activity, this, newItem.folder).also {
            it.setOnLongClickListener(onHold)
            addView(it)
        }
    }

    fun open() {
        icon?.open()
    }

    fun updateDots() {
        icon?.updateDotInfo()
        icon?.invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (item?.isTile == true) {
            val margin = dp(TILE_MARGIN_DP)
            val size = MeasureSpec.getSize(widthMeasureSpec) - 2 * margin
            card.set(margin, margin, margin + size, margin + size)
            icon?.setCard(card, TILE_COLUMNS)
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        } else {
            val height = activity.deviceProfile.allAppsProfile.cellHeightPx
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val TILE_MARGIN_DP = 6
        const val TILE_COLUMNS = 2
    }
}

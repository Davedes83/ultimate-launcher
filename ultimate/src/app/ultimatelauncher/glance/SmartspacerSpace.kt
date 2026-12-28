package app.ultimatelauncher.glance

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import com.kieronquinn.app.smartspacer.sdk.client.R as SmartspacerR
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The place of the [SmartspacerRow] on the home screen. Its pages need a certain height. With many rows there's less, so
 * the whole row gets smaller until it fits, and wider inside, so that it still fills the width.
 */
class SmartspacerSpace(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val wantedHeight = resources.getDimensionPixelSize(SmartspacerR.dimen.smartspace_height)
    private val row get() = getChildAt(0)
    private var scale = 1f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        scale = if (height in 1 until wantedHeight) height.toFloat() / wantedHeight else 1f
        row.measure(MeasureSpec.makeMeasureSpec((width / scale).roundToInt(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(max(height, wantedHeight), MeasureSpec.EXACTLY))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val row = row
        // It shrinks towards the side where the texts start
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val x = if (isRtl) width - row.measuredWidth else 0
        row.layout(x, 0, x + row.measuredWidth, row.measuredHeight)
        row.pivotX = if (isRtl) row.measuredWidth.toFloat() else 0f
        row.pivotY = 0f
        row.scaleX = scale
        row.scaleY = scale
    }
}

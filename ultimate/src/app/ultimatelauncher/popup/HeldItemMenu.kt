package app.ultimatelauncher.popup

import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.DropTarget.DragObject
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.dragndrop.DragOptions.PreDragCondition
import com.android.launcher3.logging.StatsLogManager.LauncherEvent
import com.android.launcher3.views.OptionsPopupView
import com.android.launcher3.views.OptionsPopupView.OptionItem

/** The menu next to an item on the home screen that is held. */
object HeldItemMenu {

    fun option(launcher: Launcher, @StringRes title: Int, @DrawableRes symbol: Int, onClick: () -> Unit) = OptionItem(launcher, title, symbol, LauncherEvent.IGNORE) {
        onClick()
        true
    }

    fun show(launcher: Launcher, item: View, options: List<OptionItem>): AbstractFloatingView? {
        val place = Rect().also { launcher.dragLayer.getDescendantRectRelativeToSelf(item, it) }
        return OptionsPopupView.show<Launcher>(launcher, RectF(place), options, true)
    }

    /** The [item] stays below its [menu] until the finger moves further away. */
    open class MoveCondition(private val item: View, private val menu: AbstractFloatingView) : PreDragCondition {
        private val distance = item.resources.getDimensionPixelSize(R.dimen.deep_shortcuts_start_drag_threshold)

        override fun shouldStartDrag(distanceDragged: Double) = distanceDragged > distance

        override fun onPreDragStart(dragObject: DragObject) = Unit

        override fun onPreDragEnd(dragObject: DragObject, dragStarted: Boolean) {
            if (dragStarted) menu.close(true) else item.visibility = View.VISIBLE
        }
    }
}

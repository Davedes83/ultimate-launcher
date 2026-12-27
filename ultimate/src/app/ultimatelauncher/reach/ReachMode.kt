package app.ultimatelauncher.reach

import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.DropTarget.DragObject
import com.android.launcher3.LauncherState
import com.android.launcher3.dragndrop.DragController
import com.android.launcher3.dragndrop.DragOptions
import com.android.launcher3.statemanager.StateManager

/** Moves the home screen down, so a thumb can reach the top of a big phone. */
class ReachMode(private val launcher: HomeActivity) :
    StateManager.StateListener<LauncherState>,
    DragController.DragListener,
    ViewGroup.OnHierarchyChangeListener {

    var isActive = false
        private set
    private var isConsumingTouch = false

    fun toggle() {
        if (isActive) {
            reset()
        } else if (launcher.isInState(LauncherState.NORMAL) && !launcher.dragController.isDragging) {
            isActive = true
            launcher.stateManager.addStateListener(this)
            launcher.dragController.addDragListener(this)
            launcher.dragLayer.setOnHierarchyChangeListener(this)
            moveTo(launcher.dragLayer.height * DISTANCE)
        }
    }

    /** Returns whether the home screen was moved down until now. */
    fun reset(isAnimated: Boolean = true): Boolean {
        if (!isActive) return false
        isActive = false
        launcher.stateManager.removeStateListener(this)
        launcher.dragController.removeDragListener(this)
        launcher.dragLayer.setOnHierarchyChangeListener(null)
        if (isAnimated) {
            moveTo(0f)
        } else {
            launcher.dragLayer.animate().cancel()
            launcher.dragLayer.translationY = 0f
        }
        return true
    }

    /** Takes a touch in the free space at the top, which moves the home screen back. */
    fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            isConsumingTouch = isActive && event.y < launcher.dragLayer.translationY
            if (isConsumingTouch) reset()
        }
        return isConsumingTouch
    }

    private fun moveTo(translationY: Float) {
        launcher.dragLayer.animate().translationY(translationY).setDuration(DURATION_MS).setInterpolator(INTERPOLATOR).start()
    }

    override fun onStateTransitionStart(toState: LauncherState) {
        if (toState != LauncherState.NORMAL) reset()
    }

    override fun onDragStart(dragObject: DragObject?, options: DragOptions?) {
        reset()
    }

    override fun onDragEnd() = Unit

    override fun onChildViewAdded(parent: View, child: View) {
        // The lower part is outside the screen, and that's where sheets open
        if (child !is AbstractFloatingView) return
        child.post { if (AbstractFloatingView.getOpenView<AbstractFloatingView>(launcher, TYPES_OUTSIDE) != null) reset() }
    }

    override fun onChildViewRemoved(parent: View, child: View) = Unit

    companion object {
        /** The part of the screen that stays free. */
        private const val DISTANCE = 0.4f
        private const val DURATION_MS = 300L
        private const val TYPES_OUTSIDE = AbstractFloatingView.TYPE_ALL and (AbstractFloatingView.TYPE_ACTION_POPUP or AbstractFloatingView.TYPE_FOLDER).inv()
        private val INTERPOLATOR = PathInterpolator(0.2f, 0f, 0f, 1f)
    }
}

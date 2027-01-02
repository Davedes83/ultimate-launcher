package app.ultimatelauncher.sidedock

import android.content.Intent
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.LauncherState
import com.android.launcher3.statemanager.StateManager
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** The dynamic panel on the home screen. See [SideDockOverlay] for the one in other apps. */
class SideDock(private val launcher: HomeActivity) :
    SideDockHandle.Owner,
    StateManager.StateListener<LauncherState> {

    private val s = UltimateSettings.get(launcher)

    /** Null while the user doesn't want the dock. */
    var handle: SideDockHandle? = null
        private set

    fun start() {
        s.sideDock.observe(launcher) { isOn -> if (isOn) add() else remove() }
        listOf(s.sideDockEdge, s.sideDockPlace, s.sideDockHandleLength).forEach { it.onChange(launcher) { handle?.let { moveHandle(s.sideDockEdge.value, s.sideDockPlace.value) } } }
        listOf(s.sideDockHandle, s.sideDockHandleTransparency).forEach { it.onChange(launcher) { handle?.invalidate() } }
        launcher.stateManager.addStateListener(this)
    }

    private fun add() {
        if (handle != null) return
        handle = SideDockHandle(launcher, this).also {
            it.isVisible = launcher.isInState(LauncherState.NORMAL)
            // The home screen also has a new height when the phone is turned
            it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> it.post(::placeHandle) }
            launcher.dragLayer.addView(it, BaseDragLayer.LayoutParams(SideDockHandle.widthOf(launcher), SideDockHandle.heightOf(launcher)).apply { ignoreInsets = true })
        }
        moveHandle(s.sideDockEdge.value, s.sideDockPlace.value)
        // So that the icons are there when the dock comes out for the first time
        launcher.lifecycleScope.launch { SideDockItem.loadAll(launcher) }
    }

    private fun remove() {
        handle?.let(launcher.dragLayer::removeView)
        handle = null
    }

    private fun placeHandle() {
        val handle = handle ?: return
        handle.translationY = SideDockHandle.findCenter(launcher, launcher.dragLayer.height) - handle.height / 2f
    }

    override fun moveHandle(edge: SideDockEdge, place: Float) {
        val handle = handle ?: return
        handle.edge = edge
        val params = handle.layoutParams as BaseDragLayer.LayoutParams
        val gravity = Gravity.TOP or if (edge == SideDockEdge.LEFT) Gravity.LEFT else Gravity.RIGHT
        val height = SideDockHandle.heightOf(launcher)
        if (params.gravity != gravity || params.height != height) {
            params.gravity = gravity
            params.height = height
            handle.requestLayout()
        }
        handle.translationY = place * launcher.dragLayer.height - height / 2f
    }

    override fun findPlace(y: Float): Float {
        val screen = IntArray(2).also(launcher.dragLayer::getLocationOnScreen)
        return (y - screen[1]) / launcher.dragLayer.height
    }

    override fun prepare(): SideDockPanel? {
        if (!launcher.isInState(LauncherState.NORMAL) || launcher.dragController.isDragging) return null
        AbstractFloatingView.closeAllOpenViews(launcher)
        return SideDockSheet(launcher).also { it.add() }.panel
    }

    /** For a gesture. This also works while the swipe from the edge is turned off. */
    fun open() {
        prepare()?.show()
    }

    // The strip is only on the pages of the home screen

    override fun onStateTransitionStart(toState: LauncherState) {
        if (toState != LauncherState.NORMAL) handle?.isVisible = false
    }

    override fun onStateTransitionComplete(finalState: LauncherState) {
        handle?.isVisible = finalState == LauncherState.NORMAL
    }

    companion object {
        fun createSettingsIntent(context: android.content.Context): Intent = SettingsActivity.createIntent(context, Route.DynamicPanel)
    }
}

/** Keeps the dock in front of the home screen until something closes it. */
private class SideDockSheet(private val launcher: HomeActivity) :
    AbstractFloatingView(launcher, null),
    SideDockPanel.Owner {

    val panel = SideDockPanel(launcher, SideDockLook(launcher, isOnWallpaper = true), this)

    init {
        layoutParams = BaseDragLayer.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { ignoreInsets = true }
        addView(panel, LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    fun add() {
        launcher.dragLayer.addView(this)
        mIsOpen = true
        launcher.sideDock.handle?.run { animate().alpha(0f).duration = SideDockHandle.FADE }
    }

    override fun open(item: SideDockItem, icon: View) {
        launcher.gestures.run(item.action, icon)
        close(true)
    }

    override fun openSettings() {
        launcher.startActivity(SideDock.createSettingsIntent(launcher))
        close(true)
    }

    override fun handleClose(animate: Boolean) {
        if (!mIsOpen) return
        mIsOpen = false
        if (animate) panel.hide() else onHidden()
    }

    override fun onBackInvoked() = panel.goBack()

    override fun onHidden() {
        mIsOpen = false
        launcher.dragLayer.removeView(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        mIsOpen = false
        launcher.sideDock.handle?.animate()?.alpha(1f)
    }

    override fun isOfType(type: Int) = type and TYPE_COMPOSE_VIEW != 0

    override fun onControllerInterceptTouchEvent(ev: MotionEvent) = false
}

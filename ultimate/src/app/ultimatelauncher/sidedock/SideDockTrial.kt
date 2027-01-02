package app.ultimatelauncher.sidedock

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.apps.tryInApp
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.util.SafeCloseable
import kotlinx.coroutines.launch

/** The strip and the dynamic panel in front of their own settings, where the user can try out each change. */
class SideDockTrial(private val activity: ComponentActivity) :
    SideDockHandle.Owner,
    SideDockPanel.Owner,
    SafeCloseable {

    private val s = UltimateSettings.get(activity)
    private val screen = activity.window.decorView as ViewGroup
    private val handle = SideDockHandle(activity, this)
    private var panel: SideDockPanel? = null

    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            panel?.goBack()
        }
    }

    private val turnListener = View.OnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
        // Moving the strip to the other side is also a change of the layout
        if (bottom - top != oldBottom - oldTop) screen.post(::placeHandle)
    }

    private val listeners = listOf(s.sideDockEdge, s.sideDockPlace, s.sideDockHandle, s.sideDockHandleLength, s.sideDockHandleTransparency)
        .map { it.onChange { placeHandle() } }

    init {
        screen.addView(handle)
        placeHandle()
        screen.addOnLayoutChangeListener(turnListener)
        activity.onBackPressedDispatcher.addCallback(activity, back)
        activity.lifecycleScope.launch { SideDockItem.loadAll(activity) }
    }

    override fun close() {
        listeners.forEach(SafeCloseable::close)
        screen.removeOnLayoutChangeListener(turnListener)
        back.remove()
        onHidden()
        screen.removeView(handle)
    }

    private fun placeHandle() = moveHandle(s.sideDockEdge.value, s.sideDockPlace.value)

    @SuppressLint("RtlHardcoded") // It's a side of the screen, not of a text
    override fun moveHandle(edge: SideDockEdge, place: Float) {
        handle.edge = edge
        val height = SideDockHandle.heightOf(activity)
        val gravity = Gravity.TOP or if (edge == SideDockEdge.LEFT) Gravity.LEFT else Gravity.RIGHT
        val old = handle.layoutParams as? FrameLayout.LayoutParams
        if (old?.height != height || old.gravity != gravity) handle.layoutParams = FrameLayout.LayoutParams(SideDockHandle.widthOf(activity), height, gravity)
        handle.translationY = place * screen.height - height / 2f
        handle.invalidate()
    }

    override fun findPlace(y: Float) = y / screen.height

    override fun prepare(): SideDockPanel {
        onHidden()
        val new = SideDockPanel(activity, SideDockLook(activity, isOnWallpaper = false), this)
        screen.addView(new, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        panel = new
        back.isEnabled = true
        handle.animate().alpha(0f).duration = SideDockHandle.FADE
        return new
    }

    override fun onHidden() {
        panel?.let(screen::removeView)
        panel = null
        back.isEnabled = false
        handle.animate().alpha(1f)
    }

    override fun open(item: SideDockItem, icon: View) {
        panel?.hide()
        activity.lifecycleScope.launch { item.action.tryInApp(activity) }
    }

    /** They are already there. */
    override fun openSettings() {
        panel?.hide()
    }
}

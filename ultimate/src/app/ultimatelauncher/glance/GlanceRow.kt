package app.ultimatelauncher.glance

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import app.ultimatelauncher.glance.view.GlanceView
import app.ultimatelauncher.home.launcher
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import com.android.launcher3.CheckLongPressHelper
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.views.OptionsPopupView

/** The first row of the home screen, which opens a menu while the user holds it. */
abstract class HomeRow(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val longPress = CheckLongPressHelper(this) { onHold() }

    abstract fun onHold(): Boolean

    /** It has buttons of its own, so it's watched from here whether they are held. */
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        longPress.onTouchEvent(event)
        return longPress.hasPerformedLongPress()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        longPress.onTouchEvent(event)
        return true
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        longPress.cancelLongPress()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        longPress.cancelLongPress()
    }

    protected fun showMenu(vararg options: OptionsPopupView.OptionItem) = showGlanceMenu(this, options.toList())
}

/** Shows a menu for something in the first row. */
fun showGlanceMenu(view: View, options: List<OptionsPopupView.OptionItem>): OptionsPopupView<*>? {
    val launcher = view.context.launcher
    val place = Rect()
    launcher.dragLayer.getDescendantRectRelativeToSelf(view, place)
    return OptionsPopupView.show<Launcher>(launcher, RectF(place), options, true)
}

fun createGlanceOption(context: Context, label: Int, icon: Int, onClick: () -> Unit) = OptionsPopupView.OptionItem(context, label, icon, StatsLogManager.LauncherEvent.IGNORE) {
    onClick()
    true
}

fun createGlanceSettingsOption(context: Context) = createGlanceOption(context, R.string.action_customize, R.drawable.ic_setting) {
    context.startActivity(SettingsActivity.createIntent(context, Route.AtAGlance))
}

/** At a Glance in the first row of the home screen. */
class GlanceRow @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : HomeRow(context, attrs) {
    private val glance = GlanceView(context)

    init {
        clipChildren = false
        // The text starts where widgets do
        val edges = InvariantDeviceProfile.INSTANCE.get(context).getDeviceProfile(context).widgetPadding
        val space = resources.getDimensionPixelSize(R.dimen.glance_edge)
        glance.setPadding(edges.left + space, 0, edges.right + space, 0)
        addView(glance, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun setNeedsHalo(needsHalo: Boolean) = glance.setNeedsHalo(needsHalo)

    /** For the settings, where it doesn't have a menu. */
    fun setIsPreview() {
        glance.isPreview = true
    }

    override fun onHold(): Boolean {
        if (glance.isPreview) return false
        showMenu(createGlanceSettingsOption(context))
        return true
    }
}

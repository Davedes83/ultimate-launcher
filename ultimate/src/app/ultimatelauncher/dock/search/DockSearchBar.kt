package app.ultimatelauncher.dock.search

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isEmpty
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.gestures.openSearch
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.home.launcherNullable
import app.ultimatelauncher.search.SearchRoute
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.DeviceProfile
import com.android.launcher3.R
import com.android.launcher3.logging.StatsLogManager.LauncherEvent
import com.android.launcher3.views.ActivityContext
import com.android.launcher3.views.OptionsPopupView
import kotlin.math.max
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The search bar in the dock. It has one or two parts, and each of them opens what the user chose.
 *
 * It's also used in previews and in the taskbar, where its parts can't be opened.
 */
class DockSearchBar(context: Context, attrs: AttributeSet? = null) : ViewGroup(context, attrs) {

    private val s = UltimateSettings.get(context)
    private val launcher: HomeActivity? = context.launcherNullable

    /** Also something in the taskbar and in the preview of the home screen, but not in the settings. */
    private val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.firstNotNullOfOrNull { it as? ActivityContext }
    private val gap = (GAP * resources.displayMetrics.density).toInt()
    private val build = Runnable { build() }

    /** The button for Google Lens comes as soon as it's known that the phone has it. */
    private var hadLens = false
    private var watching: Job? = null

    init {
        build()
        listOf(
            s.hasTwoSearchParts, s.firstSearchTarget, s.secondSearchTarget, s.showSearchNames, s.dockSearchStyle, s.dockSearchGlass.tone, s.dockSearchGlass.transparency,
            s.hotseatBG, s.dockStyle, s.dockGlass.tone, s.dockGlass.transparency, s.themedHotseatQsb,
            s.hotseatQsbCornerRadius, s.hotseatQsbAlpha, s.hotseatQsbStrokeWidth, s.strokeColorStyle,
        ).forEach { setting ->
            setting.onChange(this) {
                // Once is enough if several of them change together
                removeCallbacks(build)
                post(build)
            }
        }
        s.firstSearchShare.onChange(this) { requestLayout() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val hasLens = GoogleSearch.getInstance(context).hasLens
        watching = launcher?.lifecycleScope?.launch { hasLens.collect { if (it != hadLens) post(build) } }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        watching?.cancel()
    }

    private fun build() {
        hadLens = GoogleSearch.getInstance(context).hasLens.value
        children.forEach { (it as? SearchAppPart)?.release() }
        removeAllViews()
        val look = SearchBarLook(context)
        val isSplit = s.hasTwoSearchParts.value
        addPart(s.firstSearchTarget.value, look, isSplit) { s.firstSearchTarget.set(it) }
        if (isSplit) addPart(s.secondSearchTarget.value, look, isSplit) { s.secondSearchTarget.set(it) }
        contentDescription = null
    }

    private fun addPart(target: SearchTarget, look: SearchBarLook, isSplit: Boolean, save: (SearchTarget) -> Unit) {
        val widget = if (launcher != null && target is SearchTarget.Widget) SearchWidgetPart.create(context, target, save) else null
        val part = widget ?: SearchAppPart(context, target, look, hasName = isSplit && s.showSearchNames.value, open = { openFrom(it, target, isSplit) })
        part.setOnLongClickListener { showMenu(it) }
        addView(part)
        if ((target as? SearchTarget.Known)?.app?.usesLens == true) launcher?.lifecycleScope?.launch { GoogleSearch.getInstance(context).prepare() }
    }

    private fun openFrom(view: View, target: SearchTarget, isSplit: Boolean) {
        val launcher = launcher ?: return
        launcher.lifecycleScope.launch {
            if (!isSplit && s.matchHotseatQsbStyle.value) launcher.openSearch() else target.open(launcher, view)
        }
    }

    private fun showMenu(part: View): Boolean {
        val launcher = launcher ?: return false
        val area = Rect()
        launcher.dragLayer.getDescendantRectRelativeToSelf(part, area)
        val customize = OptionsPopupView.OptionItem(launcher, R.string.action_customize, R.drawable.ic_setting, LauncherEvent.IGNORE) {
            launcher.startActivity(SettingsActivity.createIntent(launcher, Route.Search(SearchRoute.DOCK_SEARCH)))
            true
        }
        OptionsPopupView.show<HomeActivity>(launcher, RectF(area), listOf(customize), true)
        return true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val fullWidth = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val width = fullWidth - getSpaceBesideIcons(fullWidth)
        setMeasuredDimension(width, height)
        val partHeight = MeasureSpec.makeMeasureSpec(max(0, height - paddingTop - paddingBottom), MeasureSpec.EXACTLY)
        val first = getFirstWidth(width)
        children.forEachIndexed { index, part ->
            val partWidth = if (index == 0) first else width - gap - first
            part.measure(MeasureSpec.makeMeasureSpec(max(0, partWidth), MeasureSpec.EXACTLY), partHeight)
        }
    }

    private fun getFirstWidth(width: Int) = if (childCount < 2) width else (width - gap) * s.firstSearchShare.value / 100

    /** On a phone, the search bar starts and ends where the icons above it do. */
    private fun getSpaceBesideIcons(width: Int): Int {
        val profile = activity?.deviceProfile ?: return 0
        if (!profile.deviceProperties.isPhone) return 0
        val cell = DeviceProfile.calculateCellWidth(width, profile.cellLayoutBorderSpacePx.x, profile.numShownHotseatIcons)
        return max(0, cell - (profile.iconSizePx * VISIBLE_ICON).toInt())
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        if (isEmpty()) return
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        var start = 0
        children.forEach { part ->
            val left = if (isRtl) width - start - part.measuredWidth else start
            part.layout(left, paddingTop, left + part.measuredWidth, paddingTop + part.measuredHeight)
            start += part.measuredWidth + gap
        }
    }

    private companion object {
        /** Between the two parts, in dp. */
        const val GAP = 12

        /** Icons have an empty edge. */
        const val VISIBLE_ICON = 0.92f
    }
}

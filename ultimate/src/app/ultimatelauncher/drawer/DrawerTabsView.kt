package app.ultimatelauncher.drawer

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import kotlin.math.roundToInt

/** A group of apps that has its own tab in the app drawer. The [key] of all apps is `null`. */
data class DrawerTab(val key: String?, val title: CharSequence)

/** The row of tabs at the bottom of the app drawer. */
class DrawerTabsView(context: Context) : HorizontalScrollView(context) {

    var onSelect: (DrawerTab) -> Unit = {}

    var tabs: List<DrawerTab> = emptyList()
        private set
    var selected: DrawerTab? = null
        private set

    private val row = LinearLayout(context)
    private val textColor = findDrawerTextColor(context) ?: Themes.getAttrColor(context, android.R.attr.textColorPrimary)
    private val accentColor = LauncherColors.button(context)

    init {
        isHorizontalScrollBarEnabled = false
        isFillViewport = true
        clipToPadding = false
        setPadding(dp(12), 0, dp(12), 0)
        row.gravity = Gravity.CENTER
        addView(row, LayoutParams(WRAP_CONTENT, LayoutParams.MATCH_PARENT))
    }

    fun setTabs(newTabs: List<DrawerTab>, newSelected: DrawerTab?) {
        if (newTabs != tabs) {
            tabs = newTabs
            row.removeAllViews()
            newTabs.forEach { row.addView(createTab(it)) }
            selected = null
        }
        if (newSelected == selected) return
        selected = newSelected
        row.children.forEachIndexed { i, view ->
            val isSelected = tabs[i] == newSelected
            view.isSelected = isSelected
            (view as TextView).setTextColor(
                when {
                    !isSelected -> textColor
                    ColorUtils.calculateLuminance(accentColor) > 0.4 -> 0xFF000000.toInt()
                    else -> 0xFFFFFFFF.toInt()
                },
            )
            if (isSelected) scrollToTab(i)
        }
    }

    private fun scrollToTab(index: Int) = post {
        val tab = row.getChildAt(index) ?: return@post
        smoothScrollTo(tab.left - (width - tab.width) / 2, 0)
    }

    private fun createTab(tab: DrawerTab) = object : TextView(context) {
        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = "android.widget.TabWidget"
        }
    }.apply {
        text = tab.title
        gravity = Gravity.CENTER
        maxLines = 1
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setPadding(dp(16), 0, dp(16), 0)
        minWidth = dp(48)
        Fonts.apply(this, TextRole.BUTTON)
        background = createBackground()
        layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, dp(36)).apply { setMargins(dp(3), 0, dp(3), 0) }
        setOnClickListener { onSelect(tab) }
    }

    private fun createBackground(): RippleDrawable {
        val colors = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
            intArrayOf(accentColor, ColorUtils.setAlphaComponent(textColor, 24)),
        )
        val shape = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            color = colors
        }
        return RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(textColor, 40)), shape, null)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}

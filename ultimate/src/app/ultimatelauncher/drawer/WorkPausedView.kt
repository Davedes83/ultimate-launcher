package app.ultimatelauncher.drawer

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.colors.LauncherColors
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole
import com.android.launcher3.R
import kotlin.math.max
import kotlin.math.roundToInt

/** Shown in the drawer instead of the work apps while they are paused. The button calls [onResume]. */
@SuppressLint("ViewConstructor")
class WorkPausedView(context: Context, private val onResume: Runnable) : LinearLayout(context) {
    private val accent = LauncherColors.button(context)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setPadding(dp(24), dp(16), dp(24), dp(24))
        val color = findDrawerTextColor(context) ?: LauncherColors.text(context)
        addView(createSymbol(color), LayoutParams(dp(72), dp(72)))
        addText(R.string.work_apps_paused_title, TextRole.HEADING, 20f, color, dp(16))
        addText(R.string.work_apps_paused_body, TextRole.BODY_MEDIUM, 14f, ColorUtils.setAlphaComponent(color, 200), dp(6))
        addView(createButton(), LayoutParams(WRAP_CONTENT, WRAP_CONTENT).also { it.topMargin = dp(20) })
    }

    private fun createSymbol(color: Int) = ImageView(context).apply {
        setImageResource(R.drawable.ic_corp)
        imageTintList = ColorStateList.valueOf(color)
        setPadding(dp(20), dp(20), dp(20), dp(20))
        background = createShape(ColorUtils.setAlphaComponent(accent, 70), dp(26))
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun addText(text: Int, role: TextRole, size: Float, color: Int, space: Int) = addView(
        TextView(context).apply {
            setText(text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            setTextColor(color)
            gravity = Gravity.CENTER
            maxWidth = dp(340)
            Fonts.apply(this, role)
        },
        LayoutParams(WRAP_CONTENT, WRAP_CONTENT).also { it.topMargin = space },
    )

    private fun createButton() = object : TextView(context) {
        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = Button::class.java.name
        }
    }.apply {
        setText(R.string.work_apps_enable_btn_text)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(LauncherColors.textOnButton(context))
        gravity = Gravity.CENTER
        minHeight = dp(48)
        setPadding(dp(28), dp(10), dp(28), dp(10))
        Fonts.apply(this, TextRole.BUTTON)
        background = RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(currentTextColor, 50)), createShape(accent, dp(24)), null)
        setOnClickListener { onResume.run() }
    }

    private fun createShape(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    /** In the middle of the free space. If that's too small, for example sideways, it scrolls. */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.UNSPECIFIED)
        val height = max(measuredHeight, MeasureSpec.getSize(heightMeasureSpec))
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}

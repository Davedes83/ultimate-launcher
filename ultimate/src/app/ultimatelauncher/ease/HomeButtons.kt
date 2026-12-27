package app.ultimatelauncher.ease

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewTreeObserver
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.graphics.ColorUtils
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.roundToInt

/** Round buttons to the left and right of the page dots, for what otherwise needs a swipe. */
@SuppressLint("ViewConstructor")
class HomeButtons private constructor(private val launcher: HomeActivity, private val dots: View) :
    LinearLayout(ContextThemeWrapper(launcher, R.style.HomeScreenElementTheme)),
    ViewTreeObserver.OnPreDrawListener {

    private val size = getSize(launcher)
    private val color = Themes.getAttrColor(context, R.attr.workspaceTextColor)

    init {
        gravity = Gravity.CENTER_VERTICAL
        val (search, others) = HomeAccess.getActions(launcher).partition { it == SimpleAction.SEARCH_APPS }
        search.forEach(::addButton)
        addView(View(context), LayoutParams(0, 1, 1f))
        others.reversed().forEach(::addButton)
    }

    private fun addButton(action: SimpleAction) {
        val button = ImageButton(context).apply {
            setImageResource(action.icon)
            imageTintList = ColorStateList.valueOf(this@HomeButtons.color)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val padding = size * 13 / 48
            setPadding(padding, padding, padding, padding)
            background = createBackground()
            contentDescription = action.getLabel(context)
            setOnClickListener { launcher.gestures.run(action) }
        }
        addView(button, LayoutParams(size, size))
    }

    /** The circle is a bit smaller than what can be touched. */
    private fun createBackground(): RippleDrawable {
        val isBright = ColorUtils.calculateLuminance(color) > 0.5
        val fill = if (SolidBackgrounds.isOn(launcher)) (if (isBright) DARK else Color.WHITE) else ColorUtils.setAlphaComponent(color, FILL_ALPHA)
        fun circle(color: Int) = InsetDrawable(
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
            },
            size / 12,
        )
        return RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 60)), circle(fill), circle(Color.WHITE))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(this)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(this)
        super.onDetachedFromWindow()
    }

    /** They come and go together with the dots, for example when the app drawer opens. */
    override fun onPreDraw(): Boolean {
        alpha = dots.alpha
        translationY = dots.translationY
        val wanted = if (dots.alpha > 0.01f) VISIBLE else INVISIBLE
        if (visibility != wanted) visibility = wanted
        val lp = layoutParams as MarginLayoutParams
        val bottom = (dots.layoutParams as MarginLayoutParams).bottomMargin
        val side = launcher.deviceProfile.workspacePadding.left + (SIDE_DP * resources.displayMetrics.density).roundToInt()
        if (lp.bottomMargin != bottom || lp.leftMargin != side) {
            lp.bottomMargin = bottom
            lp.leftMargin = side
            lp.rightMargin = side
            layoutParams = lp
        }
        return true
    }

    companion object {
        private const val SIZE_DP = 48
        private const val SIDE_DP = 8
        private const val FILL_ALPHA = 38
        private const val DARK = 0xFF1C1D20.toInt()

        private fun getSize(context: Context) = (SIZE_DP * context.resources.displayMetrics.density).roundToInt()

        /** The space between the icons and the dock, which is usually only as high as the [dots] need it. */
        @JvmStatic
        fun findHeight(context: Context, dots: Int) = if (UltimateSettings.get(context).homeButtons.value) maxOf(dots, getSize(context)) else dots

        fun start(launcher: HomeActivity) {
            if (!UltimateSettings.get(launcher).homeButtons.value) return
            val dragLayer = launcher.dragLayer
            val dots = launcher.findViewById<View>(R.id.page_indicator) ?: return
            val lp = BaseDragLayer.LayoutParams(MATCH_PARENT, getSize(launcher)).apply {
                ignoreInsets = true
                gravity = Gravity.BOTTOM
            }
            dragLayer.addView(HomeButtons(launcher, dots), dragLayer.indexOfChild(dots) + 1, lp)
        }
    }
}

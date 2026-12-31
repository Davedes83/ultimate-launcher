package app.ultimatelauncher.dock.search

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.home.launcherNullable
import com.android.launcher3.R
import com.android.launcher3.util.Executors.MAIN_EXECUTOR
import com.android.launcher3.util.Executors.MODEL_EXECUTOR
import kotlinx.coroutines.launch

/** A part of the search bar with the logo of what it opens. */
@SuppressLint("ViewConstructor")
class SearchAppPart(
    context: Context,
    private val target: SearchTarget,
    private val look: SearchBarLook,
    private val hasName: Boolean,
    open: (View) -> Unit,
) : LinearLayout(context) {

    private val density = resources.displayMetrics.density
    private val logo = ImageView(context)
    private val name = TextView(context)
    private val buttons: List<View>

    init {
        gravity = Gravity.CENTER_VERTICAL
        val fullName = target.getName(context)
        contentDescription = if (hasName) fullName else context.getString(R.string.label_search)
        setOnClickListener(open)

        logo.scaleType = ImageView.ScaleType.FIT_CENTER
        addView(logo, LayoutParams(dp(LOGO), dp(LOGO)).apply { marginStart = dp(LOGO_SPACE) })
        loadLogo()

        name.text = fullName
        name.setTextColor(look.textColor)
        name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)
        name.maxLines = 1
        name.ellipsize = TextUtils.TruncateAt.END
        Fonts.apply(name, TextRole.BODY_MEDIUM)
        addView(name, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) })

        val app = (target as? SearchTarget.Known)?.app
        buttons = listOfNotNull(
            app?.findVoiceIntent(context)?.let { createButton(look.loadVoiceIcon(app), R.string.label_voice_search) { view -> context.launcherNullable?.startActivitySafely(view, it, null) } },
            app?.takeIf { it.hasLens(context) }?.let { createButton(look.loadLensIcon(), R.string.label_lens) { button -> openLens(it, button) } },
        )
        buttons.forEach { addView(it, LayoutParams(dp(BUTTON), dp(BUTTON))) }
        if (buttons.isNotEmpty()) (buttons.last().layoutParams as LayoutParams).marginEnd = dp(6)
    }

    private fun dp(size: Int) = (size * density).toInt()

    private fun loadLogo() {
        (target as? SearchTarget.Known)?.let { look.loadLogo(it.app) }?.let {
            logo.setImageDrawable(it)
            return
        }
        MODEL_EXECUTOR.execute {
            val icon = SearchBarLook.loadAppIcon(context, target)
            MAIN_EXECUTOR.execute {
                // The icons of apps have a shape around them, so they need more space than a logo
                logo.layoutParams = (logo.layoutParams as LayoutParams).apply {
                    width = dp(APP_ICON)
                    height = dp(APP_ICON)
                    marginStart = dp(LOGO_SPACE - 4)
                }
                logo.setImageDrawable(icon)
            }
        }
    }

    private fun createButton(icon: Drawable, label: Int, onClick: (View) -> Unit) = ImageView(context).apply {
        setImageDrawable(icon)
        contentDescription = context.getString(label)
        scaleType = ImageView.ScaleType.FIT_CENTER
        val space = dp(12)
        setPadding(space, space, space, space)
        val value = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, value, true)
        setBackgroundResource(value.resourceId)
        setOnClickListener(onClick)
    }

    private fun openLens(app: SearchApp, button: View) {
        val launcher = context.launcherNullable ?: return
        launcher.lifecycleScope.launch { app.openLens(launcher, button) }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (h == oldh && background != null) return
        release()
        background = look.createBackground(this, h)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // What doesn't fit is left out: first the last buttons and then the name
        val space = MeasureSpec.getSize(widthMeasureSpec) - dp(LOGO_SPACE + LOGO + 6)
        val shown = (space / dp(BUTTON)).coerceIn(0, buttons.size)
        buttons.forEachIndexed { index, button -> button.isVisible = index < shown }
        // A logo with buttons next to it says enough
        val showsName = hasName && buttons.isEmpty() && space >= dp(44)
        name.visibility = if (showsName) View.VISIBLE else View.INVISIBLE
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** Call this when it isn't used any more. */
    fun release() = look.release(background)

    private companion object {
        // Sizes in dp
        const val LOGO = 24
        const val APP_ICON = 32
        const val LOGO_SPACE = 16
        const val BUTTON = 48
    }
}

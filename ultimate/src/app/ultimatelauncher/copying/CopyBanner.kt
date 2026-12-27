package app.ultimatelauncher.copying

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.android.launcher3.R
import com.android.launcher3.util.DisplayController

/** Shows how far the copy is, above the launcher that is copied, with a button to stop it. */
@SuppressLint("ViewConstructor")
internal class CopyBanner(context: Context, launcher: String, onStop: () -> Unit) : LinearLayout(context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val amounts = createText(13f).apply {
        text = context.getString(R.string.copy_screen_wait)
        alpha = 0.8f
    }

    init {
        gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable().apply {
            setColor(BACKGROUND)
            cornerRadius = 28f.dp
        }
        elevation = 6f.dp
        setPadding(18.dp, 10.dp, 8.dp, 10.dp)

        val spinner = ProgressBar(context).apply { indeterminateTintList = ColorStateList.valueOf(Color.WHITE) }
        addView(spinner, LayoutParams(24.dp, 24.dp))
        val texts = LinearLayout(context).apply {
            orientation = VERTICAL
            val title = createText(15f).apply {
                text = context.getString(R.string.copy_screen_running, launcher)
                typeface = Typeface.create(typeface, Typeface.BOLD)
            }
            addView(title)
            addView(amounts)
        }
        addView(texts, LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = 16.dp })
        val stop = createText(15f).apply {
            text = context.getString(R.string.copy_screen_stop)
            typeface = Typeface.create(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = 48.dp
            setPadding(18.dp, 0, 18.dp, 0)
            val shape = GradientDrawable().apply {
                setColor(BUTTON)
                cornerRadius = 24f.dp
            }
            background = RippleDrawable(ColorStateList.valueOf(RIPPLE), shape, null)
            setOnClickListener { onStop() }
        }
        addView(stop, LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = 12.dp })
    }

    private fun createText(size: Float) = TextView(context).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
    }

    private val Float.dp get() = this * resources.displayMetrics.density
    private val Int.dp get() = toFloat().dp.toInt()

    fun show() {
        val params = WindowManager.LayoutParams(
            MATCH_PARENT,
            WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT,
        )
        params.title = context.getString(R.string.copy_screen_label)
        params.gravity = Gravity.TOP
        params.width = DisplayController.INSTANCE.get(context).info.currentSize.x - 24.dp
        try {
            windows.addView(this, params)
        } catch (e: WindowManager.BadTokenException) {
            Log.w("CopyBanner", "Can't show the progress", e)
        }
    }

    fun remove() {
        if (isAttachedToWindow) windows.removeViewImmediate(this as View)
    }

    fun update(progress: CopyProgress) {
        amounts.text = listOf(
            R.plurals.backup_pages to progress.pages,
            R.plurals.backup_apps to progress.apps,
            R.plurals.backup_folders to progress.folders,
            R.plurals.backup_widgets to progress.widgets,
        ).filter { (_, count) -> count > 0 }.joinToString(" • ") { (text, count) -> resources.getQuantityString(text, count, count) }
    }

    private companion object {
        val BACKGROUND = 0xF21C1D21.toInt()
        const val BUTTON = 0x33FFFFFF
        const val RIPPLE = 0x55FFFFFF
    }
}

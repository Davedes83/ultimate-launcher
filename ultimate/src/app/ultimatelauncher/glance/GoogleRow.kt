package app.ultimatelauncher.glance

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.descendants
import app.ultimatelauncher.dock.search.GoogleSearch
import app.ultimatelauncher.fonts.Fonts
import app.ultimatelauncher.fonts.TextRole
import app.ultimatelauncher.glance.cards.GoogleCards
import app.ultimatelauncher.glance.cards.WidgetSlot
import app.ultimatelauncher.glance.view.GlanceText
import app.ultimatelauncher.glance.view.HomeShadow
import app.ultimatelauncher.home.launcher
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** Google's At a Glance widget in the first row of the home screen, in the colors and the font of the launcher. */
class GoogleRow @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : HomeRow(context, attrs) {
    private val slot = getSlot(context)
    private val shadow = HomeShadow(context)
    private val textFilter = PorterDuffColorFilter(shadow.textColor, PorterDuff.Mode.SRC_IN)
    private var widget: AppWidgetHostView? = null

    init {
        val info = GoogleCards.findWidget(context)
        val widgetId = info?.let(slot::add)
        if (widgetId != null) showWidget(slot.host.createView(context, widgetId, info)) else askForIt()
    }

    @SuppressLint("WrongConstant")
    private fun showWidget(new: AppWidgetHostView) {
        removeAllViews()
        widget = new
        addView(new)
        // It gets other views with each news
        new.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> restyle(new) }
        if (windowVisibility == View.VISIBLE) slot.host.startUpdates(this)
    }

    /** Android has to allow it first. */
    private fun askForIt() {
        val text = GlanceText(context, shadow, TEXT_SP, TextRole.HEADING)
        text.setText(R.string.smartspace_requires_setup)
        text.gravity = Gravity.CENTER
        text.setOnClickListener {
            val info = GoogleCards.findWidget(context) ?: return@setOnClickListener
            MainScope().launch { slot.askToAdd(context.launcher, info)?.let { showWidget(slot.host.createView(context, it, info)) } }
        }
        addView(text)
    }

    private fun restyle(widget: View) {
        val layers = shadow.getLayers(false)
        val views = (widget as AppWidgetHostView).descendants
        views.filterIsInstance<TextView>().forEach { text ->
            if (text.currentTextColor != shadow.textColor) text.setTextColor(shadow.textColor)
            layers.firstOrNull()?.let { text.setShadowLayer(it.radius, 0f, 0f, it.color) } ?: text.setShadowLayer(0f, 0f, 0f, 0)
            Fonts.apply(text, TextRole.HEADING)
        }
        views.filterIsInstance<ImageView>().forEach { picture ->
            when {
                picture.isBackgroundOf(widget) -> picture.visibility = View.INVISIBLE

                // Only the weather has colors
                picture.colorFilter !== textFilter && picture.drawable?.isGray() == true -> picture.colorFilter = textFilter
            }
        }
    }

    /** It lies under everything else. */
    private fun ImageView.isBackgroundOf(widget: View) = width > widget.width * MOST && (parent as ViewGroup).let { it.childCount > 1 && it.getChildAt(0) === this }

    private fun Drawable.isGray(): Boolean {
        if (intrinsicWidth <= 0 || intrinsicHeight <= 0) return false
        val pixels = IntArray(SAMPLE * SAMPLE)
        toBitmap(SAMPLE, SAMPLE, Bitmap.Config.ARGB_8888).getPixels(pixels, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE)
        return pixels.none { color ->
            val parts = listOf(Color.red(color), Color.green(color), Color.blue(color))
            Color.alpha(color) > 100 && parts.max() - parts.min() > MAX_DIFFERENCE
        }
    }

    /** Widgets don't get news while nobody sees them. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE && widget != null) slot.host.startUpdates(this) else slot.host.stopUpdates(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        slot.host.stopUpdates(this)
    }

    override fun onHold(): Boolean {
        val settings = Intent(SETTINGS).setPackage(GoogleSearch.PACKAGE)
        val google = if (context.packageManager.resolveActivity(settings, 0) == null) {
            null
        } else {
            createGlanceOption(context, R.string.glance_google_settings, R.drawable.ic_setting) { GlanceTap.open(settings).run(context) }
        }
        showGlanceMenu(this, listOfNotNull(createGlanceSettingsOption(context), google))
        return true
    }

    private companion object {
        const val HOST_ID = 1027
        const val SETTINGS = "com.google.android.apps.gsa.smartspace.SETTINGS"
        const val TEXT_SP = 18f
        const val MOST = 0.8f

        /** Pictures are looked at in this size, and gray has parts that are this close to each other. */
        const val SAMPLE = 16
        const val MAX_DIFFERENCE = 24

        @SuppressLint("StaticFieldLeak") // It's the context of the app
        private var slot: WidgetSlot? = null

        fun getSlot(context: Context) = slot ?: WidgetSlot(context.applicationContext, HOST_ID, LauncherPrefs.getPrefs(context), "smart_space_widget_id").also { slot = it }
    }
}

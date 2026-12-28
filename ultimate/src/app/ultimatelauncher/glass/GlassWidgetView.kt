package app.ultimatelauncher.glass

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.View
import app.ultimatelauncher.widgets.ReadableTexts
import app.ultimatelauncher.widgets.WidgetCorners

/** A widget that isn't on the home screen itself, but in something else there. It gets the same glass. */
@SuppressLint("ViewConstructor")
class GlassWidgetView(context: Context) : AppWidgetHostView(WidgetGlass.createContext(context)) {

    private var glass: WidgetGlass? = null
    private var corners: WidgetCorners? = null
    private var texts: ReadableTexts? = null

    override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(appWidgetId, info)
        if (glass != null || texts != null) return
        glass = WidgetGlass.create(this, info)
        clipToOutline = glass != null
        corners = WidgetCorners.create(this)
        texts = ReadableTexts.create(this, info, glass)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        glass?.onLayout()
        corners?.apply()
        texts?.onContentChanged()
    }

    /** The pages of a stack move like this. */
    override fun setTranslationX(translationX: Float) {
        if (translationX == this.translationX) return
        super.setTranslationX(translationX)
        glass?.onRelease()
    }

    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        glass?.onContentChanged()
        corners?.onContentChanged()
        texts?.onContentChanged()
    }
}

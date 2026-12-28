package app.ultimatelauncher.widgets

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import app.lawnchair.smartspace.SmartspaceAppWidgetProvider
import app.lawnchair.widget.notifications.NotificationsWidgetProvider
import app.lawnchair.widget.stack.WidgetStackProvider
import app.ultimatelauncher.apps.CustomWidget
import app.ultimatelauncher.apps.ItemHost
import app.ultimatelauncher.suggestions.view.SuggestedAppsWidget
import app.ultimatelauncher.widgets.stack.WidgetStackView
import com.android.launcher3.R
import com.android.launcher3.util.Themes
import com.android.launcher3.widget.LauncherAppWidgetHostView

/**
 * A widget on the home screen. The launcher's own widgets are normal views in it, which can do more than the pictures
 * that Android lets other apps send.
 */
open class HomeWidgetView @JvmOverloads constructor(context: Context, private var isPreview: Boolean = false) :
    LauncherAppWidgetHostView(context),
    CustomWidget {
    private var own: ViewGroup? = null
    private var ownInfo: AppWidgetProviderInfo? = null

    override val content: View? get() = own

    override fun setAppWidget(id: Int, info: AppWidgetProviderInfo) {
        // The same view can be used again, after it was made in the background
        if (own == null || ownInfo?.provider != info.provider) showOwn(info)
        super.setAppWidget(id, info)
        connectStack()
    }

    /** The view that was dragged out of the list of widgets becomes the real one. */
    fun disablePreviewMode() {
        isPreview = false
        showOwn(appWidgetInfo)
        connectStack()
    }

    private fun connectStack() {
        if (!isPreview) (own as? WidgetStackView)?.setStackId(appWidgetId)
    }

    private fun showOwn(info: AppWidgetProviderInfo) {
        ownInfo = info
        val view = inflateOwn(context, info, isPreview)
        own = view ?: return
        view.setOnLongClickListener(this)
        // Icons may be a bit larger than their cell, like those that are right on the page
        if (view is ItemHost) {
            clipToOutline = false
            clipChildren = false
            clipToPadding = false
        }
        removeAllViews()
        addView(view, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    /** Without a background, round corners would only cut off a bit of the contents. */
    override fun canHaveRoundCorners() = ownInfo?.provider !in WITHOUT_BACKGROUND

    override fun updateAppWidget(views: RemoteViews?) {
        if (own == null) super.updateAppWidget(views)
    }

    override fun getDefaultView(): View = if (own == null) super.getDefaultView() else View(context)

    override fun getErrorView(): View = if (own == null) super.getErrorView() else View(context)

    companion object {
        private val LAYOUTS = mapOf(
            SmartspaceAppWidgetProvider.componentName to R.layout.glance_widget,
            WidgetStackProvider.componentName to R.layout.widget_stack,
            NotificationsWidgetProvider.componentName to R.layout.notifications_widget,
            SuggestedAppsWidget.componentName to R.layout.suggested_apps_widget,
        )
        private val WITHOUT_BACKGROUND = setOf(SmartspaceAppWidgetProvider.componentName, SuggestedAppsWidget.componentName)

        /** One of the launcher's own widgets, or null if [info] is from another app. */
        @JvmStatic
        fun inflateOwn(context: Context, info: AppWidgetProviderInfo, isPreview: Boolean): ViewGroup? = LAYOUTS[info.provider]?.let { layout ->
            LayoutInflater.from(if (isPreview) Themes.createWidgetPreviewContext(context) else context).inflate(layout, null) as ViewGroup
        }
    }
}

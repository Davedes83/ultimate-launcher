package app.ultimatelauncher.suggestions.view

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import com.android.launcher3.BuildConfig

/** The widget that a user adds to the home screen. The launcher shows a [SuggestedAppsView] for it. Its name is in the user's layout. */
class SuggestedAppsWidget : AppWidgetProvider() {
    companion object {
        @JvmField
        val componentName = ComponentName(BuildConfig.APPLICATION_ID, SuggestedAppsWidget::class.java.name)
    }
}

/** Android opens this for the settings of the widget. */
class SuggestedAppsWidgetSettings : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget))
        startActivity(SettingsActivity.createIntent(this, Route.Suggestions))
        finish()
    }
}

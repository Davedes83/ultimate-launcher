package app.ultimatelauncher.glance

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity

/** Android opens this for the settings of the widget. */
class GlanceWidgetSettings : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widget = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widget))
        startActivity(SettingsActivity.createIntent(this, Route.AtAGlanceWidget))
        finish()
    }
}

package app.ultimatelauncher.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.util.Log
import app.ultimatelauncher.glass.GlassWidgetView
import app.ultimatelauncher.util.ResultActivity
import com.android.launcher3.Utilities
import com.android.launcher3.util.ComponentKey
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred

/**
 * Hosts widgets that aren't placed on the home screen themselves, such as the ones in a stack.
 *
 * They can't use the main widget host, because the launcher removes widgets from it that aren't on
 * the home screen.
 *
 * @param hostId also used as the request code for the settings screens of widgets.
 */
class ExtraWidgetHost(private val context: Context, private val hostId: Int, private val hasGlass: Boolean = false) {

    private val widgetManager = AppWidgetManager.getInstance(context)
    private val host = object : AppWidgetHost(context, hostId) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView = if (hasGlass) GlassWidgetView(context) else super.onCreateView(context, appWidgetId, appWidget)

        fun forgetViews() = clearViews()
    }

    /** The screens that show the widgets, by the number of the widget. Android keeps the last view of each one. */
    private val screens = ConcurrentHashMap<Int, WeakReference<Context>>()
    private val listeningOwners = mutableSetOf<Any>()
    private var pendingConfiguration: CompletableDeferred<Boolean>? = null

    init {
        synchronized(hosts) { hosts += this }
    }

    /** Does nothing if another screen already shows some of them. */
    private fun forgetViews(activity: Activity) {
        val shown = screens.values.mapNotNull { it.get() }
        if (activity !in shown || shown.any { it !== activity }) return
        screens.clear()
        host.forgetViews()
    }

    fun findProvider(key: ComponentKey): AppWidgetProviderInfo? = widgetManager
        .getInstalledProvidersForProfile(key.user)
        .firstOrNull { it.provider == key.componentName }

    fun getInfo(widgetId: Int): AppWidgetProviderInfo? = widgetManager.getAppWidgetInfo(widgetId)

    /**
     * Adds a widget and returns its id. This can show Android's question to allow widgets, and the
     * settings screen of the widget. Returns `null` if either was cancelled.
     *
     * The [activity] has to pass its results to [onActivityResult].
     */
    suspend fun addWidget(activity: Activity, info: AppWidgetProviderInfo): Int? {
        val widgetId = host.allocateAppWidgetId()
        var isAdded = false
        try {
            isAdded = bind(activity, widgetId, info) && configure(activity, widgetId, info)
        } finally {
            if (!isAdded) host.deleteAppWidgetId(widgetId)
        }
        return widgetId.takeIf { isAdded }
    }

    /** Adds a widget without asking the user anything. Returns `null` if Android would have to ask. */
    fun addSilently(info: AppWidgetProviderInfo, options: Bundle? = null): Int? {
        val widgetId = host.allocateAppWidgetId()
        if (widgetManager.bindAppWidgetIdIfAllowed(widgetId, info.profile, info.provider, options)) return widgetId
        host.deleteAppWidgetId(widgetId)
        return null
    }

    /** Shows Android's question to allow widgets, but not the settings screen of the widget. Returns `null` if it was cancelled. */
    suspend fun askToAdd(activity: Activity, info: AppWidgetProviderInfo, options: Bundle? = null): Int? {
        val widgetId = host.allocateAppWidgetId()
        if (bind(activity, widgetId, info, options)) return widgetId
        host.deleteAppWidgetId(widgetId)
        return null
    }

    fun deleteWidget(widgetId: Int) {
        screens -= widgetId
        host.deleteAppWidgetId(widgetId)
    }

    fun createView(activity: Context, widgetId: Int, info: AppWidgetProviderInfo): AppWidgetHostView = host
        .createView(activity, widgetId, info)
        .also {
            // Android adds some space around widgets, which isn't needed here
            it.setPadding(0, 0, 0, 0)
            screens[widgetId] = WeakReference(activity.findActivity() ?: context)
        }

    /** Widgets get updates while there is at least one [owner], so that hidden ones don't use battery. */
    fun startUpdates(owner: Any) {
        if (!listeningOwners.add(owner) || listeningOwners.size > 1) return
        try {
            host.startListening()
        } catch (e: RuntimeException) {
            // The launcher's own host has the same problem if the widgets contain too much data
            Log.w(TAG, "Widgets of host $hostId can't be updated", e)
        }
    }

    fun stopUpdates(owner: Any) {
        if (!listeningOwners.remove(owner) || listeningOwners.isNotEmpty()) return
        host.stopListening()
    }

    fun onActivityResult(requestCode: Int, resultCode: Int) {
        if (requestCode != hostId) return
        pendingConfiguration?.complete(resultCode == Activity.RESULT_OK)
        pendingConfiguration = null
    }

    /** Lets the [widgetId] show the widget [info], which can show Android's question to allow widgets. */
    suspend fun bind(activity: Activity, widgetId: Int, info: AppWidgetProviderInfo, options: Bundle? = null): Boolean {
        if (widgetManager.bindAppWidgetIdIfAllowed(widgetId, info.profile, info.provider, options)) return true
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options)
        return ResultActivity.open(activity, intent).resultCode == Activity.RESULT_OK
    }

    private suspend fun configure(activity: Activity, widgetId: Int, info: AppWidgetProviderInfo): Boolean {
        if (!info.needsSettings()) return true
        val result = CompletableDeferred<Boolean>()
        pendingConfiguration?.complete(false)
        pendingConfiguration = result
        try {
            host.startAppWidgetConfigureActivityForResult(activity, widgetId, 0, hostId, null)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No settings screen for ${info.provider}", e)
            return false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open the settings screen for ${info.provider}", e)
            return false
        }
        return result.await()
    }

    companion object {
        private const val TAG = "ExtraWidgetHost"
        private val hosts = Collections.newSetFromMap(WeakHashMap<ExtraWidgetHost, Boolean>())
        private const val OPTIONAL_SETTINGS = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE

        /** The [activity] is gone, so no host may hold on to its widgets. */
        fun forgetViews(activity: Activity) = synchronized(hosts) { hosts.toList() }.forEach { it.forgetViews(activity) }

        private fun Context.findActivity(): Context? = generateSequence(this) { (it as? ContextWrapper)?.baseContext }.firstOrNull { it is Activity }

        /** Whether the user has to set the widget up before it can be shown. */
        fun AppWidgetProviderInfo.needsSettings(): Boolean {
            if (configure == null) return false
            return !Utilities.ATLEAST_S || widgetFeatures and OPTIONAL_SETTINGS != OPTIONAL_SETTINGS
        }
    }
}

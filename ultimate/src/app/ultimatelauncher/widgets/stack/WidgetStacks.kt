package app.ultimatelauncher.widgets.stack

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.core.content.edit
import app.ultimatelauncher.backup.SavedStack
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.util.LenientJson
import app.ultimatelauncher.widgets.ExtraWidgetHost
import com.android.launcher3.LauncherPrefs
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

enum class StackRotation(@StringRes val labelResId: Int) {
    OFF(R.string.widget_stack_rotation_off),
    ON_RETURN(R.string.widget_stack_rotation_on_return),
    TIMER(R.string.widget_stack_rotation_timer),
}

/** What is in one stack. */
@Serializable
data class StackContents(
    val widgetIds: List<Int> = emptyList(),
    val rotation: StackRotation = StackRotation.OFF,
    /** Widgets of a restored backup that Android didn't let the launcher add yet, see [ComponentKey]. */
    val missing: List<String> = emptyList(),
)

/** Remembers which widgets are in the stacks on the home screen. A stack has the id of its own widget. */
class WidgetStacks private constructor(context: Context) {

    private val prefs = LauncherPrefs.getDevicePrefs(context)
    private val stacks = mutableMapOf<Int, MutableStateFlow<StackContents>>()

    /** Which widget each stack showed last. */
    private val shownPositions = mutableMapOf<Int, Int>()

    val host = ExtraWidgetHost(context, HOST_ID, hasGlass = true)

    operator fun get(stackId: Int): StateFlow<StackContents> = getFlow(stackId).asStateFlow()

    fun update(stackId: Int, change: (StackContents) -> StackContents) {
        val flow = getFlow(stackId)
        val old = flow.value
        val new = change(old)
        prefs.edit { putString(prefKey(stackId), LenientJson.encodeToString(new)) }
        flow.value = new
        (old.widgetIds - new.widgetIds.toSet()).forEach(host::deleteWidget)
    }

    fun remove(stackId: Int) {
        update(stackId) { StackContents() }
        prefs.edit { remove(prefKey(stackId)) }
        stacks.remove(stackId)
        shownPositions.remove(stackId)
    }

    /** The stack [oldId] now has the number [newId]. */
    fun move(oldId: Int, newId: Int) {
        val contents = getFlow(oldId).value
        update(newId) { contents }
        prefs.edit { remove(prefKey(oldId)) }
        stacks.remove(oldId)
    }

    /** Fills a stack from a backup. */
    fun restore(stackId: Int, saved: SavedStack) {
        val rotation = StackRotation.entries.firstOrNull { it.name == saved.rotation } ?: StackRotation.OFF
        update(stackId) { it.copy(rotation = rotation, missing = saved.widgets) }
        addMissing(stackId)
    }

    /** Tries to add the missing widgets without a question. */
    fun addMissing(stackId: Int) {
        val missing = getFlow(stackId).value.missing
        if (missing.isEmpty()) return
        val added = missing.associateWith { name -> findProvider(name)?.let { host.addSilently(it) } }
        if (added.values.all { it == null }) return
        update(stackId) { it.copy(widgetIds = it.widgetIds + added.values.filterNotNull(), missing = missing.filter { name -> added[name] == null }) }
    }

    fun findProvider(name: String): AppWidgetProviderInfo? = ComponentKey.fromString(name)?.let(host::findProvider)

    fun getShownPosition(stackId: Int) = shownPositions[stackId] ?: 0

    fun setShownPosition(stackId: Int, position: Int) {
        shownPositions[stackId] = position
    }

    private fun getFlow(stackId: Int) = stacks.getOrPut(stackId) {
        val saved = prefs.getString(prefKey(stackId), null)
        MutableStateFlow(
            saved?.let { runCatching { LenientJson.decodeFromString<StackContents>(it) }.getOrNull() } ?: StackContents(),
        )
    }

    private fun prefKey(stackId: Int) = "widget_stack:$stackId"

    companion object {
        const val HOST_ID = 1031

        @Volatile
        private var instance: WidgetStacks? = null

        fun getInstance(context: Context): WidgetStacks = instance ?: synchronized(this) {
            instance ?: WidgetStacks(context.applicationContext).also { instance = it }
        }
    }
}

/** Opens the settings of a stack from the edit button that is next to a selected widget. */
class WidgetStackSettingsShortcut : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val stackId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        if (stackId != 0) startActivity(SettingsActivity.createIntent(this, Route.WidgetStack(stackId)))
        finish()
    }
}

package app.ultimatelauncher.widgets.stack

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.core.content.edit
import app.ultimatelauncher.backup.SavedStack
import app.ultimatelauncher.folder.FolderCard
import app.ultimatelauncher.folder.FolderCards
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.util.LenientJson
import app.ultimatelauncher.widgets.ExtraWidgetHost
import app.ultimatelauncher.widgets.popup.PopupWidgets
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

/**
 * Remembers which widgets are in the stacks on the home screen. A stack has the id of its own widget. The widgets of folders
 * are stacks too, see [FolderCards].
 */
class WidgetStacks private constructor(private val context: Context, val host: ExtraWidgetHost) {

    private val prefs = LauncherPrefs.getDevicePrefs(context)
    private val stacks = mutableMapOf<Int, MutableStateFlow<StackContents>>()

    /** Which widget each stack showed last. */
    private val shownPositions = mutableMapOf<Int, Int>()

    operator fun get(stackId: Int): StateFlow<StackContents> = getFlow(stackId).asStateFlow()

    fun update(stackId: Int, change: (StackContents) -> StackContents) {
        val flow = getFlow(stackId)
        val old = flow.value
        val new = change(old)
        prefs.edit { putString(prefKey(stackId), LenientJson.encodeToString(new)) }
        flow.value = new
        if (FolderCards.isFolder(stackId)) FolderCards.save(context, stackId, getNames(new), new)
        (old.widgetIds - new.widgetIds.toSet()).filterNot { FolderCards.isFolder(stackId) && isUsedElsewhere(it) }.forEach(host::deleteWidget)
    }

    fun remove(stackId: Int) {
        update(stackId) { StackContents() }
        prefs.edit { remove(prefKey(stackId)) }
        stacks.remove(stackId)
        shownPositions.remove(stackId)
    }

    private fun getNames(contents: StackContents) = contents.widgetIds.mapNotNull(::findName) + contents.missing

    private fun findName(widgetId: Int) = host.getInfo(widgetId)?.let { ComponentKey(it.provider, it.profile).toString() }

    /** Until version 1.1.6, folders with the same widget shared it, also with widgets that pop up. */
    private fun isUsedElsewhere(widgetId: Int) = PopupWidgets.getInstance(context).isRemembered(widgetId) ||
        prefs.all.keys.filter { it.startsWith("$PREFIX-") }.any { widgetId in getFlow(it.removePrefix(PREFIX).toInt()).value.widgetIds }

    /** Puts what is in the [card] of a folder into its stack, if it isn't there yet. */
    fun fit(stackId: Int, card: FolderCard) {
        val old = getFlow(stackId).value
        val rotation = StackRotation.entries.firstOrNull { it.name == card.rotation } ?: StackRotation.OFF
        if (getNames(old).sorted() == card.widgets.sorted() && old.rotation == rotation) return
        // The same widget can be there twice, with other settings
        val known = old.widgetIds.toMutableList()
        val ids = mutableListOf<Int>()
        val missing = card.widgets.filter { name ->
            val id = known.firstOrNull { findName(it) == name }?.also(known::remove)
                ?: ComponentKey.fromString(name)?.let(PopupWidgets.getInstance(context)::getWidgetId)?.takeIf { it !in ids }
            if (id != null) ids += id
            id == null
        }
        update(stackId) { StackContents(ids, rotation, missing) }
        addMissing(stackId)
    }

    /** False if all of its apps are gone. */
    fun canShow(stackId: Int) = getFlow(stackId).value.run { widgetIds.any { host.getInfo(it) != null } || missing.any { findProvider(it) != null } }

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

    private fun prefKey(stackId: Int) = "$PREFIX$stackId"

    companion object {
        const val HOST_ID = 1031
        private const val PREFIX = "widget_stack:"

        @Volatile
        private var instance: WidgetStacks? = null

        fun getInstance(context: Context): WidgetStacks = instance ?: synchronized(this) {
            instance ?: context.applicationContext.let { WidgetStacks(it, ExtraWidgetHost(it, HOST_ID, hasGlass = true)) }.also { instance = it }
        }

        @Volatile
        private var ofFolders: WidgetStacks? = null

        fun forFolders(context: Context): WidgetStacks = ofFolders ?: synchronized(this) {
            ofFolders ?: context.applicationContext.let { WidgetStacks(it, PopupWidgets.getInstance(it).host) }.also { ofFolders = it }
        }

        /** The one that has the stack [stackId]. */
        fun getInstance(context: Context, stackId: Int): WidgetStacks = if (FolderCards.isFolder(stackId)) forFolders(context) else getInstance(context)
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

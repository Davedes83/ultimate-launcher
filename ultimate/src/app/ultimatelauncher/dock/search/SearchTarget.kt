package app.ultimatelauncher.dock.search

import android.content.Context
import android.view.View
import app.ultimatelauncher.apps.openApp
import app.ultimatelauncher.apps.openShortcut
import app.ultimatelauncher.home.HomeActivity
import com.android.launcher3.util.ComponentKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What one part of the search bar in the dock opens. */
@Serializable
sealed interface SearchTarget {

    @Serializable
    @SerialName("search")
    data class Known(val app: SearchApp, val onWebsite: Boolean = false) : SearchTarget

    /** @param app the [ComponentKey] of its icon. */
    @Serializable
    @SerialName("app")
    data class App(val app: String, val name: String) : SearchTarget

    /** Something in the menu of an app, for example "New chat". */
    @Serializable
    @SerialName("shortcut")
    data class Shortcut(val app: String, val id: String, val name: String) : SearchTarget

    /**
     * Shows the widget itself.
     *
     * @param widgetId null if it still has to be added, for example on a new phone.
     */
    @Serializable
    @SerialName("widget")
    data class Widget(val provider: String, val name: String, val widgetId: Int? = null) : SearchTarget

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Before version 0.12 only the id of a [SearchApp] was saved. */
        fun parse(text: String, opensWebsites: Boolean): SearchTarget? = if (text.startsWith("{")) {
            json.decodeFromString<SearchTarget>(text)
        } else {
            SearchApp.fromId(text)?.let { Known(it, onWebsite = opensWebsites && it.website != null) }
        }

        fun format(target: SearchTarget) = json.encodeToString(target)

        fun getFirst(context: Context): SearchTarget = Known(SearchApp.getDefault(context))

        /** Next to Google, One UI has its Finder. */
        fun getSecond(context: Context): SearchTarget = Known(if (SearchApp.FINDER.hasApp(context)) SearchApp.FINDER else SearchApp.LAUNCHER)

        fun getGoogleWidget(context: Context): SearchTarget? {
            val info = GoogleSearch.findWidgets(context).firstOrNull() ?: return null
            return Widget(ComponentKey(info.provider, info.profile).toString(), context.getString(SearchApp.GOOGLE.label))
        }
    }
}

/** The app it belongs to, or null for a search that isn't an app. */
val SearchTarget.key: ComponentKey?
    get() = when (this) {
        is SearchTarget.Known -> null
        is SearchTarget.App -> ComponentKey.fromString(app)
        is SearchTarget.Shortcut -> ComponentKey.fromString(app)
        is SearchTarget.Widget -> ComponentKey.fromString(provider)
    }

val SearchTarget.packageName: String? get() = if (this is SearchTarget.Known) app.packageName else key?.componentName?.packageName

fun SearchTarget.getName(context: Context): String = when (this) {
    is SearchTarget.Known -> context.getString(app.label)
    is SearchTarget.App -> name
    is SearchTarget.Shortcut -> name
    is SearchTarget.Widget -> name
}

/** Opens it from [view], which can be null. */
suspend fun SearchTarget.open(launcher: HomeActivity, view: View?) {
    if (this is SearchTarget.Known) return app.open(launcher, onWebsite)
    val key = key ?: return
    if (this is SearchTarget.Shortcut) launcher.openShortcut(key, id, view) else launcher.openApp(key, view)
}

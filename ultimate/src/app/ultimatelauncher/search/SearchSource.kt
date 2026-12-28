package app.ultimatelauncher.search

import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.model.data.AppInfo

/** What to search for, and where. */
class SearchRequest(val launcher: HomeActivity, val query: String, val apps: List<AppInfo>) {
    val settings: UltimateSettings = UltimateSettings.get(launcher)

    fun getString(id: Int, vararg parts: Any): String = launcher.getString(id, *parts)
}

/** Finds one kind of results. */
interface SearchSource {
    /** Results from the phone itself are there almost at once, so the search waits for them. */
    val isLocal: Boolean get() = true

    /** If the results of the last query stay until the new ones are there, so the list doesn't jump. */
    val keepsOldResults: Boolean get() = false

    fun isOn(settings: UltimateSettings): Boolean

    /** Runs in the background. */
    suspend fun find(request: SearchRequest): List<Section>
}

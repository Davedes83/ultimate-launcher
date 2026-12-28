package app.ultimatelauncher.online

import android.content.Context
import org.json.JSONArray

/** Suggestions from a search engine while the user types. */
object Suggestions {

    private val ENGINES = mapOf(
        "google" to "https://www.google.com/complete/search?client=firefox&q=%s",
        "duckduckgo" to "https://ac.duckduckgo.com/ac/?type=list&q=%s",
        "startpage" to "https://www.startpage.com/suggestions?format=opensearch&q=%s",
        "startpage-eu" to "https://eu.startpage.com/suggestions?format=opensearch&q=%s",
        "kagi" to "https://kagi.com/api/autosuggest?q=%s",
    )

    /** [engine] is one of the names above, or an address with %s if the user added an own one. */
    fun get(context: Context, engine: String, query: String): List<String> {
        val address = ENGINES[engine] ?: engine.takeIf { "%s" in it } ?: return emptyList()
        val answer = Http.get(context, address.replace("%s", Http.encode(query)))
        // ["lon", ["london", "long"], …]
        val suggestions = JSONArray(answer).getJSONArray(1)
        return (0 until suggestions.length()).map { suggestions.getString(it) }
    }
}

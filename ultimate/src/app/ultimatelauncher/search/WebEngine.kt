package app.ultimatelauncher.search

import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/** A search engine for the web. In its [address], %s stands for the query. */
enum class WebEngine(val id: String, @StringRes val label: Int, @DrawableRes val icon: Int, private val address: String) {
    GOOGLE("google", R.string.search_provider_google, R.drawable.ic_super_g_color, "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("duckduckgo", R.string.search_provider_duckduckgo, R.drawable.ic_duckduckgo, "https://duckduckgo.com/?q=%s"),
    STARTPAGE("startpage", R.string.search_provider_startpage, R.drawable.ic_startpage, "https://www.startpage.com/do/search?query=%s&cat=web"),
    STARTPAGE_EU("startpage-eu", R.string.search_provider_startpage_eu, R.drawable.ic_startpage, "https://eu.startpage.com/do/search?query=%s&cat=web"),
    KAGI("kagi", R.string.search_provider_kagi, R.drawable.ic_kagi, "https://kagi.com/search?q=%s"),

    /** Its name and addresses are in the settings. */
    CUSTOM("custom", R.string.search_provider_custom, R.drawable.ic_search, ""),
    ;

    fun getName(request: SearchRequest): String {
        val ownName = request.settings.webSuggestionProviderName.value
        return if (this == CUSTOM && ownName.isNotBlank()) ownName else request.getString(label)
    }

    /** What finds the suggestions: the name of a known engine, or the address of another one. */
    fun getSuggestionEngine(settings: UltimateSettings) = if (this == CUSTOM) settings.webSuggestionProviderSuggestionsUrl.value else id

    fun createIntent(settings: UltimateSettings, query: String): Intent {
        val own = settings.webSuggestionProviderUrl.value.takeIf { this == CUSTOM && it.isNotBlank() }
        val used = own ?: address.ifEmpty { GOOGLE.address }
        return Intent(Intent.ACTION_VIEW, Uri.parse(used.replace("%s", Uri.encode(query)))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: GOOGLE
    }
}

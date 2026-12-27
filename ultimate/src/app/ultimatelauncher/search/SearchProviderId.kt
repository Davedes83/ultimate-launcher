package app.ultimatelauncher.search

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

/** The things that the search finds. The routes of the settings find it by its name. */
@Serializable
@Keep
enum class SearchProviderId {
    APPS,
    CONTACTS,
    FILES,
    HISTORY,
    SETTINGS,
    WEB,
}

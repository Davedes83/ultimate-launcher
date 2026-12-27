package app.ultimatelauncher.settings.pages

import android.content.Context
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.words

/** Finds settings by the words in their title and explanation, and in the names of the group and screen that they're on. */
internal class SettingsSearch(context: Context, pages: Pages) {

    class Result(
        val title: String,
        /** The screen and the group that it's in. */
        val place: String?,
        val route: Route,
        /** The title of the setting on the screen, or null if the whole screen was found. */
        val setting: Int?,
        /** If one isn't met, the setting isn't shown at the moment. */
        val conditions: List<Condition>,
        details: List<String>,
    ) {
        internal val titleWords = words(title)
        internal val allWords = titleWords + details.flatMap(::words)
    }

    private val all: List<Result> = buildList {
        val hiddenSections = mutableMapOf<Route, Condition>()
        Sections.all.forEach { section ->
            section.isVisible?.let { hiddenSections[section.route] = it }
            val summary = context.getString(section.summary)
            add(Result(context.getString(section.title), summary, section.route, null, listOfNotNull(section.isVisible), listOf(summary)))
        }
        pages.all.forEach { (route, page) ->
            val pageTitle = context.getString(page.title)
            page.groups.forEach { group ->
                val groupTitle = group.title?.let(context::getString)
                val place = listOfNotNull(pageTitle, groupTitle).distinct().joinToString(" › ")
                group.items.forEach { item ->
                    if (item.title != null) {
                        val details = listOfNotNull(item.summary?.let(context::getString), groupTitle, pageTitle)
                        val conditions = listOfNotNull(hiddenSections[route], group.isVisible, item.isVisible)
                        add(Result(context.getString(item.title), place, route, item.title, conditions, details))
                    }
                }
            }
        }
    }.distinctBy { listOf(it.route, it.title) }

    /** The best ones come first: those that start with the [query], and then those with all its words in the title. */
    fun find(query: String): List<Result> {
        val searched = words(query)
        if (searched.isEmpty()) return emptyList()
        return all.mapNotNull { result -> result.rate(searched)?.let { result to it } }.sortedBy { it.second }.map { it.first }
    }

    private fun Result.rate(searched: List<String>): Int? = when {
        titleWords.joinToString(" ").startsWith(searched.joinToString(" ")) -> 0

        searched.all { word -> titleWords.any { it.startsWith(word) } } -> 1

        searched.all { word -> allWords.any { it.startsWith(word) } } -> 2

        // In the middle of a word, for example "screen" in "homescreen"
        searched.all { word -> word.length > 2 && titleWords.any { word in it } } -> 3

        else -> null
    }
}

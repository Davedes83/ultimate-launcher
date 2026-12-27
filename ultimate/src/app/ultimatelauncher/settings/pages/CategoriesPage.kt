package app.ultimatelauncher.settings.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import app.ultimatelauncher.drawer.AppCategories
import app.ultimatelauncher.drawer.AppCategory
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.AppCheckRow
import app.ultimatelauncher.settings.ui.AppEntry
import app.ultimatelauncher.settings.ui.AppListPage
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.GroupFooter
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.rememberApps
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The categories of the app drawer. */
@Composable
fun CategoriesPage() {
    val navigation = LocalNavigation.current
    val choices = ultimateSettings().appCategories
    val hasChoices = choices.asState().value.isNotEmpty()
    val categories = AppCategories.INSTANCE.get(LocalContext.current)
    val apps = rememberSortedApps()?.groupBy { categories[it.key] }
    PageFrame(text(R.string.categories_label)) {
        CardGroup(footer = text(R.string.categories_hint)) {
            AppCategory.entries.forEach { category ->
                val names = apps?.get(category)?.joinToString { it.label }
                SettingRow(text(category.title), summary = names, onClick = { navigation.navigate(Route.Category(category.name)) })
            }
        }
        if (hasChoices) CardGroup { ActionRow(text(R.string.categories_reset), choices::reset) }
        GroupFooter(text(R.string.category_automatic))
    }
}

/** The apps in one category are at the top. The others can be moved here. */
@Composable
fun CategoryPage(category: AppCategory) {
    val categories = AppCategories.INSTANCE.get(LocalContext.current)
    val choices = ultimateSettings().appCategories.asState().value
    val all = rememberSortedApps()
    // Apps don't jump while tapping
    val apps = androidx.compose.runtime.remember(all) { all?.sortedBy { categories[it.key] != category } }
    AppListPage(text(category.title), apps) { app ->
        val isIn = (choices[app.key] ?: categories.getAutomatic(app.key)) == category
        AppCheckRow(app, isIn) { chosen ->
            val elsewhere = categories.getAutomatic(app.key).takeIf { it != category } ?: AppCategory.OTHER
            categories.choose(app.key, if (chosen) category else elsewhere)
        }
    }
}

/** All apps, once their categories are known. */
@Composable
private fun rememberSortedApps(): List<AppEntry>? {
    val categories = AppCategories.INSTANCE.get(LocalContext.current)
    val apps = rememberApps()
    val sorted by produceState<List<AppEntry>?>(null, apps) {
        if (apps != null) withContext(Dispatchers.IO) { categories.load(apps.map { AppCategories.App(it.packageName, it.label, it.key.user) }) }
        value = apps
    }
    return sorted
}

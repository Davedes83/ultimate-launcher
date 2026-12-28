package app.ultimatelauncher.settings.pages

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ui.GroupTitle
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.openWebsite
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.LenientJson
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** A part that isn't a library. The licenses ask to keep the notice and the text. */
private class Part(@StringRes val name: Int, @StringRes val notice: Int, val asset: String)

private val PARTS = listOf(
    Part(R.string.license_own, R.string.license_own_notice, "license_own.txt"),
    Part(R.string.license_base, R.string.license_base_notice, "license.txt"),
    Part(R.string.license_font, R.string.license_font_notice, "license_font.txt"),
)

/** One entry of the list that the build makes. */
@Serializable
private class Library(
    val groupId: String,
    val artifactId: String,
    val name: String = artifactId,
    val spdxLicenses: List<License> = emptyList(),
    val unknownLicenses: List<License> = emptyList(),
) {
    val id get() = "$groupId:$artifactId"
    val license get() = (spdxLicenses + unknownLicenses).firstOrNull()

    @Serializable
    class License(val name: String, val url: String)
}

@Composable
fun LicensesPage() {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val libraries by produceState(emptyList<Library>()) { value = withContext(Dispatchers.IO) { loadLibraries(context) } }
    ListPageFrame(text(R.string.open_source_licenses)) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            cardItems(PARTS, { it.asset }) { part ->
                val name = text(part.name)
                SettingRow(name, summary = text(part.notice), onClick = { navigation.navigate(Route.License(name, part.asset)) })
            }
            item { GroupTitle(text(R.string.license_libraries)) }
            cardItems(libraries, { it.id }) { library ->
                val license = library.license
                SettingRow(library.name, summary = license?.name, onClick = license?.let { { context.openWebsite(it.url) } })
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }
}

private fun loadLibraries(context: Context): List<Library> {
    val json = context.assets.open("licenses.json").bufferedReader().use { it.readText() }
    return LenientJson.decodeFromString<List<Library>>(json).distinctBy { it.id }.sortedBy { it.name.lowercase() }
}

/** Shows a license that comes with the app, so that it can also be read offline. */
@Composable
fun LicensePage(title: String, asset: String) {
    val context = LocalContext.current
    val license by produceState("", asset) {
        value = withContext(Dispatchers.IO) { context.assets.open(asset).bufferedReader().use { it.readText() }.unwrap() }
    }
    PageFrame(title) {
        SelectionContainer {
            Text(
                text = license,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}

/** The files have line breaks for a wide screen. Only keeps those between paragraphs. */
private fun String.unwrap() = split(Regex("\\n\\s*\\n")).joinToString("\n\n") { paragraph ->
    paragraph.lines().joinToString(" ") { it.trim() }.trim()
}.trim()

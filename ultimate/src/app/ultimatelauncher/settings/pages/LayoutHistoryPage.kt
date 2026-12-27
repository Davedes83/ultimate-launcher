package app.ultimatelauncher.settings.pages

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.backup.LayoutHistory
import app.ultimatelauncher.modes.LayoutMode
import app.ultimatelauncher.modes.LayoutModes
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.ui.GroupFooter
import app.ultimatelauncher.settings.ui.ListPageFrame
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.cardItems
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lists the earlier versions of the home screen. */
@Composable
fun LayoutHistoryPage() {
    val context = LocalContext.current
    val navController = LocalNavigation.current
    val versions by produceState<List<LayoutHistory.Version>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { LayoutHistory.getInstance(context).list() }
    }
    val modes by remember { LayoutModes.getInstance(context) }.state.collectAsState()

    ListPageFrame(text(R.string.layout_history_label)) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item {
                GroupFooter(text(if (versions?.isEmpty() == true) R.string.layout_history_empty else R.string.layout_history_description))
                Box(Modifier.size(8.dp))
            }
            cardItems(versions.orEmpty(), { it.time }) { version ->
                SettingRow(
                    title = DateUtils.formatDateTime(context, version.time, TIME_FORMAT),
                    summary = getDescription(version, modes.modes),
                    start = { VersionPreview(version) },
                    onClick = { navController.navigate(makeRestoreRoute(version.source)) },
                )
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }
}

private const val TIME_FORMAT = DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL

@Composable
private fun getDescription(version: LayoutHistory.Version, modes: List<LayoutMode>): String? = listOfNotNull(
    modes.firstOrNull { it.id == version.mode }?.name?.takeIf { modes.size > 1 },
    version.reason.label?.let { text(it) },
).joinToString(" • ").ifEmpty { null }

@Composable
private fun VersionPreview(version: LayoutHistory.Version, modifier: Modifier = Modifier) {
    val preview by produceState<ImageBitmap?>(initialValue = null, version) {
        value = withContext(Dispatchers.IO) { runCatching { version.loadPicture()?.asImageBitmap() }.getOrNull() }
    }
    Box(
        modifier = modifier
            .size(width = 63.dp, height = 140.dp)
            .clip(MaterialTheme.shapes.medium)
            // The home screen has white labels
            .background(Color.DarkGray),
    ) {
        preview?.let {
            Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

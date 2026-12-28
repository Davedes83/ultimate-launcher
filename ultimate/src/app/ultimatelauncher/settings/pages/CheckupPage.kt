package app.ultimatelauncher.settings.pages

import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.checkup.CodeState
import app.ultimatelauncher.checkup.Cost
import app.ultimatelauncher.checkup.Costs
import app.ultimatelauncher.checkup.Smoothness
import app.ultimatelauncher.checkup.SpeedResult
import app.ultimatelauncher.checkup.SpeedTest
import app.ultimatelauncher.checkup.StartTimer
import app.ultimatelauncher.checkup.Usage
import app.ultimatelauncher.crash.Trouble
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.LinkRow
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.card
import app.ultimatelauncher.settings.ui.hasLargeText
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import java.text.NumberFormat
import kotlin.math.roundToInt
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** How fast the launcher is on this phone, what it needs, and what costs the most. */
internal fun checkupPage(s: UltimateSettings) = page(R.string.checkup_label) {
    content { Figures(s) }
    group(R.string.speed_test_label, R.string.speed_test_footer) {
        custom(R.string.speed_test_start, R.string.speed_test_description) {
            val context = LocalContext.current
            ActionRow(text(R.string.speed_test_start), summary = text(R.string.speed_test_description), onClick = { SpeedTest.start(context) })
        }
    }
    content(isVisible = { s.speedResults.asState().value.isNotEmpty() }) { ResultsCard(s.speedResults) }
    content { CostsCard() }
    group(R.string.code_label) { custom(R.string.code_title) { CodeRow() } }
    group { action(R.string.checkup_share, R.string.checkup_share_description) { context -> MainScope().launch { context.shareFigures(s) } } }
    group(R.string.trouble_heading, R.string.trouble_footer) {
        action(R.string.trouble_share, R.string.trouble_share_description) { context -> MainScope().launch { context.startActivity(Trouble.createShareIntent(context)) } }
    }
}

// The figures

@Composable
private fun Figures(s: UltimateSettings) {
    val usage = rememberUsage()
    val start = StartTimer.getUsual(s.startTimes.asState().value)
    val smoothness = s.speedResults.asState().value.lastOrNull()?.all?.percent
    Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(TILE_SPACE)) {
        Tiles { tile ->
            Figure(Icons.Rounded.Timer, R.string.figure_start, start?.let { formatSeconds(it) }, text(R.string.figure_start_description), tile)
            Figure(Icons.Rounded.Waves, R.string.figure_smoothness, smoothness?.let { formatPercent(it / 100f) }, text(R.string.figure_smoothness_description), tile)
        }
        Tiles { tile ->
            val memory = usage?.let { text(R.string.figure_memory_description, formatMemory(it.phoneMemory)) }
            Figure(Icons.Rounded.Memory, R.string.figure_memory, usage?.let { formatMemory(it.memory) }, memory.orEmpty(), tile)
            val work = usage?.let { if (it.work == null) text(R.string.figure_work_early) else text(R.string.figure_work_description, formatAgo(it.startedAt)) }
            Figure(Icons.Rounded.Bolt, R.string.figure_work, usage?.work?.let { formatPercent(it, digits = 1) }, work.orEmpty(), tile)
        }
    }
}

private val TILE_SPACE = 10.dp

/** Puts two tiles next to each other, both as high as the higher one, or below each other if the text is large. */
@Composable
private fun Tiles(content: @Composable (Modifier) -> Unit) {
    if (hasLargeText()) {
        content(Modifier.fillMaxWidth())
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(TILE_SPACE)) {
            content(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Figure(icon: ImageVector, title: Int, value: String?, description: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier.card().semantics(mergeDescendants = true) {}.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp), colors.primary)
            Text(text(title), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
        }
        Text(value ?: text(R.string.figure_none), style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/** Measures again each time the user comes back to the page. */
@Composable
private fun rememberUsage(): Usage? {
    val context = LocalContext.current
    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visits++
        onPauseOrDispose { }
    }
    return produceState<Usage?>(null, visits) { value = Usage.measure(context) }.value
}

private fun formatNumber(value: Float, digits: Int) = NumberFormat.getInstance().apply {
    minimumFractionDigits = digits
    maximumFractionDigits = digits
}.format(value)

@Composable
private fun formatSeconds(millis: Int) = text(R.string.figure_seconds, formatNumber(millis / 1000f, 1))

private fun formatPercent(part: Float, digits: Int = 0): String = NumberFormat.getPercentInstance().apply {
    minimumFractionDigits = digits
    maximumFractionDigits = digits
}.format(part)

@Composable
private fun formatMemory(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
private fun formatAgo(time: Long): String {
    val now = System.currentTimeMillis()
    return if (now - time < DateUtils.MINUTE_IN_MILLIS) text(R.string.time_just_now) else DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
}

// The speed test

/** All results that are stored, with the last one at the top. */
@Composable
private fun ResultsCard(results: Setting<List<SpeedResult>>) {
    val stored by results.asState()
    CardGroup(title = text(R.string.speed_tests_label), footer = text(R.string.speed_tests_footer, SpeedTest.KEPT)) {
        stored.reversed().forEach { result ->
            key(result.time) { ResultRow(result, onDelete = { results.set(results.value - result) }) }
        }
        if (stored.size > 1) {
            ActionRow(text(R.string.speed_tests_delete), question = text(R.string.speed_tests_delete_question), onClick = { results.set(emptyList()) })
        }
    }
}

@Composable
private fun ResultRow(result: SpeedResult, onDelete: () -> Unit) {
    val parts = listOf(R.string.speed_test_pages to result.pages, R.string.speed_test_drawer to result.drawer, R.string.speed_test_folders to result.folders)
        .mapNotNull { (label, smoothness) -> smoothness.describe(text(label)) }
    val time = text(R.string.speed_test_time, formatAgo(result.time).replaceFirstChar(Char::titlecase), result.version)
    val costs = result.costs?.let { ids -> LocalContext.current.describeCosts(ids) }
    SettingRow(
        title = time,
        summary = listOfNotNull(parts.joinToString(" · "), costs).joinToString("\n"),
        end = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val all = result.all.percent?.let { formatPercent(it / 100f) }
                if (all != null) Text(all, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                IconButton(onDelete) { Icon(Icons.Rounded.Delete, text(R.string.speed_test_delete, time), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
    )
}

/** Says what was on during a test, so that tests can be compared. */
private fun Context.describeCosts(ids: List<String>): String {
    val names = Cost.entries.filter { it.id in ids }.map { getString(it.title) }
    return if (names.isEmpty()) getString(R.string.speed_test_without) else getString(R.string.speed_test_with, names.joinToString())
}

private fun Smoothness.describe(label: String) = percent?.let { "$label ${formatPercent(it / 100f)}" }

// What costs the most

@Composable
private fun CostsCard() {
    val context = LocalContext.current
    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visits++
        onPauseOrDispose { }
    }
    val costs = remember(visits) { Costs.find(context) }
    CardGroup(title = text(R.string.costs_label), footer = if (costs.isEmpty()) null else text(R.string.costs_footer)) {
        costs.forEach { cost ->
            val description = text(cost.description)
            if (cost.route == null) SettingRow(text(cost.title), summary = description) else LinkRow(text(cost.title), cost.route, summary = description)
        }
        if (costs.isEmpty()) {
            SettingRow(
                title = text(R.string.costs_none),
                summary = text(R.string.costs_none_description),
                start = { Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
            )
        }
    }
}

@Composable
private fun CodeRow() {
    val state by produceState<CodeState?>(null) { value = CodeState.read() }
    SettingRow(
        title = text(R.string.code_title),
        summary = when (state) {
            CodeState.READY -> text(R.string.code_ready)
            CodeState.PLANNED -> text(R.string.code_planned)
            CodeState.UNKNOWN -> text(R.string.code_unknown)
            null -> " "
        },
    )
}

// Sharing

/** Only figures and names of settings, nothing about the user. */
private suspend fun Context.shareFigures(s: UltimateSettings) {
    val usage = runCatching { Usage.measure(this) }.getOrNull()
    val lines = buildList {
        add("${getString(R.string.derived_app_name)} ${BuildConfig.VERSION_DISPLAY_NAME}")
        add("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        val starts = s.startTimes.value.joinToString { "${it.millis} ms (${it.version})" }
        add("${getString(R.string.figure_start)}: ${starts.ifEmpty { getString(R.string.figure_unknown) }}")
        if (usage != null) {
            add("${getString(R.string.figure_memory)}: ${Formatter.formatShortFileSize(this@shareFigures, usage.memory)}")
            add("${getString(R.string.figure_work)}: ${usage.work?.let { formatPercent(it, digits = 1) } ?: getString(R.string.figure_unknown)}")
        }
        s.speedResults.value.forEach {
            val costs = it.costs?.let { ids -> ". ${describeCosts(ids)}" }.orEmpty()
            add("${getString(R.string.figure_smoothness)} ${it.version}: ${it.all.percent} % (${it.pages.percent}, ${it.drawer.percent}, ${it.folders.percent})$costs")
        }
        add("${getString(R.string.costs_label)}: ${Costs.find(this@shareFigures).joinToString { getString(it.title) }}")
    }
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
    startActivity(Intent.createChooser(send, null))
}

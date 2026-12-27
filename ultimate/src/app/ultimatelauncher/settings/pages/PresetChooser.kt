package app.ultimatelauncher.settings.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.presets.Preset
import app.ultimatelauncher.presets.Presets
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

/** The presets next to each other, and what the one in the middle is like. */
@Composable
internal fun PresetChooser(pager: PagerState, modifier: Modifier = Modifier, width: Dp = 176.dp) = Column(modifier, Arrangement.spacedBy(16.dp)) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = ((maxWidth - width) / 2).coerceAtLeast(0.dp)),
            pageSize = PageSize.Fixed(width),
            beyondViewportPageCount = 1,
            pageSpacing = 14.dp,
        ) { index ->
            PresetPicture(
                preset = Presets.all[index],
                width = width,
                modifier = Modifier
                    .graphicsLayer {
                        val distance = (pager.currentPage - index + pager.currentPageOffsetFraction).absoluteValue.coerceAtMost(1f)
                        scaleX = 1 - 0.1f * distance
                        scaleY = scaleX
                        alpha = 1 - 0.35f * distance
                    }
                    .clickable(null, indication = null) { scope.launch { pager.animateScrollToPage(index) } },
            )
        }
    }
    Row(Modifier.align(Alignment.CenterHorizontally), Arrangement.spacedBy(8.dp)) {
        repeat(pager.pageCount) { index ->
            val color = if (index == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
            Box(Modifier.size(8.dp).background(color, CircleShape))
        }
    }
    AnimatedContent(
        targetState = Presets.all[pager.currentPage],
        transitionSpec = { fadeIn(tween(200, 60)) togetherWith fadeOut(tween(90)) using SizeTransform(clip = false) },
        label = "preset",
    ) { PresetText(it) }
}

@Composable
internal fun PresetPicture(preset: Preset, width: Dp, modifier: Modifier = Modifier, corners: Int = 22) {
    val s = ultimateSettings()
    val name = text(preset.name)
    val theme = remember(preset, name) { preset.toTheme(name, s) }
    ThemePicture(theme, width, modifier.semantics { contentDescription = name }, corners, plan = remember(preset) { preset.getPlan(s) })
}

@Composable
private fun PresetText(preset: Preset) = Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp), Arrangement.spacedBy(8.dp)) {
    val colors = MaterialTheme.colorScheme
    Text(text(preset.name), Modifier.fillMaxWidth().semantics { heading() }, colors.onSurface, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
    Text(text(preset.description), Modifier.fillMaxWidth(), colors.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    Column(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
        val grid = if (Presets.canChangeGrid) listOf(text(R.string.preset_grid, preset.grid.columns, preset.grid.rows, preset.grid.dock)) else emptyList()
        (grid + preset.strengths.map { text(it) }).forEach { strength ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), colors.primary)
                Text(strength, color = colors.onSurface, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

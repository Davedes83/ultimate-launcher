package app.ultimatelauncher.folder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.ui.growWithText

/** Lets the user choose between looks that are shown as small pictures. */
@Composable
fun <T> PictureChoice(
    label: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    getLabel: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    drawPicture: DrawScope.(T, List<Color>) -> Unit,
) {
    val colors = listOf(
        MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
    )
    // The choice is in view from the start, with the one before it as a hint that there are more
    val width = CHOICE_WIDTH.growWithText(most = 1.6f)
    val start = with(LocalDensity.current) { (width + CHOICE_SPACE).roundToPx() } * (options.indexOf(selected) - 1).coerceAtLeast(0)
    val scrollState = rememberScrollState(start)
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 16.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(CHOICE_SPACE),
            modifier = Modifier
                .padding(top = 12.dp)
                .horizontalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .selectableGroup(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val border = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(width)
                        .clip(MaterialTheme.shapes.large)
                        .border(if (isSelected) 2.dp else 1.dp, border, MaterialTheme.shapes.large)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                ) {
                    Canvas(modifier = Modifier.size(56.dp)) { drawPicture(option, colors) }
                    Text(
                        text = getLabel(option),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun FolderIconStylePreference(label: String, selected: FolderIconStyle, onSelect: (FolderIconStyle) -> Unit, modifier: Modifier = Modifier) {
    PictureChoice(label, FolderIconStyle.entries, selected, onSelect, { stringResource(it.label) }, modifier) { style, colors ->
        val width = size.width
        drawRoundRect(colors[0], size = size, cornerRadius = CornerRadius(width * 0.32f))
        val slots = if (style == FolderIconStyle.GRID) FOUR else style.getSlots(9)
        slots.withIndex().reversed().forEach { (index, slot) ->
            val center = Offset(slot.x * width, slot.y * width)
            val side = slot.size * width
            rotate(slot.rotation, center) {
                drawRoundRect(
                    color = colors[1 + index % 3],
                    topLeft = Offset(center.x - side / 2, center.y - side / 2),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(side * 0.34f),
                )
            }
        }
    }
}

private val FOUR = List(4) { FolderIconStyle.Slot(0.5f + (it % 2 - 0.5f) * 0.38f, 0.5f + (it / 2 - 0.5f) * 0.38f, 0.32f) }

@Composable
fun OpenFolderStylePreference(label: String, selected: OpenFolderStyle, onSelect: (OpenFolderStyle) -> Unit, modifier: Modifier = Modifier) {
    PictureChoice(label, OpenFolderStyle.entries, selected, onSelect, { stringResource(it.label) }, modifier) { style, colors ->
        val width = size.width
        val places = when (style) {
            OpenFolderStyle.GRID -> List(9) { Offset(width * (0.22f + it % 3 * 0.28f), width * (0.22f + it / 3 * 0.28f)) }
            OpenFolderStyle.CIRCLE -> RoundPlacement.circle(7, width, 0f, width, width * 0.24f, width / 2).toOffsets()
            OpenFolderStyle.ARC -> RoundPlacement.arc(5, width, 0f, width, width * 0.22f, isRight = true).toOffsets()
            OpenFolderStyle.FULL_SCREEN -> List(12) { Offset(width * (0.26f + it % 3 * 0.24f), width * (0.17f + it / 3 * 0.22f)) }
        }
        if (style == OpenFolderStyle.GRID) drawRoundRect(colors[0], size = size, cornerRadius = CornerRadius(width * 0.2f))
        if (style == OpenFolderStyle.FULL_SCREEN) drawRoundRect(colors[0], topLeft = Offset(width * 0.1f, 0f), size = Size(width * 0.8f, width), cornerRadius = CornerRadius(width * 0.1f))
        val radius = width * if (style == OpenFolderStyle.FULL_SCREEN) 0.08f else 0.1f
        places.forEachIndexed { index, center -> drawCircle(colors[1 + index % 3], radius, center) }
    }
}

private fun RoundPlaces?.toOffsets() = this?.pages.orEmpty().flatten().map { Offset(it.x, it.y) }

private val CHOICE_WIDTH = 92.dp
private val CHOICE_SPACE = 8.dp

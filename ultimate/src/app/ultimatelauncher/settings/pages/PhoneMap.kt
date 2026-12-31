package app.ultimatelauncher.settings.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.card
import app.ultimatelauncher.settings.ui.rememberWallpaper
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import com.google.accompanist.drawablepainter.rememberDrawablePainter

/** A name next to the small phone. [x] and [y] are what it points to, as a share of the screen, and [at] is how high the name is. */
private class Place(val section: Section, val isLeft: Boolean, val at: Float, val x: Float, val y: Float)

private val PLACES = listOf(
    Place(Sections.glance, isLeft = true, at = 0.13f, x = 0.14f, y = 0.13f),
    Place(Sections.home, isLeft = true, at = 0.39f, x = 0.16f, y = 0.52f),
    Place(Sections.drawer, isLeft = true, at = 0.65f, x = 0.42f, y = 0.74f),
    Place(Sections.dock, isLeft = true, at = 0.91f, x = 0.12f, y = 0.91f),
    Place(Sections.widgets, isLeft = false, at = 0.24f, x = 0.86f, y = 0.29f),
    Place(Sections.sideDock, isLeft = false, at = 0.50f, x = 0.97f, y = 0.47f),
    Place(Sections.folders, isLeft = false, at = 0.76f, x = 0.82f, y = 0.63f),
)

/** A small phone whose parts have names. A tap on one opens its settings. */
@Composable
internal fun PhoneMap(onOpen: (Route) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().card().padding(top = 16.dp, bottom = 18.dp), Arrangement.spacedBy(14.dp)) {
        Text(
            text(R.string.settings_map),
            Modifier.padding(horizontal = 18.dp),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        val hasDrawer = !ultimateSettings().deckLayout.asState().value
        val places = PLACES.filter { hasDrawer || it.section != Sections.drawer }
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxWidth
            // The names need their space
            val scale = if (width < NARROW) 0.82f else 1f
            val phoneWidth = PHONE_WIDTH * scale
            val phoneHeight = HEIGHT * scale
            val phoneLeft = (width - phoneWidth) / 2
            val labelWidth = (phoneLeft - 8.dp - LINE).coerceAtMost(180.dp)
            SmallPhone(Modifier.align(Alignment.Center).size(phoneWidth, phoneHeight))
            Canvas(Modifier.matchParentSize()) {
                places.forEach { place ->
                    val isLeft = place.isLeft != isRtl
                    val start = if (isLeft) phoneLeft.toPx() - LINE.toPx() else size.width - phoneLeft.toPx() + LINE.toPx()
                    val end = Offset(phoneLeft.toPx() + phoneWidth.toPx() * (if (isRtl) 1 - place.x else place.x), size.height * place.y)
                    val height = size.height * place.at
                    val turn = phoneLeft.toPx().let { if (isLeft) it - 4.dp.toPx() else size.width - it + 4.dp.toPx() }
                    drawLine(colors.primary, Offset(start, height), Offset(turn, height), 1.5.dp.toPx())
                    drawLine(colors.primary, Offset(turn, height), end, 1.5.dp.toPx())
                    drawCircle(colors.surfaceContainer, 4.5.dp.toPx(), end)
                    drawCircle(colors.primary, 3.dp.toPx(), end)
                }
            }
            places.forEach { place ->
                Box(
                    modifier = Modifier
                        .offset(x = if (place.isLeft) phoneLeft - LINE - labelWidth else phoneLeft + phoneWidth + LINE, y = phoneHeight * place.at - LABEL_HEIGHT / 2)
                        .size(labelWidth, LABEL_HEIGHT),
                    contentAlignment = if (place.isLeft) Alignment.CenterEnd else Alignment.CenterStart,
                ) { Label(place, labelWidth, onOpen) }
            }
        }
    }
}

@Composable
private fun Label(place: Place, width: Dp, onOpen: (Route) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(shape)
            .background(colors.primary.copy(alpha = 0.12f))
            .clickable(role = Role.Button) { onOpen(place.section.route) }
            .heightIn(min = LABEL_HEIGHT)
            .padding(horizontal = LABEL_PADDING, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        val name = text(place.section.title)
        Text(
            name,
            style = fittingStyle(name, MaterialTheme.typography.labelMedium, width - LABEL_PADDING * 2),
            color = colors.primary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A little smaller if a long word, as in German, would otherwise break in the middle. */
@Composable
private fun fittingStyle(name: String, style: TextStyle, width: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val pixels = with(LocalDensity.current) { width.roundToPx() }.coerceAtLeast(1)
    return remember(measurer, name, style, pixels) {
        val sizes = SCALES.map { style.copy(fontSize = style.fontSize * it) }
        sizes.firstOrNull { size ->
            val lines = measurer.measure(name, size, maxLines = 2, constraints = Constraints(maxWidth = pixels))
            val isWhole = (0 until lines.lineCount - 1).all { name[lines.getLineEnd(it) - 1].let { end -> end.isWhitespace() || end == '-' } }
            isWhole && !lines.hasVisualOverflow
        } ?: sizes.last()
    }
}

@Composable
private fun SmallPhone(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val s = ultimateSettings()
    val hasDock = s.isHotseatEnabled.asState().value
    val hasSearch = s.hasDockSearch.asState().value
    val hasPanel = s.sideDock.asState().value
    val icons = listOf(colors.primaryContainer, colors.tertiaryContainer, colors.secondaryContainer)
    Box(modifier.border(3.dp, colors.onSurface.copy(alpha = 0.75f), shape).padding(3.dp).clip(RoundedCornerShape(15.dp))) {
        // What's on it is white, so the wallpaper can't be white too. It would be with black and white in dark mode
        val wallpaper = listOf(colors.primary, colors.tertiary).map { if (it == Color.White) colors.outline else it }
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(wallpaper)))
        Image(rememberDrawablePainter(rememberWallpaper()), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Canvas(Modifier.fillMaxSize()) {
            // At a glance
            bar(0.10f, 0.105f, 0.36f, 0.022f, 0.95f)
            bar(0.10f, 0.142f, 0.24f, 0.016f, 0.7f)
            // A widget
            block(0.10f, 0.205f, 0.80f, 0.17f, 0.35f)
            bar(0.17f, 0.245f, 0.26f, 0.03f, 0.95f)
            bar(0.17f, 0.30f, 0.44f, 0.018f, 0.75f)
            // Icons and a folder
            val icon = size.width * ICON
            for (row in 0..1) {
                for (column in 0..3) {
                    val place = Offset(size.width * (0.10f + column * 0.2133f), size.height * (0.435f + row * 0.115f))
                    if (row == 1 && column == 3) folder(place, icon, icons) else icon(place, icon, icons[(row * 4 + column) % 3])
                }
            }
            repeat(3) { drawCircle(Color.White, size.width * 0.012f, Offset(size.width * (0.45f + it * 0.05f), size.height * 0.74f), alpha = if (it == 0) 1f else 0.5f) }
            if (hasDock) {
                block(0.05f, if (hasSearch) 0.775f else 0.855f, 0.90f, if (hasSearch) 0.195f else 0.115f, 0.28f)
                if (hasSearch) bar(0.10f, 0.797f, 0.80f, 0.045f, 0.92f)
                repeat(4) { icon(Offset(size.width * (0.10f + it * 0.2133f), size.height * 0.873f), icon, icons[(it + 1) % 3]) }
            }
            bar(0.965f, 0.43f, 0.02f, 0.09f, if (hasPanel) 1f else 0.45f)
        }
    }
}

private fun DrawScope.bar(x: Float, y: Float, width: Float, height: Float, alpha: Float) {
    val area = Size(size.width * width, size.height * height)
    drawRoundRect(Color.White, Offset(size.width * x, size.height * y), area, CornerRadius(minOf(area.width, area.height) / 2), alpha = alpha)
}

private fun DrawScope.block(x: Float, y: Float, width: Float, height: Float, alpha: Float) = drawRoundRect(Color.White, Offset(size.width * x, size.height * y), Size(size.width * width, size.height * height), CornerRadius(size.width * 0.08f), alpha = alpha)

private fun DrawScope.icon(place: Offset, side: Float, color: Color) = drawRoundRect(color, place, Size(side, side), CornerRadius(side * 0.32f))

private fun DrawScope.folder(place: Offset, side: Float, colors: List<Color>) {
    drawRoundRect(Color.White, place, Size(side, side), CornerRadius(side * 0.32f), alpha = 0.55f)
    repeat(4) {
        val small = side * 0.28f
        val offset = Offset(place.x + side * (0.17f + 0.38f * (it % 2)), place.y + side * (0.17f + 0.38f * (it / 2)))
        drawRoundRect(colors[it % 3], offset, Size(small, small), CornerRadius(small * 0.32f))
    }
}

private val HEIGHT = 252.dp
private val PHONE_WIDTH = 122.dp
private val LABEL_PADDING = 8.dp
private val SCALES = listOf(1f, 0.95f, 0.9f, 0.85f, 0.8f)
private val LABEL_HEIGHT = 40.dp
private val NARROW = 340.dp

/** Between a name and the phone. */
private val LINE = 14.dp
private const val ICON = 0.16f

package app.ultimatelauncher.settings.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.launcher3.R
import kotlin.math.roundToInt

/** The part of the screen that a preview may cover for good. There has to be enough room for the settings on small phones. */
private const val MOST_COVERED = 0.2f

/** What scrolls behind the preview fades out. */
private val FADE = 12.dp

/**
 * Where a preview is while its page scrolls. It keeps its place in the page. Once that would go behind the title of the
 * screen, it stays there and gets smaller, until it only covers [least] pixels.
 */
@Stable
internal class PinnedPlace(private val scroll: ScrollState) {
    /** Where it starts in the page, with its title. */
    var top by mutableIntStateOf(Int.MAX_VALUE)
    var titleHeight by mutableIntStateOf(0)

    /** Null if there's not enough height on the screen, so that it scrolls away like everything else. */
    var least: Int? = null

    var fullHeight = 0
        private set
    private var coordinates: LayoutCoordinates? = null

    /** How far the page has scrolled since the preview stays at the top. Its title still scrolls away. */
    private val distance get() = if (least == null || top == Int.MAX_VALUE) 0 else (scroll.value - top - titleHeight).coerceAtLeast(0)

    /** How far it is below its place in the page. */
    val offset get() = distance

    /** What it covers at the top when the page has scrolled far enough. */
    val covered get() = if (coordinates?.isAttached == true) least?.coerceAtMost(fullHeight) ?: 0 else 0

    /** How high it is now if it's [full] pixels high in the page. */
    fun fit(full: Int): Int {
        fullHeight = full
        val least = least ?: return full
        return (full - distance).coerceAtLeast(least.coerceAtMost(full))
    }

    fun onPlaced(place: LayoutCoordinates, content: LayoutCoordinates?) {
        coordinates = place
        if (content?.isAttached == true) top = content.localPositionOf(place).y.roundToInt()
    }
}

/** Shows the preview of a page, so that one sees every change on it. */
@Composable
internal fun PinnedPreview(group: Group, place: PinnedPlace, getContent: () -> LayoutCoordinates?) {
    val height = LocalConfiguration.current.screenHeightDp
    place.least = if (height < LOW) null else with(LocalDensity.current) { (height * MOST_COVERED).dp.roundToPx() }
    val background = MaterialTheme.colorScheme.background
    AnimatedVisibility(
        visible = group.isVisible?.invoke() ?: true,
        modifier = Modifier
            .zIndex(1f)
            .onPlaced { place.onPlaced(it, getContent()) }
            .stayAtTop(place)
            .drawBehind { drawBackground(background) }
            // Otherwise a tap would go to the settings behind it
            .pointerInput(Unit) { },
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column {
            Box(Modifier.onSizeChanged { place.titleHeight = it.height }) { GroupTitle(text(R.string.preview_label)) }
            Box(Modifier.shrink(place)) { group.items.forEach { it.content() } }
        }
    }
}

private fun DrawScope.drawBackground(color: Color) {
    drawRect(color)
    drawRect(Brush.verticalGradient(listOf(color, color.copy(alpha = 0f)), size.height, size.height + FADE.toPx()), Offset(0f, size.height), Size(size.width, FADE.toPx()))
}

/** In the page it's always as high as at first, so the settings below it don't move by themselves. */
private fun Modifier.stayAtTop(place: PinnedPlace) = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    val missing = place.fullHeight - place.fit(place.fullHeight)
    layout(content.width, content.height + missing) { content.place(0, place.offset) }
}

private fun Modifier.shrink(place: PinnedPlace) = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    val height = place.fit(content.height)
    val scale = if (content.height == 0) 1f else height / content.height.toFloat()
    layout(content.width, height) {
        content.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0.5f, 0f)
        }
    }
}

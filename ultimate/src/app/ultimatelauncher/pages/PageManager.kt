package app.ultimatelauncher.pages

import android.graphics.Rect
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.android.launcher3.R
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

private const val COLUMNS = 3
private const val UNDO_TIME_MS = 6_000L
private val PAGE_SHAPE = RoundedCornerShape(20.dp)
private val PAGE_COLOR = Color.White.copy(alpha = 0.14f)

@Composable
fun PageManager(
    state: PageManagerState,
    insets: Rect,
    onOpen: (ManagedPage) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()
    // The pages come first in the grid, so its positions are the same as in the list
    val reorderState = rememberReorderableLazyGridState(gridState) { from, to ->
        state.move(from.index, to.index)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    val padding = with(LocalDensity.current) {
        PaddingValues(top = insets.top.toDp(), bottom = insets.bottom.toDp(), start = insets.left.toDp(), end = insets.right.toDp())
    }
    Column(modifier = modifier.fillMaxSize().padding(padding)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = stringResource(R.string.pages_label), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text(
                    text = stringResource(R.string.pages_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
            Button(onClick = onDone) { Text(text = stringResource(R.string.pages_done)) }
        }
        Box(modifier = Modifier.weight(1f)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = gridState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(state.visible, key = { _, page -> page.key }) { index, page ->
                    ReorderableItem(reorderState, key = page.key) { isDragging ->
                        PageCard(
                            state = state,
                            page = page,
                            number = index + 1,
                            isDragging = isDragging,
                            onClick = { onOpen(page) },
                            onMove = { state.move(index, index + it) },
                            modifier = Modifier.longPressDraggableHandle(
                                onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                            ),
                        )
                    }
                }
                item(key = "add") {
                    AddCard(ratio = state.pageRatio, onClick = state::add, modifier = Modifier.animateItem())
                }
                if (state.hidden.isNotEmpty()) {
                    item(key = "hidden", span = { GridItemSpan(maxLineSpan) }) {
                        Column(modifier = Modifier.padding(start = 8.dp, top = 16.dp).animateItem()) {
                            Text(
                                text = stringResource(R.string.pages_hidden),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                            )
                            Text(
                                text = stringResource(R.string.pages_hidden_description),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                    items(state.hidden, key = { it.key }) { page ->
                        HiddenPageCard(state, page, modifier = Modifier.animateItem())
                    }
                }
            }
            UndoBar(state, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }
}

@Composable
private fun PageCard(
    state: PageManagerState,
    page: ManagedPage,
    number: Int,
    isDragging: Boolean,
    onClick: () -> Unit,
    onMove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(if (isDragging) 1.06f else 1f, label = "scale")
    val isHome = state.home == page
    val borderColor by animateColorAsState(if (isHome) MaterialTheme.colorScheme.primary else Color.Transparent, label = "border")
    val label = stringResource(if (isHome) R.string.pages_number_home else R.string.pages_number, number)
    val moveBack = stringResource(R.string.pages_move_back)
    val moveForward = stringResource(R.string.pages_move_forward)
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(PAGE_SHAPE)
            .background(PAGE_COLOR)
            .border(2.dp, borderColor, PAGE_SHAPE)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                customActions = buildList {
                    if (number > 1) {
                        add(
                            CustomAccessibilityAction(moveBack) {
                                onMove(-1)
                                true
                            },
                        )
                    }
                    if (number < state.visible.size) {
                        add(
                            CustomAccessibilityAction(moveForward) {
                                onMove(1)
                                true
                            },
                        )
                    }
                }
            },
    ) {
        PagePicture(page.content, state.pageRatio, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            CardButton(
                onClick = { state.makeHome(page) },
                tint = if (isHome) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f),
            ) { tint, buttonModifier ->
                Icon(Icons.Rounded.Home, stringResource(if (isHome) R.string.pages_is_home else R.string.pages_make_home), buttonModifier, tint)
            }
            RemoveButton(state, page, onRemove = state::hide) { tint, buttonModifier ->
                Icon(painterResource(R.drawable.ic_visibility_off), stringResource(R.string.pages_hide), buttonModifier, tint)
            }
            RemoveButton(state, page, onRemove = state::delete) { tint, buttonModifier ->
                Icon(Icons.Rounded.Delete, stringResource(R.string.pages_delete), buttonModifier, tint)
            }
        }
    }
}

@Composable
private fun HiddenPageCard(state: PageManagerState, page: ManagedPage, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.pages_show)
    Column(
        modifier = modifier
            .clip(PAGE_SHAPE)
            .background(PAGE_COLOR)
            .clickable { state.show(page) }
            .semantics { contentDescription = label },
    ) {
        PagePicture(page.content, state.pageRatio, Modifier.fillMaxWidth().graphicsLayer { alpha = 0.55f })
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            CardButton(onClick = { state.show(page) }) { tint, buttonModifier ->
                Icon(painterResource(R.drawable.ic_visibility), label, buttonModifier, tint)
            }
            RemoveButton(state, page, onRemove = state::delete) { tint, buttonModifier ->
                Icon(Icons.Rounded.Delete, stringResource(R.string.pages_delete), buttonModifier, tint)
            }
        }
    }
}

internal val PICTURE_PADDING = 6.dp

/** Draws the icons and widgets of a page themselves, so the picture is always sharp. It's drawn again when the [version] changes. */
@Composable
internal fun PagePicture(content: ViewGroup?, ratio: Float, modifier: Modifier = Modifier, version: () -> Int = { 0 }) {
    Canvas(modifier = modifier.padding(PICTURE_PADDING).aspectRatio(ratio)) {
        version()
        if (content == null || content.width == 0) return@Canvas
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            val scale = size.width / content.width
            canvas.save()
            canvas.scale(scale, scale)
            content.draw(canvas)
            canvas.restore()
        }
    }
}

@Composable
private fun AddCard(ratio: Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.pages_add)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(PAGE_SHAPE)
            .border(2.dp, Color.White.copy(alpha = 0.3f), PAGE_SHAPE)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(6.dp)
            .aspectRatio(ratio),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = Color.White, textAlign = TextAlign.Center)
        }
    }
}

/** A button that explains why a page has to stay, instead of doing nothing. */
@Composable
private fun RemoveButton(
    state: PageManagerState,
    page: ManagedPage,
    onRemove: (ManagedPage) -> Unit,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    val context = LocalContext.current
    CardButton(
        onClick = {
            if (state.canRemove(page)) {
                onRemove(page)
            } else {
                val reason = if (state.holdsAtAGlance(page)) R.string.pages_at_a_glance else R.string.pages_last
                Toast.makeText(context, reason, Toast.LENGTH_LONG).show()
            }
        },
        tint = Color.White.copy(alpha = if (state.canRemove(page)) 0.9f else 0.3f),
        icon = icon,
    )
}

@Composable
private fun CardButton(onClick: () -> Unit, tint: Color = Color.White.copy(alpha = 0.9f), icon: @Composable (Color, Modifier) -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(width = 34.dp, height = 44.dp).clip(CircleShape)) {
        icon(tint, Modifier.size(20.dp))
    }
}

@Composable
private fun UndoBar(state: PageManagerState, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = state.canUndo, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        LaunchedEffect(state.hidden.size + state.visible.size) {
            delay(UNDO_TIME_MS)
            state.forgetUndo()
        }
        Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = CircleShape) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 8.dp)) {
                Text(text = stringResource(R.string.pages_deleted), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = state::undoDelete) {
                    Text(text = stringResource(R.string.undo), color = MaterialTheme.colorScheme.inversePrimary)
                }
            }
        }
    }
}

package app.ultimatelauncher.settings.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.launcher3.R
import com.google.android.msdl.data.model.MSDLToken
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.launch

/** Rows that can be dragged into another order. Each [row] has to show the handle that it gets. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun <T> ReorderGroup(
    items: List<T>,
    key: (T) -> Any,
    onReorder: (List<T>) -> Unit,
    title: String? = null,
    footer: String? = null,
    canMove: (T) -> Boolean = { true },
    row: @Composable (item: T, handle: @Composable () -> Unit) -> Unit,
) {
    var order by remember(items) { mutableStateOf(items) }
    var dragged by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    val gap = with(LocalDensity.current) { 1.dp.toPx() }
    val scope = rememberCoroutineScope()
    val vibrate = rememberVibration()
    val currentOnReorder by rememberUpdatedState(onReorder)

    fun move(item: Any, by: Int): Boolean {
        val from = order.indexOfFirst { key(it) == item }
        val to = from + by
        if (from < 0 || to !in order.indices || !canMove(order[to])) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    fun drag(item: Any, amount: Float) {
        offset += amount
        val by = sign(offset).toInt()
        val next = order.getOrNull(order.indexOfFirst { key(it) == item } + by) ?: return
        val distance = (heights[key(next)] ?: return) + gap
        if (abs(offset) > distance / 2 && move(item, by)) {
            offset -= by * distance
            vibrate(MSDLToken.DRAG_INDICATOR_DISCRETE)
        }
    }

    fun drop() {
        if (order != items) currentOnReorder(order)
        scope.launch {
            animate(offset, 0f) { value, _ -> offset = value }
            dragged = null
        }
    }

    CardGroup(title = title, footer = footer) {
        LookaheadScope {
            order.forEach { item ->
                val id = key(item)
                key(id) {
                    val isDragged = dragged == id
                    val isMovable = canMove(item)
                    val actions = listOf(R.string.move_up to -1, R.string.move_down to 1).map { (label, by) ->
                        CustomAccessibilityAction(text(label)) { move(id, by).also { if (it) currentOnReorder(order) } }
                    }
                    Box(
                        Modifier
                            .zIndex(if (isDragged) 1f else 0f)
                            .then(if (isDragged) Modifier else Modifier.animateBounds(this@LookaheadScope))
                            .onSizeChanged { heights[id] = it.height }
                            .graphicsLayer { translationY = if (dragged == id) offset else 0f }
                            .then(if (isDragged) Modifier.shadow(8.dp, MaterialTheme.shapes.large) else Modifier)
                            .semantics { if (isMovable) customActions = actions },
                    ) {
                        row(item) {
                            if (isMovable) {
                                Handle(
                                    Modifier.pointerInput(id) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                offset = 0f
                                                dragged = id
                                                vibrate(MSDLToken.LONG_PRESS)
                                            },
                                            onDragEnd = ::drop,
                                            onDragCancel = ::drop,
                                        ) { change, amount ->
                                            change.consume()
                                            drag(id, amount)
                                        }
                                    },
                                )
                            } else {
                                Box(Modifier.size(HANDLE_SIZE))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Handle(modifier: Modifier = Modifier) = Box(modifier.size(HANDLE_SIZE), Alignment.Center) {
    Icon(Icons.Rounded.DragHandle, text(R.string.drag_to_move), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val HANDLE_SIZE = 40.dp

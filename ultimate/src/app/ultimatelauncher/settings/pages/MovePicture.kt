package app.ultimatelauncher.settings.pages

import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.ultimatelauncher.gestures.Action
import app.ultimatelauncher.gestures.SimpleAction
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R

/** A touch on the home screen. It goes from [from] to [to], from 0 at the top of the screen to 1. */
internal enum class Move(val from: Float, val to: Float) {
    UP_FROM_EDGE(0.97f, 0.45f),
    UP(0.7f, 0.25f),
    DOWN(0.25f, 0.7f),
    HOLD(0.42f, 0.42f),

    /** On the first icon of the dock. */
    HOLD_ICON(0.845f, 0.845f),
}

private const val DURATION = 2200

/** A small phone with a finger that shows the [move], again and again. */
@Composable
internal fun MovePicture(move: Move, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // First the finger comes, then it moves, and then it goes away
    val animated by rememberInfiniteTransition(label = "move").animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = DURATION
                0f at 300
                1f at 600 using FastOutSlowInEasing
                2f at 1350
                3f at 1700
            },
            RepeatMode.Restart,
        ),
        label = "time",
    )
    // Without animations, the finger stays where it ends up
    val isMoving = remember { ValueAnimator.areAnimatorsEnabled() } && !ultimateSettings().lessMotion.asState().value
    Canvas(modifier.size(36.dp, 64.dp)) {
        val time = if (isMoving) animated else 2f
        val line = 2.dp.toPx()
        drawRoundRect(colors.onSurface.copy(alpha = 0.6f), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(8.dp.toPx()), Stroke(line))
        val icon = size.width * 0.15f
        repeat(4) { column ->
            val isHeld = move == Move.HOLD_ICON && column == 0
            drawRoundRect(if (isHeld) colors.primary else colors.onSurface.copy(alpha = 0.3f), Offset(size.width * (0.14f + column * 0.193f), size.height * 0.81f), Size(icon, icon), CornerRadius(icon * 0.3f))
        }
        val isHold = move.from == move.to
        val x = size.width * if (move == Move.HOLD_ICON) 0.215f else 0.5f
        val y = size.height * lerp(move.from, move.to, (time - 1).coerceIn(0f, 1f))
        val visible = if (time < 1) time else (3 - time).coerceIn(0f, 1f)
        if (isHold) {
            // A ring that grows while the finger stays
            drawCircle(colors.primary, 4.dp.toPx() + 8.dp.toPx() * (time - 1).coerceIn(0f, 1f), Offset(x, y), alpha = 0.3f * visible)
        } else {
            drawLine(colors.primary, Offset(x, size.height * move.from), Offset(x, y), 4.dp.toPx(), StrokeCap.Round, alpha = 0.35f * visible)
        }
        drawCircle(colors.primary, 5.dp.toPx(), Offset(x, y), alpha = visible)
    }
}

/** What the launcher does with the most important touches, as they're set now. */
@Composable
internal fun MoveRows() {
    val context = LocalContext.current
    val s = ultimateSettings()

    @Composable
    fun Swipe(move: Move, title: Int, setting: Setting<Action>) {
        val action by setting.asState()
        if (action != SimpleAction.NOTHING) MoveRow(move, text(title), action.getLabel(context))
    }
    Swipe(Move.UP_FROM_EDGE, R.string.gesture_bottom_edge_swipe, s.bottomEdgeAction)
    Swipe(Move.UP, R.string.welcome_move_up, s.swipeUpAction)
    Swipe(Move.DOWN, R.string.multi_finger_swipe_down, s.swipeDownAction)
    MoveRow(Move.HOLD, text(R.string.welcome_move_hold), text(R.string.welcome_move_hold_description))
    MoveRow(Move.HOLD_ICON, text(R.string.welcome_move_icon), text(R.string.welcome_move_icon_description))
}

@Composable
private fun MoveRow(move: Move, title: String, result: String) = SettingRow(title, summary = result, start = { MovePicture(move) })

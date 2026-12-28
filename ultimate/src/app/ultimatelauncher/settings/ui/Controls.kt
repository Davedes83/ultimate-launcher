package app.ultimatelauncher.settings.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.launcher3.R

/** Only shows whether something is on. The row that it's in reacts to touches. */
@Composable
fun Toggle(isOn: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val track by animateColorAsState(if (isOn) colors.primary else colors.onSurface.copy(alpha = 0.16f))
    val thumb by animateColorAsState(if (isOn) colors.onPrimary else colors.surfaceBright)
    val place by animateDpAsState(if (isOn) 23.dp else 3.dp)
    Box(modifier.size(width = 48.dp, height = 28.dp).background(track, RoundedCornerShape(10.dp))) {
        Box(Modifier.offset(place, 3.dp).size(22.dp).shadow(1.dp, RoundedCornerShape(7.dp)).background(thumb, RoundedCornerShape(7.dp)), Alignment.Center) {
            // It can be told apart without its color
            Box(Modifier.size(width = 3.dp, height = 10.dp).background(if (isOn) colors.primary else Color.Transparent, CircleShape))
        }
    }
}

/** What is chosen for a setting. With [canOpen], there's a menu with the others. */
@Composable
internal fun ValueLabel(text: String, canOpen: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.primary.copy(alpha = 0.12f))
            .padding(start = 12.dp, end = if (canOpen) 6.dp else 12.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (canOpen) Icon(Icons.Rounded.UnfoldMore, null, Modifier.size(18.dp), colors.primary)
    }
}

/** The widest that something at the end of a row can be, so that the text next to it stays readable. */
internal fun Modifier.asEndOfRow() = widthIn(max = 148.dp)

/** A slider with a button on each side for one step. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StepSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onMove: (Float) -> Unit,
    onRelease: () -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
) {
    val touches = remember { MutableInteractionSource() }
    val isHeld = touches.collectIsDraggedAsState().value || touches.collectIsPressedAsState().value
    val thumbSize by animateDpAsState(if (isHeld) 26.dp else 20.dp)
    val colors = MaterialTheme.colorScheme
    val rest = colors.onSurface.copy(alpha = 0.12f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val state = remember(range.start, range.endInclusive) { SliderState(value, trackRange = range) }
    state.value = value
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(Icons.Rounded.Remove, R.string.settings_step_less, isEnabled && value > range.start) { onStep(-1) }
        Slider(
            state = state,
            onValueChange = onMove,
            onValueChangeFinished = onRelease,
            enabled = isEnabled,
            interactionSource = touches,
            modifier = modifier.weight(1f),
            thumb = {
                Box(Modifier.size(width = 20.dp, height = 28.dp), Alignment.Center) {
                    Box(Modifier.size(width = 14.dp, height = thumbSize).shadow(2.dp, RoundedCornerShape(5.dp)).background(colors.primary, RoundedCornerShape(5.dp)))
                }
            },
            track = {
                Box(
                    Modifier.fillMaxWidth().height(8.dp).drawBehind {
                        val corners = CornerRadius(size.height / 2)
                        val length = range.endInclusive - range.start
                        val share = if (length <= 0f) 0f else ((state.value - range.start) / length).coerceIn(0f, 1f)
                        drawRoundRect(rest, cornerRadius = corners)
                        val width = size.width * share
                        drawRoundRect(colors.primary, Offset(if (isRtl) size.width - width else 0f, 0f), Size(width, size.height), corners)
                    },
                )
            },
        )
        StepButton(Icons.Rounded.Add, R.string.settings_step_more, isEnabled && value < range.endInclusive) { onStep(1) }
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: Int, isEnabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(isEnabled, role = Role.Button, onClick = onClick), Alignment.Center) {
        Icon(icon, text(label), Modifier.size(20.dp), if (isEnabled) colors.onSurfaceVariant else colors.onSurfaceVariant.copy(alpha = 0.35f))
    }
}

/** The color and the thin line around a card. */
@Composable
internal fun Modifier.card(tint: Color = Color.Transparent, corners: Int = 22): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(corners.dp)
    return clip(shape).background(tint.compositeOver(colors.surfaceContainer)).border(1.dp, colors.onSurface.copy(alpha = 0.07f), shape)
}

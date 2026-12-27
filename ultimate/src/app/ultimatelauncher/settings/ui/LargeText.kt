package app.ultimatelauncher.settings.ui

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp

/** From this size on, two texts next to each other don't leave enough room for each other. */
private const val LARGE = 1.3f

/** Whether the user has set much larger texts in the settings of the phone. */
@Composable
internal fun hasLargeText() = LocalDensity.current.fontScale > LARGE

/** For something with a text in it, so that the text still fits if it's large. */
@Composable
internal fun Dp.growWithText(most: Float = 2f) = this * LocalDensity.current.fontScale.coerceIn(1f, most)

/** Screen readers would read all icons of a preview, but nobody can use them there. */
internal fun Modifier.hideFromReaders() = clearAndSetSemantics { }

/** The same for a view, which has its own parts for screen readers. */
internal fun <T : View> T.hideFromReaders(): T = apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS }

package app.ultimatelauncher.settings.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.grid.HomeGrid
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.HomeScreenPreview
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.InvariantDeviceProfile

/** The lower part of the home screen as it is with the settings now. */
@Composable
internal fun DockPreview() {
    val context = LocalContext.current
    val s = ultimateSettings()
    // It's drawn once, so it has to be made again after a change
    val look = listOf(
        s.isHotseatEnabled, s.hasDockSearch, s.hasTwoSearchParts, s.firstSearchTarget, s.secondSearchTarget, s.firstSearchShare, s.showSearchNames, s.dockSearchStyle, s.dockSearchGlass.tone, s.dockSearchGlass.transparency, s.dockGlass.tone, s.dockGlass.transparency, s.hotseatColumns, s.hotseatColumnsUnfolded, s.hotseatRows, s.dockPages, s.themedHotseatQsb, s.hotseatQsbCornerRadius,
        s.hotseatQsbAlpha, s.hotseatQsbStrokeWidth, s.hotseatBottomFactor, s.strokeColorStyle, s.enableLabelInDock, s.hotseatBG, s.hotseatBGAlpha,
        s.hotseatBGHorizontalInsetLeft, s.hotseatBGVerticalInsetTop, s.hotseatBGHorizontalInsetRight, s.hotseatBGVerticalInsetBottom, s.pageIndicatorHeightFactor, s.dockSideSpace,
        s.hotseatBackgroundColor, s.dockStyle, s.dockPictureVersion, s.dockShadow, s.hotseatBackgroundCornerRadius,
    ).map { it.asState().value }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        key(look) {
            val profile = remember { InvariantDeviceProfile(context, HomeGrid.of(s), null) }
            HomeScreenPreview(profile, Modifier.padding(horizontal = 16.dp), part = if (s.hotseatRows.value >= 2) 0.4f else 0.3f)
        }
    }
}

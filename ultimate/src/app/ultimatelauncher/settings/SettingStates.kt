package app.ultimatelauncher.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.launcher3.InvariantDeviceProfile

@Composable
fun ultimateSettings() = UltimateSettings.get(LocalContext.current)

@Composable
fun <T> Setting<T>.asState(): State<T> = flow.collectAsStateWithLifecycle()

@Composable
fun GridSetting.asState(): State<Int> {
    val grid = InvariantDeviceProfile.INSTANCE.get(LocalContext.current).closestProfile
    return remember(this, grid) { getFlow(grid) }.collectAsStateWithLifecycle(get(grid))
}

package app.ultimatelauncher.gestures

import android.content.ContentResolver
import android.content.Intent
import android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS
import android.provider.Settings.System
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.ultimatelauncher.home.HomeActivity
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
import com.android.launcher3.R
import kotlin.math.pow
import kotlin.math.roundToInt

/** A slider for the brightness of the screen. */
object BrightnessSheet {
    fun show(launcher: HomeActivity) {
        if (System.canWrite(launcher)) {
            HomeSheet.show(launcher) { BrightnessContent() }
        } else {
            PermissionSheet.show(
                launcher,
                title = launcher.getString(R.string.action_brightness),
                texts = listOf(launcher.getString(R.string.action_brightness_permission)),
                settings = Intent(ACTION_MANAGE_WRITE_SETTINGS, "package:${launcher.packageName}".toUri()),
            )
        }
    }
}

@Composable
private fun BrightnessContent() {
    val resolver = LocalContext.current.contentResolver
    var brightness by remember { mutableFloatStateOf(resolver.brightness) }
    var isAutomatic by remember { mutableStateOf(resolver.isBrightnessAutomatic) }
    val label = text(R.string.action_brightness)
    SheetBody(label) {
        Row(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_brightness), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = brightness,
                onValueChange = {
                    brightness = it
                    resolver.brightness = it
                },
                modifier = Modifier.semantics { contentDescription = label },
            )
        }
        CardGroup(Modifier.padding(top = 12.dp)) {
            SwitchRow(
                title = text(R.string.action_brightness_automatic),
                isOn = isAutomatic,
                onChange = {
                    isAutomatic = it
                    resolver.isBrightnessAutomatic = it
                },
            )
        }
    }
}

// Eyes see a step from 10 to 20 as clearly as one from 100 to 200, so the slider isn't linear
private const val GAMMA = 2.2f
private const val MAX_BRIGHTNESS = 255

private var ContentResolver.brightness: Float
    get() = (System.getInt(this, System.SCREEN_BRIGHTNESS, MAX_BRIGHTNESS / 2) / MAX_BRIGHTNESS.toFloat())
        .coerceIn(0f, 1f)
        .pow(1 / GAMMA)
    set(value) {
        System.putInt(this, System.SCREEN_BRIGHTNESS, (value.pow(GAMMA) * MAX_BRIGHTNESS).roundToInt().coerceAtLeast(1))
    }

private var ContentResolver.isBrightnessAutomatic: Boolean
    get() = System.getInt(this, System.SCREEN_BRIGHTNESS_MODE, 0) == System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    set(value) {
        System.putInt(
            this,
            System.SCREEN_BRIGHTNESS_MODE,
            if (value) System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
    }

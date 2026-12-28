package app.ultimatelauncher.settings.pages

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.ultimatelauncher.icons.IconPacks
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.HomeScreenPreview
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.RadioRow
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.SliderRow
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.openWebsite
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun IconPackPage() {
    val s = ultimateSettings()
    val context = LocalContext.current
    val chosen by s.iconPackPackage.asState()
    val packs = rememberIconPacks { findInstalled() }.orEmpty()
    PageFrame(text(R.string.icon_pack)) {
        PreviewOf(chosen, s.useIconPackFrame.asState().value, s.packSymbolSize.asState().value)
        CardGroup {
            RadioRow(text(R.string.system_icons), chosen.isEmpty(), { s.iconPackPackage.set("") })
            packs.forEach { pack ->
                RadioRow(pack.label, chosen == pack.packageName, { s.iconPackPackage.set(pack.packageName) }, end = { PackPicture(pack) })
            }
            SettingRow(
                title = text(R.string.get_more_icon_packs),
                start = { Icon(Icons.Rounded.Storefront, null, tint = MaterialTheme.colorScheme.primary) },
                onClick = { searchForIconPacks(context) },
            )
        }
        val hasSymbols by produceState(false, chosen) {
            value = withContext(Dispatchers.IO) { IconPacks.INSTANCE.get(context)[chosen]?.hasSymbols == true }
        }
        if (hasSymbols) {
            CardGroup {
                SliderRow(
                    title = text(R.string.icon_pack_symbol_size),
                    value = s.packSymbolSize.asState().value,
                    range = 0.6f..1.6f,
                    step = 0.05f,
                    unit = SliderUnit.FACTOR,
                    onChange = s.packSymbolSize::set,
                    summary = text(R.string.icon_pack_symbol_size_description),
                    onReset = s.packSymbolSize::reset,
                )
            }
        }
        val hasFrame by produceState(false, chosen) {
            value = withContext(Dispatchers.IO) { IconPacks.INSTANCE.get(context)[chosen]?.frame != null }
        }
        if (hasFrame) {
            CardGroup { SwitchRow(s.useIconPackFrame, text(R.string.icon_pack_frame_label), summary = text(R.string.icon_pack_frame_description)) }
        }
    }
}

/** The home screen with the icons as they are now. It's made again when one of the [changes] is another one. */
@Composable
internal fun PreviewOf(vararg changes: Any?) {
    val context = LocalContext.current
    Box(Modifier.fillMaxWidth().height(320.dp).padding(horizontal = 16.dp), Alignment.Center) {
        key(changes.toList()) { HomeScreenPreview(InvariantDeviceProfile.INSTANCE.get(context)) }
    }
}

@Composable
internal fun PackPicture(pack: IconPacks.Installed, modifier: Modifier = Modifier) = Image(rememberDrawablePainter(pack.icon), null, modifier.size(40.dp))

/** Null until they're found. The user can install one and come back. */
@Composable
internal fun rememberIconPacks(find: IconPacks.() -> List<IconPacks.Installed>): List<IconPacks.Installed>? {
    val context = LocalContext.current
    var visits by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        visits++
        onPauseOrDispose { }
    }
    return produceState<List<IconPacks.Installed>?>(null, visits) {
        value = withContext(Dispatchers.IO) { IconPacks.INSTANCE.get(context).find() }
    }.value
}

private fun searchForIconPacks(context: Context) {
    val search = "q=icon+pack&c=apps"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, "market://search?$search".toUri()))
    } catch (_: ActivityNotFoundException) {
        context.openWebsite("https://play.google.com/store/search?$search")
    }
}

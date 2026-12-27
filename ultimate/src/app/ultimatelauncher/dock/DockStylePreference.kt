package app.ultimatelauncher.dock

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.colors.Palettes
import app.ultimatelauncher.folder.PictureChoice
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.pages.GlassPictures
import app.ultimatelauncher.settings.pages.rememberGlassPictures
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ultimateSettings
import app.ultimatelauncher.theme.isThemeDark
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lets the user choose the look of the dock, and the picture for it. */
@Composable
fun DockStylePreference(selected: DockStyle, onSelect: (DockStyle) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val glass = rememberGlassPictures(ultimateSettings().dockGlass)
    val s = ultimateSettings()
    val isDark = isThemeDark()
    val palette = Palettes.get(context).get(s.accentColor.asState().value, s.colorStyle.asState().value)
    val painters = remember(density, palette, isDark) { DockStyle.entries.associateWith { DockPainter(it, density, it.getColors(palette, isDark)) } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picture ->
        if (picture != null) {
            scope.launch {
                if (withContext(Dispatchers.IO) { DockPicture.save(context, picture) }) {
                    // Also shows the new picture if this look was already chosen
                    onSelect(DockStyle.PICTURE)
                } else {
                    Toast.makeText(context, R.string.dock_picture_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val choosePicture = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    Column(modifier = modifier) {
        PictureChoice(
            label = stringResource(R.string.dock_style),
            options = DockStyle.entries,
            selected = selected,
            onSelect = { if (it == DockStyle.PICTURE && !DockPicture.exists(context)) choosePicture() else onSelect(it) },
            getLabel = { stringResource(it.label) },
        ) { style, colors ->
            drawDock(style, painters.getValue(style), glass, colors)
        }
        if (selected == DockStyle.PICTURE) {
            SettingRow(
                title = stringResource(R.string.dock_choose_picture),
                onClick = choosePicture,
            )
        }
    }
}

/** A small dock with three icons on it. */
private fun DrawScope.drawDock(style: DockStyle, painter: DockPainter, glass: GlassPictures, colors: List<Color>) {
    style.glass?.let { return glass.drawDock(this, it) }
    val icon = size.width * 0.2f
    val area = android.graphics.RectF(0f, size.height * 0.28f, size.width, size.height * 0.72f)
    when (style) {
        DockStyle.COLOR -> drawRoundRect(colors[0], Offset(area.left, area.top), Size(area.width(), area.height()), CornerRadius(area.height() * 0.4f))

        DockStyle.PICTURE -> {
            drawRoundRect(colors[3], Offset(area.left, area.top), Size(area.width(), area.height()), CornerRadius(area.height() * 0.4f))
            drawCircle(colors[2], radius = area.height() * 0.5f, center = Offset(size.width * 0.8f, area.top + area.height() * 0.5f), alpha = 0.6f)
        }

        else -> {
            if (style == DockStyle.SHELF) area.set(0f, size.height * 0.52f, size.width, size.height * 0.74f)
            drawIntoCanvas { painter.draw(it.nativeCanvas, area, area.height() * 0.4f, 1f, hasShadow = false) }
        }
    }
    repeat(3) {
        drawRoundRect(
            color = colors[1 + it],
            topLeft = Offset(size.width * (0.14f + it * 0.26f), size.height * 0.5f - icon / 2),
            size = Size(icon, icon),
            cornerRadius = CornerRadius(icon * 0.34f),
        )
    }
}

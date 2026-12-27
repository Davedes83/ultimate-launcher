package app.ultimatelauncher.settings.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.icons.Corner
import app.ultimatelauncher.icons.CornerStyle
import app.ultimatelauncher.icons.Corners
import app.ultimatelauncher.icons.IconShape
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.LinkRow
import app.ultimatelauncher.settings.ui.MoreMenu
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SliderRow
import app.ultimatelauncher.settings.ui.SliderUnit
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.hasLargeText
import app.ultimatelauncher.settings.ui.rememberVibration
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.settings.ultimateSettings
import com.android.launcher3.R
import com.google.android.msdl.data.model.MSDLToken

/** The shape of all icons, or with the other tab the one of folders. */
@Composable
fun ShapePage(startsWithFolders: Boolean) {
    val s = ultimateSettings()
    val context = LocalContext.current
    var isForFolders by rememberSaveable { mutableStateOf(startsWithFolders) }
    val setting = if (isForFolders) s.folderShape else s.iconShape
    val chosen by setting.asState()
    val custom by (if (isForFolders) s.customFolderShape else s.customIconShape).asState()
    val shapes = remember(custom) { listOf(IconShape.ofPhone(context)) + IconShape.all + listOfNotNull(custom?.let(::IconShape)) }

    PageFrame(text(R.string.icon_shape_label)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            listOf(R.string.icons to false, R.string.folders_label to true).forEachIndexed { index, (label, isFolders) ->
                SegmentedButton(isForFolders == isFolders, { isForFolders = isFolders }, SegmentedButtonDefaults.itemShape(index, 2)) { Text(text(label)) }
            }
        }
        PreviewOf(s.iconShape.asState().value, s.folderShape.asState().value)
        Column(Modifier.padding(horizontal = 12.dp)) {
            val columns = if (hasLargeText()) COLUMNS - 1 else COLUMNS
            shapes.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { shape -> ShapeTile(shape, isChosen = shape.key == chosen.key, Modifier.weight(1f)) { setting.set(shape) } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        CardGroup {
            LinkRow(
                title = text(if (custom == null) R.string.own_shape_create else R.string.own_shape_edit),
                to = Route.ShapeEditor(isForFolders),
                end = { Icon(Icons.Rounded.Edit, null) },
            )
        }
    }
}

private const val COLUMNS = 4

@Composable
private fun ShapeTile(shape: IconShape, isChosen: Boolean, modifier: Modifier = Modifier, onChoose: () -> Unit) {
    val vibrate = rememberVibration()
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .padding(4.dp)
            .clip(MaterialTheme.shapes.large)
            .background(if (isChosen) colors.secondaryContainer else Color.Transparent)
            .selectable(isChosen, role = Role.RadioButton) {
                vibrate(MSDLToken.TAP_LOW_EMPHASIS)
                onChoose()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ShapePicture(shape, if (isChosen) colors.primary else colors.onSurfaceVariant)
        Text(
            text = text(if (shape.isCustom) R.string.own_shape else shape.label),
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            minLines = 2,
            maxLines = 2,
            style = MaterialTheme.typography.labelMedium.copy(hyphens = Hyphens.Auto),
            color = if (isChosen) colors.onSecondaryContainer else colors.onSurface,
        )
    }
}

@Composable
internal fun ShapePicture(shape: IconShape, color: Color, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val path = remember(shape) { shape.getPath().asComposePath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 100, this.size.height / 100, pivot = Offset.Zero) { drawPath(path, color) }
    }
}

/** The user makes a shape by changing the corners of a square. */
@Composable
fun ShapeEditorPage(isForFolders: Boolean) {
    val s = ultimateSettings()
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val setting = if (isForFolders) s.customFolderShape else s.customIconShape
    val saved by setting.asState()
    val start = saved ?: (if (isForFolders) s.folderShape else s.iconShape).value.corners ?: Corners(Corner(CornerStyle.ROUND, 1f))
    var text by rememberSaveable { mutableStateOf(start.toString()) }
    val corners = remember(text) { Corners.parse(text) ?: start }
    var isLinked by rememberSaveable { mutableStateOf(start == Corners(start.topLeft)) }

    fun set(new: Corners) {
        text = new.toString()
    }

    PageFrame(
        title = text(R.string.own_shape),
        actions = {
            MoreMenu(
                R.string.own_shape_copy to { copy(context, text) },
                R.string.own_shape_paste to {
                    val pasted = paste(context)
                    if (pasted == null) {
                        Toast.makeText(context, R.string.own_shape_paste_error, Toast.LENGTH_SHORT).show()
                    } else {
                        isLinked = pasted == Corners(pasted.topLeft)
                        set(pasted)
                    }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    setting.set(corners)
                    // It's in use at once, also if the user made the same one before
                    (if (isForFolders) s.folderShape else s.iconShape).set(IconShape(corners))
                    navigation.popBackStack()
                },
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text(text(R.string.action_apply)) }
        },
    ) {
        ShapePicture(IconShape(corners), MaterialTheme.colorScheme.primary, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp), size = 144.dp)
        CardGroup {
            SwitchRow(text(R.string.own_shape_same_corners), isLinked, summary = text(R.string.own_shape_same_corners_description), onChange = {
                isLinked = it
                if (it) set(Corners(corners.topLeft))
            })
        }
        if (isLinked) {
            CornerGroup(null, corners.topLeft) { set(Corners(it)) }
        } else {
            CornerGroup(R.string.custom_icon_shape_top_left, corners.topLeft) { set(corners.copy(topLeft = it)) }
            CornerGroup(R.string.custom_icon_shape_top_right, corners.topRight) { set(corners.copy(topRight = it)) }
            CornerGroup(R.string.custom_icon_shape_bottom_left, corners.bottomLeft) { set(corners.copy(bottomLeft = it)) }
            CornerGroup(R.string.custom_icon_shape_bottom_right, corners.bottomRight) { set(corners.copy(bottomRight = it)) }
        }
    }
}

@Composable
private fun CornerGroup(title: Int?, corner: Corner, onChange: (Corner) -> Unit) = CardGroup(title = title?.let { text(it) }) {
    SliderRow(text(R.string.own_shape_corner_size), corner.width, 0f..1f, 0.05f, SliderUnit.FACTOR, { onChange(corner.copy(width = it, height = it)) })
    ChoiceRow(
        title = text(R.string.custom_icon_shape_corner),
        // The ready-made shapes also have corners that aren't in this list
        value = when (corner.style) {
            CornerStyle.HEXAGON -> CornerStyle.CUT
            CornerStyle.SOFT_1, CornerStyle.SOFT_2, CornerStyle.SOFT_4 -> CornerStyle.SOFT_3
            else -> corner.style
        },
        options = CORNER_STYLES.map { (style, label) -> Option(style) { text(label) } },
        onChoose = { onChange(Corner(it, corner.width, corner.width)) },
    )
}

private val CORNER_STYLES = listOf(
    CornerStyle.ROUND to R.string.custom_icon_shape_corner_round,
    CornerStyle.SOFT_3 to R.string.custom_icon_shape_corner_squircle,
    CornerStyle.IOS to R.string.icon_shape_cupertino,
    CornerStyle.ONE_UI to R.string.icon_shape_sammy,
    CornerStyle.CUT to R.string.custom_icon_shape_corner_cut,
)

private fun copy(context: Context, shape: String) = context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(shape, shape))

private fun paste(context: Context): Corners? = context.getSystemService(ClipboardManager::class.java).primaryClip
    ?.takeIf { it.itemCount > 0 }
    ?.getItemAt(0)
    ?.coerceToText(context)
    ?.let { Corners.parse(it.toString()) }

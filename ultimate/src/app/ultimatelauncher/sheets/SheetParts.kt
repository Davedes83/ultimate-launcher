package app.ultimatelauncher.sheets

import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.settings.ui.card
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.theme.rowColor
import com.android.launcher3.R
import com.google.accompanist.drawablepainter.rememberDrawablePainter

/** The icon that a sheet is about. With [onChange], it has a pencil. */
@Composable
internal fun SheetPicture(picture: Drawable?, onChange: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Box {
        Image(
            painter = rememberDrawablePainter(picture),
            contentDescription = if (onChange == null) null else text(R.string.icon_menu_change_icon),
            modifier = Modifier.padding(4.dp).size(72.dp).clip(MaterialTheme.shapes.large).then(if (onChange == null) Modifier else Modifier.clickable(onClick = onChange)),
        )
        if (onChange != null) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).background(colors.surface, CircleShape).padding(3.dp).background(colors.primary, CircleShape).padding(5.dp),
            ) { Icon(Icons.Rounded.Edit, null, Modifier.size(14.dp), colors.onPrimary) }
        }
    }
}

internal class SheetTile(@param:DrawableRes val symbol: Int, @param:StringRes val label: Int, val onClick: () -> Unit)

/** The things that are needed most often, next to each other. */
@Composable
internal fun SheetTiles(tiles: List<SheetTile>) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(IntrinsicSize.Min),
    Arrangement.spacedBy(8.dp),
) {
    val colors = MaterialTheme.colorScheme
    tiles.forEach { tile ->
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().card().clickable(onClick = tile.onClick).padding(horizontal = 6.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(tile.symbol), null, Modifier.size(24.dp), colors.primary)
            Text(text(tile.label), style = MaterialTheme.typography.labelMedium, color = colors.onSurface, textAlign = TextAlign.Center)
        }
    }
}

/** A row of a card that one can write in. With [onReset], a button brings back what was there at first. */
@Composable
internal fun WritingRow(label: String, value: String, onChange: (String) -> Unit, placeholder: String? = null, onReset: (() -> Unit)? = null) {
    val focus = LocalFocusManager.current
    val row = rowColor()
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        trailingIcon = onReset?.let { { IconButton(it) { Icon(Icons.AutoMirrored.Rounded.Undo, text(R.string.action_reset)) } } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions { focus.clearFocus() },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = row,
            unfocusedContainerColor = row,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

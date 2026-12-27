package app.ultimatelauncher.settings.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** A sheet from the bottom of the screen. The content gets a function that closes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onDismiss: () -> Unit, isWholeAtOnce: Boolean = false, content: @Composable (close: () -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = isWholeAtOnce)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismiss, sheetState = state) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp),
            style = MaterialTheme.typography.headlineSmall,
        )
        content { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
    }
}

/** One of the things to choose from in an [OptionSheet]. */
class SheetOption(val label: String, @DrawableRes val icon: Int?, val isChosen: Boolean, val onChoose: () -> Unit)

/** For choices that are too long for the menu of a [ChoiceRow]. */
@Composable
fun OptionSheet(title: String, options: List<SheetOption>, onDismiss: () -> Unit) = Sheet(title, onDismiss) { close ->
    LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
        items(options) { option ->
            val colors = MaterialTheme.colorScheme
            SettingRow(
                title = { Text(option.label, color = if (option.isChosen) colors.primary else Color.Unspecified) },
                modifier = Modifier.semantics { selected = option.isChosen },
                start = option.icon?.let { { Icon(painterResource(it), null, Modifier.size(24.dp), if (option.isChosen) colors.primary else colors.onSurfaceVariant) } },
                end = if (option.isChosen) ({ Icon(Icons.Rounded.Check, null, tint = colors.primary) }) else null,
                color = Color.Transparent,
                onClick = {
                    close()
                    option.onChoose()
                },
            )
        }
    }
}

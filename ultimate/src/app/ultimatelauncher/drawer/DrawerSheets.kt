package app.ultimatelauncher.drawer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.SettingsActivity
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.sheets.HomeSheet
import app.ultimatelauncher.sheets.SheetBody
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo as DrawerApp
import com.android.launcher3.model.data.FolderInfo

/** Where an app is in the app drawer: in which folders, or in which category. */
object DrawerGroupSheet {
    fun show(launcher: Launcher, app: DrawerApp) = HomeSheet.show(launcher) {
        if (UltimateSettings.get(launcher).drawerList.value) FolderChoice(app, ::close) else CategoryChoice(app, ::close)
    }
}

/** An app can be in more than one folder. */
@Composable
private fun FolderChoice(app: DrawerApp, onDone: () -> Unit) {
    val context = LocalContext.current
    val folders = DrawerFolders.INSTANCE.get(context)
    val all by folders.all.collectAsStateWithLifecycle()
    var isAdding by remember { mutableStateOf(false) }
    if (isAdding || all?.isEmpty() == true) {
        NameField(text(R.string.add_folder), text(R.string.my_folder_label)) {
            // A folder with a single app isn't of much use, so more can be chosen right away
            folders.create(it, listOf(app.key)) { id -> context.startActivity(SettingsActivity.createIntent(context, Route.DrawerFolder(id))) }
            onDone()
        }
        return
    }
    SheetBody(app.title.toString(), text(R.string.drawer_folder_choice)) {
        Chips {
            all.orEmpty().forEach { folder ->
                val isIn = app.key in folder.apps
                ChoiceChip(folder.title, isIn) { folders.setInFolder(folder.id, app.key, !isIn) }
            }
            AssistChip(
                onClick = { isAdding = true },
                label = { Text(text(R.string.add_folder)) },
                leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(FilterChipDefaults.IconSize)) },
            )
        }
    }
}

@Composable
private fun CategoryChoice(app: DrawerApp, onDone: () -> Unit) {
    val categories = AppCategories.INSTANCE.get(LocalContext.current)
    val key = app.toComponentKey()
    SheetBody(app.title.toString(), text(R.string.category_choice)) {
        Chips {
            AppCategory.entries.forEach { category ->
                ChoiceChip(text(category.title), category == categories[key]) {
                    categories.choose(key, category)
                    onDone()
                }
            }
        }
    }
}

@Composable
internal fun RenameFolder(folder: FolderInfo, onDone: () -> Unit) {
    val folders = DrawerFolders.INSTANCE.get(LocalContext.current)
    NameField(text(R.string.folder_rename), folder.title.toString()) {
        folders.rename(folder.id, it)
        onDone()
    }
}

@Composable
internal fun DeleteFolder(folder: FolderInfo, onDone: () -> Unit) {
    val folders = DrawerFolders.INSTANCE.get(LocalContext.current)
    SheetBody(
        title = text(R.string.folder_delete),
        text = text(R.string.folder_delete_question, folder.title.toString()),
        buttons = {
            TextButton(onDone) { Text(text(android.R.string.cancel)) }
            Button({
                folders.delete(folder.id)
                onDone()
            }) { Text(text(R.string.folder_delete)) }
        },
    )
}

@Composable
private fun NameField(title: String, name: String, onDone: (String) -> Unit) {
    var field by remember { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
    val focus = remember { FocusRequester() }
    val done = { if (field.text.isNotBlank()) onDone(field.text.trim()) }
    SheetBody(title, buttons = { Button(done, enabled = field.text.isNotBlank()) { Text(text(android.R.string.ok)) } }) {
        OutlinedTextField(
            value = field,
            onValueChange = { field = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).focusRequester(focus),
            singleLine = true,
            keyboardActions = KeyboardActions { done() },
        )
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun Chips(content: @Composable () -> Unit) = FlowRow(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun ChoiceChip(label: String, isChosen: Boolean, onClick: () -> Unit) = FilterChip(
    selected = isChosen,
    onClick = onClick,
    label = { Text(label) },
    leadingIcon = if (isChosen) ({ Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
)

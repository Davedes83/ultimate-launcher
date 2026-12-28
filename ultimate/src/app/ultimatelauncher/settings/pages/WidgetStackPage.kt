package app.ultimatelauncher.settings.pages

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.Header
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.ReorderGroup
import app.ultimatelauncher.settings.ui.SettingRow
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.widgets.stack.StackRotation
import app.ultimatelauncher.widgets.stack.WidgetStacks
import com.android.launcher3.R
import kotlinx.coroutines.launch

/** Settings of the widget stack with the id [stackId]. */
@Composable
fun WidgetStackPage(stackId: Int) {
    val context = LocalContext.current
    val activity = context as Activity
    val scope = rememberCoroutineScope()
    val stacks = remember { WidgetStacks.getInstance(context) }
    val contents by stacks[stackId].collectAsState()

    fun addMissing() {
        scope.launch {
            contents.missing.forEach { name ->
                val widgetId = stacks.findProvider(name)?.let { stacks.host.addWidget(activity, it) }
                if (widgetId != null) stacks.update(stackId) { it.copy(widgetIds = it.widgetIds + widgetId, missing = it.missing - name) }
            }
        }
    }

    fun addWidget() {
        scope.launch {
            val key = pickWidget(activity)?.widget ?: return@launch
            val info = stacks.host.findProvider(key)
            if (info == null) {
                Toast.makeText(context, R.string.widget_not_available, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val widgetId = stacks.host.addWidget(activity, info) ?: return@launch
            stacks.update(stackId) { it.copy(widgetIds = it.widgetIds + widgetId) }
        }
    }

    PageFrame(Header(text(R.string.widget_stack_label), text(R.string.widget_stack_description))) {
        if (contents.widgetIds.isNotEmpty()) {
            ReorderGroup(
                items = contents.widgetIds,
                key = { it },
                onReorder = { ids -> stacks.update(stackId) { it.copy(widgetIds = ids) } },
                title = text(R.string.widget_stack_widgets),
            ) { widgetId, handle ->
                val info = remember(widgetId) { stacks.host.getInfo(widgetId) }
                val label = remember(info) { info?.loadLabel(context.packageManager) } ?: text(R.string.widget_not_available)
                SettingRow(
                    title = label,
                    start = info?.let { { WidgetPreview(it) } },
                    end = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ stacks.update(stackId) { it.copy(widgetIds = it.widgetIds - widgetId) } }) {
                                Icon(painterResource(R.drawable.ic_close), text(R.string.widget_stack_remove, label))
                            }
                            handle()
                        }
                    },
                )
            }
        }
        val missing = remember(contents.missing) { contents.missing.filter { stacks.findProvider(it) != null } }
        if (missing.isNotEmpty()) {
            CardGroup {
                NoticeRow(
                    title = pluralStringResource(R.plurals.widget_stack_missing, missing.size, missing.size),
                    text = text(R.string.widget_stack_missing_description),
                    button = text(R.string.widget_stack_missing_add),
                    onClick = ::addMissing,
                )
            }
        }
        CardGroup {
            ActionRow(title = text(R.string.widget_stack_add), summary = text(R.string.widget_stack_add_description), onClick = ::addWidget)
        }
        CardGroup {
            ChoiceRow(
                options = remember { StackRotation.entries.map { Option(it) { text(it.labelResId) } } },
                value = contents.rotation,
                onChoose = { new -> stacks.update(stackId) { it.copy(rotation = new) } },
                title = text(R.string.widget_stack_rotation),
                summary = text(R.string.widget_stack_rotation_description),
            )
        }
    }
}

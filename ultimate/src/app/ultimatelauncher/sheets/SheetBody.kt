package app.ultimatelauncher.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** What most sheets look like. The [content] sets its own space at the sides. With a [picture], all texts are centered below it. */
@Composable
fun SheetBody(
    title: String,
    text: String? = null,
    picture: (@Composable () -> Unit)? = null,
    buttons: (@Composable RowScope.() -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) = Column {
    val align = if (picture == null) TextAlign.Start else TextAlign.Center
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(6.dp), if (picture == null) Alignment.Start else Alignment.CenterHorizontally) {
        picture?.invoke()
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = align)
        if (text != null) Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)
    }
    if (content != null) Column(Modifier.padding(top = 16.dp), content = content)
    if (buttons != null) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, if (picture == null) Alignment.End else Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = buttons,
        )
    }
}

package app.ultimatelauncher.settings.pages

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.DateUtils
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import app.ultimatelauncher.backup.BackupFrequency
import app.ultimatelauncher.backup.ScheduledBackup
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ActionRow
import app.ultimatelauncher.settings.ui.ChoiceRow
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal fun backupPage(s: UltimateSettings) = page(R.string.backup_and_restore_label) {
    group {
        link(Route.CreateBackup, R.string.create_backup, R.string.backup_create_description)
        custom(R.string.restore_backup, R.string.backup_restore_description) {
            ActionRow(text(R.string.restore_backup), rememberBackupOpener(), summary = text(R.string.backup_restore_description))
        }
        link(Route.OtherLauncher, R.string.other_launcher_restore, R.string.other_launcher_restore_description)
        link(Route.LayoutHistory, R.string.layout_history_label, R.string.layout_history_subtitle)
    }
    group(R.string.scheduled_backup_heading) {
        val isOn: Condition = { s.scheduledBackupFrequency.asState().value != BackupFrequency.OFF }
        custom(R.string.scheduled_backup_label) { Schedule(s) }
        custom(R.string.scheduled_backup_folder, obstacle = needs(R.string.scheduled_backup_label, isMet = isOn)) { Folder(s) }
        custom(R.string.scheduled_backup_now, isVisible = { isOn() && s.scheduledBackupFolder.asState().value.isNotEmpty() }) { BackUpNow(s) }
    }
}

@Composable
private fun Schedule(s: UltimateSettings) {
    val context = LocalContext.current
    val frequency by s.scheduledBackupFrequency.asState()
    val folder by s.scheduledBackupFolder.asState()
    val chooseFolder = rememberFolderPicker(s)
    LaunchedEffect(frequency, folder) { ScheduledBackup.update(context) }
    ChoiceRow(
        title = text(R.string.scheduled_backup_label),
        value = frequency,
        options = remember { BackupFrequency.entries.map { Option(it) { text(it.label) } } },
        onChoose = {
            s.scheduledBackupFrequency.set(it)
            if (it != BackupFrequency.OFF && folder.isEmpty()) chooseFolder()
        },
        summary = text(R.string.scheduled_backup_description),
    )
}

@Composable
private fun Folder(s: UltimateSettings) {
    val context = LocalContext.current
    val folder = s.scheduledBackupFolder.asState().value.takeIf { it.isNotEmpty() }?.toUri()
    ActionRow(
        title = text(R.string.scheduled_backup_folder),
        summary = when {
            folder == null -> text(R.string.scheduled_backup_no_folder)
            !ScheduledBackup.canWrite(context, folder) -> text(R.string.scheduled_backup_folder_lost)
            else -> getFolderName(folder)
        },
        onClick = rememberFolderPicker(s),
    )
}

@Composable
private fun rememberFolderPicker(s: UltimateSettings): () -> Unit {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            s.scheduledBackupFolder.set(uri.toString())
        }
    }
    return {
        try {
            picker.launch(null)
        } catch (_: ActivityNotFoundException) {
            context.tell(R.string.scheduled_backup_failed)
        }
    }
}

@Composable
private fun BackUpNow(s: UltimateSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isRunning by remember { mutableStateOf(false) }
    val last by s.lastScheduledBackup.asState()
    ActionRow(
        title = text(R.string.scheduled_backup_now),
        summary = if (isRunning) text(R.string.scheduled_backup_running) else describe(context, last.toLongOrNull()),
        onClick = {
            if (!isRunning) {
                isRunning = true
                scope.launch {
                    try {
                        ScheduledBackup.run(context.applicationContext)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e("BackupPage", "Couldn't create the backup", e)
                        context.tell(R.string.scheduled_backup_failed)
                    } finally {
                        isRunning = false
                    }
                }
            }
        },
    )
}

@Composable
private fun describe(context: Context, lastBackup: Long?): String {
    if (lastBackup == null) return text(R.string.scheduled_backup_never)
    val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL
    return text(R.string.scheduled_backup_last, DateUtils.formatDateTime(context, lastBackup, flags))
}

/** For example "Documents/Backups" for "primary:Documents/Backups". */
private fun getFolderName(folder: Uri): String {
    val id = DocumentsContract.getTreeDocumentId(folder)
    return id.substringAfter(':').ifEmpty { id }
}

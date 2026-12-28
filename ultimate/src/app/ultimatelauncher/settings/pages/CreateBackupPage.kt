package app.ultimatelauncher.settings.pages

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ultimatelauncher.backup.BackupPart
import app.ultimatelauncher.backup.BackupWriter
import app.ultimatelauncher.backup.drawHomePicture
import app.ultimatelauncher.settings.LocalNavigation
import app.ultimatelauncher.settings.ui.CardGroup
import app.ultimatelauncher.settings.ui.NoticeRow
import app.ultimatelauncher.settings.ui.PageFrame
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.rememberWallpaper
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.wallpaper.HomeTone
import com.android.launcher3.R
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "CreateBackup"

/** Saves the home screen, the settings and the wallpaper to a file, or gives them to another app. */
@Composable
fun CreateBackupPage() {
    val context = LocalContext.current
    val navigation = LocalNavigation.current
    val scope = rememberCoroutineScope()
    val access = rememberWallpaperAccess()
    var hasHome by rememberSaveable { mutableStateOf(true) }
    var wantsWallpaper by rememberSaveable { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    val picture by produceState<Result<Bitmap?>?>(null) { value = runCatching { drawHomePicture(context.applicationContext) } }

    val parts = setOfNotNull(BackupPart.HOME.takeIf { hasHome }, BackupPart.WALLPAPER.takeIf { wantsWallpaper && access == WallpaperAccess.ALLOWED })

    fun save(target: Uri, onDone: () -> Unit) {
        val home = picture?.getOrNull() ?: return
        isSaving = true
        scope.launch {
            try {
                BackupWriter.write(context.applicationContext, target, parts, home)
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The app that has the file can throw everything
                Log.e(TAG, "Can't save the backup", e)
                context.tell(R.string.backup_create_error)
                withContext(Dispatchers.IO) { deleteUnfinished(context, target) }
            } finally {
                isSaving = false
            }
        }
    }

    val chooseFile = rememberLauncherForActivityResult(CreateDocument(FILE_TYPE)) { target ->
        if (target != null) {
            save(target) {
                context.tell(R.string.backup_create_success)
                navigation.popBackStack()
            }
        }
    }
    BackHandler(isSaving) {}

    PageFrame(
        title = text(R.string.create_backup),
        bottomBar = {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                val isReady = parts.isNotEmpty() && picture?.getOrNull() != null && !isSaving
                OutlinedButton(
                    onClick = {
                        val file = context.makeFileToShare(makeFileName())
                        save(Uri.fromFile(file)) { context.share(file, FILE_TYPE) }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = isReady,
                ) { Text(text(R.string.backup_share), textAlign = TextAlign.Center) }
                Button(
                    onClick = {
                        try {
                            chooseFile.launch(makeFileName())
                        } catch (_: ActivityNotFoundException) {
                            context.tell(R.string.backup_create_error)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = isReady,
                ) { Text(text(if (isSaving) R.string.scheduled_backup_running else R.string.backup_save), textAlign = TextAlign.Center) }
            }
        },
    ) {
        BackupPicture(picture?.getOrNull().takeIf { hasHome }, remember { HomeTone.hasDarkText(context) }, isLoading = picture == null || isSaving) {
            if (BackupPart.WALLPAPER in parts) Image(rememberDrawablePainter(rememberWallpaper()), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        CardGroup(title = text(R.string.what_to_backup), footer = text(R.string.backup_private)) {
            SwitchRow(text(R.string.backup_part_home), hasHome, { hasHome = it }, summary = text(R.string.backup_part_home_description))
            SwitchRow(
                title = text(R.string.backup_content_wallpaper),
                isOn = BackupPart.WALLPAPER in parts,
                onChange = { wantsWallpaper = it },
                summary = if (access == WallpaperAccess.IMPOSSIBLE) text(R.string.backup_live_wallpaper) else null,
                isEnabled = access == WallpaperAccess.ALLOWED,
            )
            if (access == WallpaperAccess.BLOCKED) {
                NoticeRow(text(R.string.backup_wallpaper_access), text(R.string.backup_wallpaper_access_description), text(R.string.glass_access_allow)) { askForAccess(context) }
            }
        }
    }
}

/** Android has no type for these files. With another one, some apps change the end of the name. */
private const val FILE_TYPE = "application/octet-stream"

private fun makeFileName() = "Ultimate Launcher ${SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.ROOT).format(Date())}.${BackupWriter.FILE_EXTENSION}"

private fun deleteUnfinished(context: Context, target: Uri) {
    try {
        if (target.scheme == "file") File(target.path!!).delete() else DocumentsContract.deleteDocument(context.contentResolver, target)
    } catch (e: Exception) {
        Log.w(TAG, "Can't delete the unfinished backup", e)
    }
}

internal fun Context.tell(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

package app.ultimatelauncher.backup

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.video.VideoWallpaper
import app.ultimatelauncher.wallpaper.HomeTone
import app.ultimatelauncher.wallpaper.WallpaperPicture
import com.android.launcher3.BuildConfig
import java.io.File
import java.io.IOException
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Makes backups. A backup is a zip archive, see [BackupFiles] for what is in it. */
object BackupWriter {
    const val MIME_TYPE = "application/zip"
    const val FILE_EXTENSION = "launcherbackup"

    /**
     * Saves the [parts] to the [target].
     *
     * @param picture shows the home screen when the user chooses from several backups.
     * @param hasOwnFiles is false for a backup that stays on this phone, which already has the icons, pictures and fonts.
     */
    suspend fun write(context: Context, target: Uri, parts: Set<BackupPart>, picture: Bitmap?, hasOwnFiles: Boolean = true) {
        Backup.withTemporaryFolder(context) { folder ->
            val hasHome = BackupPart.HOME in parts
            if (hasHome) {
                BackupFiles.copyDatabases(context, folder)
                if (hasOwnFiles) SavedIcons.addTo(context, listOf(BackupFiles.LAYOUT, BackupFiles.MODES).map { File(folder, it) }.filter { it.exists() })
            }
            withContext(Dispatchers.IO) {
                val info = describe(context, parts)
                val output = context.contentResolver.openOutputStream(target) ?: throw IOException("Can't write to $target")
                ZipOutputStream(output.buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry(BackupFiles.INFO))
                    zip.write(info.write().encodeToByteArray())
                    if (picture != null) zip.addPicture(picture)
                    if (hasHome) zip.addHome(context, folder, hasOwnFiles)
                    if (BackupPart.WALLPAPER in parts) zip.addWallpaper(context)
                }
            }
        }
    }

    private fun describe(context: Context, parts: Set<BackupPart>): BackupInfo {
        val settings = UltimateSettings.get(context)
        return BackupInfo(
            app = BuildConfig.VERSION_DISPLAY_NAME,
            phone = Build.MODEL,
            time = System.currentTimeMillis(),
            parts = parts,
            grid = BackupGrid(settings.workspaceColumns.value, settings.workspaceRows.value, settings.hotseatColumns.value),
            needsDarkText = HomeTone.hasDarkText(context),
            widgets = if (BackupPart.HOME in parts) SavedWidgets.collect(context) else emptyMap(),
        )
    }

    private fun ZipOutputStream.addHome(context: Context, databases: File, hasOwnFiles: Boolean) {
        setLevel(Deflater.DEFAULT_COMPRESSION)
        listOf(BackupFiles.LAYOUT, BackupFiles.APPS, BackupFiles.MODES)
            .map { File(databases, it) }
            .filter { it.exists() }
            .forEach { add(it.name, it) }
        UltimateSettings.get(context).flush()
        listOf(BackupFiles.SHARED_SETTINGS, BackupFiles.OWN_SETTINGS)
            .map { File(BackupFiles.getSharedPreferencesFolder(context), it) }
            .filter { it.exists() }
            .forEach { add(it.name, it) }
        if (hasOwnFiles) BackupFiles.listOwn(context).forEach { (name, file) -> add(name, file) }
    }

    private fun ZipOutputStream.add(name: String, file: File) {
        putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(this) }
    }

    private fun ZipOutputStream.addPicture(picture: Bitmap) {
        // Pictures and videos don't get smaller
        setLevel(Deflater.NO_COMPRESSION)
        putNextEntry(ZipEntry(BackupFiles.PICTURE))
        @Suppress("DEPRECATION") // The new ones need Android 11
        picture.compress(Bitmap.CompressFormat.WEBP, 85, this)
    }

    // The wallpaper

    /** Whether [write] can save the wallpaper that is in use now. */
    fun canSaveWallpaper(context: Context) = VideoWallpaper.isInUse(context) || WallpaperPicture.canCopy(context)

    private fun ZipOutputStream.addWallpaper(context: Context) {
        if (!canSaveWallpaper(context)) return
        setLevel(Deflater.NO_COMPRESSION)
        if (VideoWallpaper.isInUse(context)) return add(BackupFiles.VIDEO, VideoWallpaper.getFile(context))
        val file = WallpaperPicture.open(context)
        putNextEntry(ZipEntry(BackupFiles.WALLPAPER))
        if (file != null) {
            file.use { it.copyTo(this) }
        } else {
            // It's the one that came with the phone. Another phone has another one
            WallpaperPicture.load(context, context.resources.displayMetrics.widthPixels)?.compress(Bitmap.CompressFormat.JPEG, 95, this)
        }
    }
}

package app.ultimatelauncher.search.sources

import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.text.format.DateUtils
import android.text.format.Formatter
import app.ultimatelauncher.Edition
import app.ultimatelauncher.search.FileAccess
import app.ultimatelauncher.search.Place
import app.ultimatelauncher.search.ResultAction
import app.ultimatelauncher.search.ResultIcon
import app.ultimatelauncher.search.RowResult
import app.ultimatelauncher.search.SearchRequest
import app.ultimatelauncher.search.SearchSource
import app.ultimatelauncher.search.Section
import app.ultimatelauncher.search.TextMatcher
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R
import java.io.File

/** Finds photos, videos, music and other files by their name, the newest first. */
class FileSource : SearchSource {

    private class Item(val id: Long, val path: String, val type: String?, val mediaType: Int, val size: Long, val changed: Long) {
        val name = path.substringAfterLast('/')
        val isFolder = type == null && File(path).isDirectory
    }

    override fun isOn(settings: UltimateSettings) = settings.searchResultFilesToggle.value && !Edition.isPlay

    override suspend fun find(request: SearchRequest): List<Section> {
        if (request.query.length < 2) return emptyList()
        val access = FileAccess.of(request.launcher).value
        val settings = request.settings
        val findsAll = settings.searchResultAllFiles.value && access.everything
        val types = buildList {
            if (settings.searchResultVisualMedia.value && access.pictures != FileAccess.Pictures.NONE) {
                add(FileColumns.MEDIA_TYPE_IMAGE)
                add(FileColumns.MEDIA_TYPE_VIDEO)
            }
            if (settings.searchResultAudio.value && access.sound) add(FileColumns.MEDIA_TYPE_AUDIO)
        }
        if (!findsAll && types.isEmpty()) return emptyList()

        val matcher = TextMatcher(request.query)
        // The best names first, and the newest of those
        val files = findFiles(request, if (findsAll) null else types)
            .map { it to (matcher.rate(it.name) ?: Int.MAX_VALUE) }
            // Two letters are in the middle of too many names
            .filter { (_, rating) -> request.query.length > 2 || rating < TextMatcher.MIDDLE }
            .sortedBy { (_, rating) -> rating }
            .map { (file, _) -> file }
        return listOf(
            Section(Place.FILES, files.take(MAX_RESULTS).map { createRow(request, it) }, R.string.search_pref_result_files_title, settings.maxFileResultCount.value),
        )
    }

    private fun findFiles(request: SearchRequest, types: List<Int>?): List<Item> {
        val columns = arrayOf(FileColumns._ID, FileColumns.DATA, FileColumns.MIME_TYPE, FileColumns.MEDIA_TYPE, FileColumns.SIZE, FileColumns.DATE_MODIFIED)
        val words = request.query.split(' ').filter { it.isNotEmpty() }
        val selection = words.joinToString(" AND ") { "${FileColumns.DISPLAY_NAME} LIKE ? ESCAPE '\\'" } +
            types?.let { " AND ${FileColumns.MEDIA_TYPE} IN (${it.joinToString()})" }.orEmpty()
        val names = words.map { word -> "%" + word.replace(Regex("""[\\%_]""")) { "\\" + it.value } + "%" }
        val order = "${FileColumns.DATE_MODIFIED} DESC"
        return request.launcher.contentResolver.query(FILES, columns, selection, names.toTypedArray(), order)?.use { cursor ->
            buildList {
                while (cursor.moveToNext() && size < MAX_READ) {
                    val path = cursor.getString(1) ?: continue
                    // Folders of apps and hidden files
                    if ("/." in path || "/Android/data/" in path) continue
                    add(Item(cursor.getLong(0), path, cursor.getString(2), cursor.getInt(3), cursor.getLong(4), cursor.getLong(5) * 1000))
                }
            }
        }.orEmpty()
    }

    private fun createRow(request: SearchRequest, file: Item): RowResult {
        val context = request.launcher
        val uri = ContentUris.withAppendedId(
            when (file.mediaType) {
                FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                else -> FILES
            },
            file.id,
        )
        val folder = File(file.path).parentFile?.name?.takeIf { it != "0" }
        val size = if (file.isFolder) null else Formatter.formatShortFileSize(context, file.size)
        val date = DateUtils.formatDateTime(context, file.changed, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)
        val symbol = getSymbol(file)
        val hasPicture = file.mediaType == FileColumns.MEDIA_TYPE_IMAGE || file.mediaType == FileColumns.MEDIA_TYPE_VIDEO
        return RowResult(
            key = "file:${file.id}",
            title = file.name,
            subtitle = listOfNotNull(folder, size, date).joinToString(" · "),
            icon = if (hasPicture) ResultIcon.Thumbnail(uri, symbol) else ResultIcon.Symbol(symbol),
            action = ResultAction.Open(if (file.isFolder) createFolderIntent(file.path) else createIntent(uri, file.type)),
        )
    }

    private fun createIntent(uri: Uri, type: String?) = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, type ?: "*/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    private fun createFolderIntent(path: String): Intent {
        val place = path.removePrefix(Environment.getExternalStorageDirectory().path).trim('/')
        val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$place")
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
    }

    private fun getSymbol(file: Item) = when {
        file.isFolder -> R.drawable.ic_folder
        file.mediaType == FileColumns.MEDIA_TYPE_IMAGE -> R.drawable.ic_file_image
        file.mediaType == FileColumns.MEDIA_TYPE_VIDEO -> R.drawable.ic_file_video
        file.mediaType == FileColumns.MEDIA_TYPE_AUDIO -> R.drawable.ic_file_music
        else -> SYMBOLS[file.name.substringAfterLast('.', "").lowercase()] ?: R.drawable.ic_file
    }

    private companion object {
        const val MAX_READ = 200
        const val MAX_RESULTS = 30
        val FILES: Uri = MediaStore.Files.getContentUri("external")

        val SYMBOLS = listOf(
            R.drawable.ic_file_pdf to "pdf",
            R.drawable.ic_file_word to "doc docx odt rtf",
            R.drawable.ic_file_excel to "xls xlsx ods csv",
            R.drawable.ic_file_powerpoint to "ppt pptx odp",
            R.drawable.ic_file_text to "txt md log json xml",
            R.drawable.ic_file_zip to "zip rar 7z tar gz",
            R.drawable.ic_file_app to "apk apks xapk",
        ).flatMap { (symbol, endings) -> endings.split(' ').map { it to symbol } }.toMap()
    }
}

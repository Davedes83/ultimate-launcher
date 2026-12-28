package app.ultimatelauncher.copying

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

/**
 * Tells whether a text is the description of a folder, such as "Folder: Google, 4 items". Everything else isn't
 * opened, because a tap on the icon of a contact could call somebody.
 */
internal class FolderNames(context: Context, launcher: String) {

    /** The texts of the other launcher itself, if it has the same names for them as the one of Android. */
    @Suppress("DiscouragedApi") // The numbers of another app aren't known
    private val patterns: List<Regex> = try {
        val resources = context.packageManager.getResourcesForApplication(launcher)
        KEYS.mapNotNull { key ->
            val id = resources.getIdentifier(key, "string", launcher)
            if (id == 0) null else resources.getString(id).toPattern()
        }
    } catch (e: PackageManager.NameNotFoundException) {
        Log.w("FolderNames", "$launcher isn't installed", e)
        emptyList()
    }

    /** The first gap in a text is for the name. Null if there's no text around it. */
    private fun String.toPattern(): Regex? {
        val parts = split(GAP)
        if (parts.size < 2 || parts.sumOf { part -> part.count(Char::isLetter) } < 3) return null
        val pattern = parts.drop(2).fold(Regex.escape(parts[0]) + "(.*?)" + Regex.escape(parts[1])) { pattern, part -> "$pattern.*?${Regex.escape(part)}" }
        return Regex(pattern, RegexOption.IGNORE_CASE)
    }

    /** Returns the name of the folder, which can be empty, or null if this isn't one. */
    fun find(text: String): String? {
        patterns.firstNotNullOfOrNull { it.matchEntire(text) }?.let { return it.groupValues[1].trim() }
        if (!WORDS.containsMatchIn(text)) return null
        // Without the word, the number of apps, and the signs between them
        return text.split(',', ':', '،', '、', '\n', '.').map { it.replace(WORDS, "").trim() }.firstOrNull { it.isNotEmpty() && it.none(Char::isDigit) }.orEmpty()
    }

    private companion object {
        val KEYS = listOf("folder_name_format_exact", "folder_name_format_overflow", "folder_name_format", "folder_name_format_unnamed")
        val GAP = Regex("%(\\d+\\$)?[sd]")

        /** "Folder" in the languages of most phones. */
        val WORDS = Regex(
            "\\b(folder|vouer|ordner|carpeta|dossier|cartella|pasta|map|mappe|mapp|kansio|klasör|folderul?|dosar|mappa|složka|priečinok|mapa|fascikla|kaust|aplankas|mape|" +
                "thư mục|фолдер|папка|фасцикла|φάκελος)\\b|फ़ोल्डर|ফোল্ডার|மடக்கை|கோப்புறை|โฟลเดอร์|文件夹|資料夾|フォルダ|폴더|مجلد|תיקייה|پوشه",
            RegexOption.IGNORE_CASE,
        )
    }
}

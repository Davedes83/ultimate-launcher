package app.ultimatelauncher.popup

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/** Something that a menu can contain. The [id] is saved in the settings, so it has to stay the same. */
interface MenuEntry {
    val id: String

    @get:StringRes
    val label: Int

    /** Explains it in the settings. */
    @get:StringRes
    val summary: Int?

    @get:DrawableRes
    val symbol: Int

    /** Whether the menu has it until the user changes something. */
    val isInitial: Boolean
}

data class MenuPart<T : MenuEntry>(val entry: T, val isOn: Boolean)

/** What a menu contains, in the order that the user likes. As a text it looks like "+wallpaper|-lock". */
class MenuContents<T : MenuEntry>(private val entries: List<T>) {

    fun getInitial() = entries.map { MenuPart(it, it.isInitial) }

    fun format(parts: List<MenuPart<T>>) = parts.joinToString(SEPARATOR) { (if (it.isOn) ON else OFF) + it.entry.id }

    /** What a newer version of the launcher has added goes behind the same entry as in a new menu. */
    fun parse(text: String): List<MenuPart<T>> {
        val parts = text.split(SEPARATOR).mapNotNull(::parsePart).distinctBy { it.entry }.toMutableList()
        entries.forEachIndexed { index, entry ->
            if (parts.any { it.entry == entry }) return@forEachIndexed
            val before = entries.getOrNull(index - 1)
            parts.add(parts.indexOfFirst { it.entry == before } + 1, MenuPart(entry, entry.isInitial))
        }
        return parts
    }

    private fun parsePart(text: String): MenuPart<T>? {
        val entry = entries.firstOrNull { it.id == text.removePrefix(ON).removePrefix(OFF) } ?: return null
        return MenuPart(entry, !text.startsWith(OFF))
    }

    private companion object {
        const val SEPARATOR = "|"
        const val ON = "+"
        const val OFF = "-"
    }
}

/** Changes whether [entry] is in the menu. */
fun <T : MenuEntry> List<MenuPart<T>>.with(entry: T, isOn: Boolean) = map { if (it.entry == entry) it.copy(isOn = isOn) else it }

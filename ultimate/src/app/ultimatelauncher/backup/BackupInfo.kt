package app.ultimatelauncher.backup

import app.ultimatelauncher.util.readFields
import app.ultimatelauncher.util.readMessage
import com.google.protobuf.CodedInputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What the user can choose to save and to bring back. */
enum class BackupPart {
    /** The home screen and the settings. They belong together, because the settings have the size of the grid. */
    HOME,
    WALLPAPER,
}

/** The size of the home screen that a layout was made for. */
@Serializable
data class BackupGrid(val columns: Int, val rows: Int, val dock: Int)

/** What is only known by the number of a widget, which changes when it's added again. */
@Serializable
data class SavedWidget(val hasGlass: Boolean = true, val stack: SavedStack? = null)

/** What is in a widget stack. The widgets are the names of their classes. */
@Serializable
data class SavedStack(val rotation: String, val widgets: List<String>)

/** Describes a backup. It's in the first file of the archive. */
@Serializable
data class BackupInfo(
    val version: Int = VERSION,
    /** The version of the launcher that made it, or empty if it isn't known. */
    val app: String = "",
    val phone: String = "",
    val time: Long = 0,
    val parts: Set<BackupPart> = emptySet(),
    val grid: BackupGrid? = null,
    val needsDarkText: Boolean = false,
    val widgets: Map<Int, SavedWidget> = emptyMap(),
) {
    fun write() = JSON.encodeToString(this)

    /** A newer version of the launcher made it, and this one can't know what is in it. */
    class TooNewException : IOException("The backup is from a newer version")

    companion object {
        /** Goes up when older versions of the launcher can't read the backup any more. */
        private const val VERSION = 2
        private val JSON = Json { ignoreUnknownKeys = true }

        @Serializable
        private class OnlyVersion(val version: Int = VERSION)

        fun read(input: InputStream): BackupInfo = try {
            val text = input.readBytes().decodeToString()
            if (JSON.decodeFromString<OnlyVersion>(text).version > VERSION) throw TooNewException()
            JSON.decodeFromString<BackupInfo>(text)
        } catch (e: SerializationException) {
            throw IOException("The description can't be read", e)
        }

        /** Until version 0.15, the description was a binary file. */
        fun readOld(input: InputStream): BackupInfo {
            var info = BackupInfo(version = 1)
            CodedInputStream.newInstance(input.readBytes()).run {
                readFields { field ->
                    when (field) {
                        3 -> info = info.copy(time = readMessage { readSeconds() } * 1000)
                        4 -> info = info.copy(parts = findParts(readInt32()))
                        7 -> info = info.copy(grid = readMessage { readGrid() })
                        8 -> info = info.copy(needsDarkText = readBool())
                        else -> return@readFields false
                    }
                    true
                }
            }
            return info
        }

        private fun findParts(flags: Int) = BackupPart.entries.filter { flags and (1 shl it.ordinal) != 0 }.toSet()

        private fun CodedInputStream.readSeconds(): Long {
            var seconds = 0L
            readFields { field -> (field == 1).also { if (it) seconds = readInt64() } }
            return seconds
        }

        private fun CodedInputStream.readGrid(): BackupGrid? {
            var size = emptyList<Int>()
            var dock = 0
            readFields { field ->
                when (field) {
                    1 -> size = readString().split(',').mapNotNull(String::toIntOrNull)
                    2 -> dock = readInt32()
                    else -> return@readFields false
                }
                true
            }
            return if (size.size == 2 && size.all { it > 0 }) BackupGrid(size[0], size[1], dock.takeIf { it > 0 } ?: size[0]) else null
        }
    }
}

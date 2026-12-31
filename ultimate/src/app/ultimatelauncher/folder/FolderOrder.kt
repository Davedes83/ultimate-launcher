package app.ultimatelauncher.folder

import androidx.annotation.StringRes
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R
import com.android.launcher3.model.ModelWriter
import com.android.launcher3.model.data.FolderInfo

/** In which order a folder shows its apps. Folders on the home screen save the position in this list, so new ones go to the end. */
enum class FolderOrder(@StringRes private val label: Int) {
    /** As the user has put them. */
    MY_ORDER(R.string.folder_order_mine),
    NAME(R.string.drawer_sort_name),
    MOST_USED(R.string.drawer_sort_most_used),
    ;

    companion object {
        val options: List<Option<FolderOrder>> get() = entries.map { Option(it) { text(it.label) } }

        /** For a single folder. Null is the one that all folders have. */
        val optionsForOne: List<Option<FolderOrder?>> get() = listOf(Option<FolderOrder?>(null) { text(R.string.folder_order_like_all) }) +
            entries.map { Option<FolderOrder?>(it) { text(it.label) } }

        fun parse(name: String) = entries.firstOrNull { it.name == name }

        // The other bits of the options are in FolderInfo

        private const val SHIFT = 5
        private const val MASK = 0b11 shl SHIFT

        /** The one that the user has chosen only for this [folder] on the home screen. It's saved with the folder, so backups and modes have it too. */
        fun of(folder: FolderInfo): FolderOrder? = entries.getOrNull(((folder.options and MASK) shr SHIFT) - 1)

        fun set(folder: FolderInfo, order: FolderOrder?, writer: ModelWriter?) {
            val bits = if (order == null) 0 else order.ordinal + 1
            folder.options = (folder.options and MASK.inv()) or (bits shl SHIFT)
            writer?.updateItemInDatabase(folder)
        }
    }
}

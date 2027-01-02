package app.ultimatelauncher.settings.pages

import androidx.compose.runtime.getValue
import app.ultimatelauncher.folder.FolderIconStylePreference
import app.ultimatelauncher.folder.FolderOrder
import app.ultimatelauncher.folder.OpenFolderStyle
import app.ultimatelauncher.folder.OpenFolderStylePreference
import app.ultimatelauncher.glass.GlassKind
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

internal fun foldersPage(s: UltimateSettings) = page(R.string.folders_label) {
    group(R.string.style) {
        shape(Route.Shape(isForFolders = true), s.folderShape, R.string.folder_shape_label, R.string.folder_shape_description)
        custom(R.string.folder_style) {
            val style by s.folderIconStyle.asState()
            FolderIconStylePreference(text(R.string.folder_style), style, s.folderIconStyle::set)
        }
        custom(R.string.open_folder_style) {
            val style by s.openFolderStyle.asState()
            OpenFolderStylePreference(text(R.string.open_folder_style), style, s.openFolderStyle::set)
        }
        switch(s.foldersInMiddle, R.string.open_folder_in_middle, R.string.open_folder_in_middle_description, obstacle = needs(R.string.open_folder_style) { s.openFolderStyle.asState().value == OpenFolderStyle.GRID })
    }
    group(R.string.drawer_apps) {
        choice(s.folderOrder, R.string.folder_order, FolderOrder.options, R.string.folder_order_description)
        usageAccess(R.string.drawer_sort_usage_access_description) { s.folderOrder.asState().value == FolderOrder.MOST_USED }
    }
    group(R.string.folders_in_folders) {
        switch(s.foldersInFolders, R.string.folders_in_folders_allow, R.string.folders_in_folders_description)
    }
    group(R.string.folder_background) {
        glass(s, s.folderGlass)
        wallpaperAccess { s.folderGlass.kind.asState().value.needsWallpaper }
        val isPlain: Condition = { !s.sameLook.asState().value && s.folderGlass.kind.asState().value == GlassKind.NONE }
        color(s.folderColor, R.string.folder_preview_bg_color_label, R.string.folder_color_description, isPlain)
        slider(s.folderPreviewBackgroundOpacity, R.string.folder_preview_bg_opacity_label, 0f..1f, 0.1f, summary = R.string.folder_preview_opacity_description, isVisible = isPlain, obstacle = notSolid(s))
        slider(s.folderBackgroundOpacity, R.string.folder_bg_opacity_label, 0f..1f, 0.1f, summary = R.string.folder_opacity_description, isVisible = isPlain, obstacle = notSolid(s))
    }
    group(R.string.grid) {
        slider(s.folderColumns, R.string.max_folder_columns, 2..5, R.string.max_folder_columns_description)
        slider(s.folderRows, R.string.max_folder_rows, 2..5, R.string.max_folder_rows_description)
    }
    group(R.string.icons) {
        switch(s.showIconLabelsOnHomeScreenFolder, R.string.show_labels, R.string.folder_labels_description)
        slider(s.homeIconLabelFolderSizeFactor, R.string.label_size, 0.5f..1.5f, 0.1f, summary = R.string.label_size_description, obstacle = needs(R.string.show_labels) { s.showIconLabelsOnHomeScreenFolder.asState().value })
    }
}

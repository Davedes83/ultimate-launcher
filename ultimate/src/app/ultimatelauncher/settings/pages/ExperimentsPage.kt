package app.ultimatelauncher.settings.pages

import android.os.Build
import app.ultimatelauncher.folder.FolderSpeed
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.Phone
import com.android.launcher3.R
import com.google.android.msdl.data.model.FeedbackLevel

/** Things that don't work well on each phone. */
internal fun experimentsPage(s: UltimateSettings) = page(R.string.experimental_features_label) {
    group(R.string.workspace_label) {
        switch(s.workspaceIncreaseMaxGridSize, R.string.workspace_increase_max_grid_size_label, R.string.workspace_increase_max_grid_size_description)
        choice(s.folderAnimationSpeed, R.string.folder_animation_speed_label, FolderSpeed.entries.map { Option(it) { text(it.label) } }, R.string.folder_animation_speed_description)
        switch(s.alwaysUseDefaultHomePage, R.string.always_use_default_home_page_label, R.string.always_use_default_home_page_description)
    }
    group(R.string.internal_label, R.string.internal_description) {
        switch(s.showComponentNames, R.string.show_component_names, R.string.show_component_names_description)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) switch(s.enableGnc, R.string.gesturenavcontract_label, R.string.gesturenavcontract_description)
        warning(R.string.gesturenavcontract_warning_incompatibility) { s.enableGnc.asState().value && !Phone.asksWhereAppsClose }
        choice(
            s.vibrationFeedbackLevel,
            R.string.vibration_feedback_level_label,
            listOf(
                Option(FeedbackLevel.NO_FEEDBACK.ordinal) { text(R.string.vibration_feedback_no_feedback_choice) },
                Option(FeedbackLevel.MINIMAL.ordinal) { text(R.string.vibration_feedback_minimal_choice) },
                Option(FeedbackLevel.DEFAULT.ordinal) { text(R.string.vibration_feedback_default_choice) },
                Option(FeedbackLevel.EXPRESSIVE.ordinal) { text(R.string.vibration_feedback_expressive_choice) },
            ),
            R.string.vibration_feedback_level_description,
        )
    }
}

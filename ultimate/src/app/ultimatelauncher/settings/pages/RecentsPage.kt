package app.ultimatelauncher.settings.pages

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.ultimatelauncher.home.RecentsProvider
import app.ultimatelauncher.recents.RecentsButton
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.ReorderGroup
import app.ultimatelauncher.settings.ui.SwitchRow
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import com.android.launcher3.R

/** Only for phones where the launcher may replace the overview of recent apps, which needs root. */
internal fun recentsPage(s: UltimateSettings, context: Context) = page(R.string.quickstep_label) {
    if (!RecentsProvider.isActive) group { warning(R.string.quickswitch_ignored_warning) { true } }
    group(R.string.general_label) {
        switch(s.recentsTranslucentBackground, R.string.custom_translucent_background_alpha_label, R.string.recents_background_description)
        slider(s.recentsTranslucentBackgroundAlpha, R.string.translucent_background_alpha, 0f..1f, 0.05f, summary = R.string.background_opacity_description, obstacle = needs(R.string.custom_translucent_background_alpha_label) { s.recentsTranslucentBackground.asState().value })
    }
    content { RecentsButtonsGroup(s, context) }
    group(R.string.window_corner_radius_label, R.string.window_corner_radius_description) {
        switch(s.overrideWindowCornerRadius, R.string.override_window_corner_radius_label, R.string.override_window_corner_radius_description)
        slider(s.windowCornerRadius, R.string.window_corner_radius_label, 70..150, summary = R.string.corner_radius_description, obstacle = needs(R.string.override_window_corner_radius_label) { s.overrideWindowCornerRadius.asState().value })
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
        group(R.string.taskbar_label) { switch(s.enableTaskbarOnPhone, R.string.enable_taskbar_experimental, R.string.enable_taskbar_description) }
    }
}

/** The buttons under the recent apps, which can be turned on and off and moved. */
@Composable
private fun RecentsButtonsGroup(s: UltimateSettings, context: Context) {
    val order by s.recentActionOrder.asState()
    ReorderGroup(
        items = remember(order) { RecentsButton.list(context, order) },
        key = { it.id },
        onReorder = { s.recentActionOrder.set(RecentsButton.formatOrder(it)) },
        title = text(R.string.recents_actions_label),
    ) { button, handle ->
        val setting = button.getSetting(s)
        val isOn by setting.asState()
        SwitchRow(text(button.label), isOn, setting::set, summary = text(button.summary), start = handle)
    }
}

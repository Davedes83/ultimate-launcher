package app.ultimatelauncher.settings.pages

import app.ultimatelauncher.closing.AppOpening
import app.ultimatelauncher.closing.ClosingEffect
import app.ultimatelauncher.closing.OpeningEffect
import app.ultimatelauncher.folder.FolderSpeed
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.and
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.AnimationSpeed
import com.android.launcher3.R

/** How everything moves. */
internal fun animationsPage(s: UltimateSettings) = page(R.string.animations_label) {
    group(R.string.animations_apps) {
        custom(R.string.app_opening_own, R.string.app_opening_own_description, isVisible = { !AppOpening.canChange }) { OwnOpeningRow(s) }
        choice(
            s.openingEffect,
            R.string.app_opening_animation,
            OpeningEffect.entries.map { Option(it) { text(it.label) } },
            R.string.app_opening_animation_description,
            obstacle = needs(R.string.ease_motion, Route.Ease) { !s.lessMotion.asState().value } and needs(R.string.app_opening_own) { AppOpening.canChange || s.ownOpening.asState().value },
        )
        choice(s.closingAppOverlay, R.string.app_closing_animation, ClosingEffect.entries.map { Option(it) { text(it.label) } }, R.string.app_closing_animation_description, isVisible = { s.enableGnc.asState().value })
    }
    group(R.string.animations_speed) {
        choice(s.animationDuration, R.string.animation_speed_label, AnimationSpeed.options, R.string.animation_speed_description)
        choice(s.folderAnimationSpeed, R.string.folder_animation_speed_label, FolderSpeed.entries.map { Option(it) { text(it.label) } }, R.string.folder_animation_speed_description)
    }
}

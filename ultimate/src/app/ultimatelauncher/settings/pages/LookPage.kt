package app.ultimatelauncher.settings.pages

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ultimatelauncher.closing.ClosingEffect
import app.ultimatelauncher.colors.ColorSource
import app.ultimatelauncher.icons.CustomIcons
import app.ultimatelauncher.icons.DarkIcons
import app.ultimatelauncher.icons.IconPacks
import app.ultimatelauncher.settings.Route
import app.ultimatelauncher.settings.ThemeChoice
import app.ultimatelauncher.settings.UltimateSettings
import app.ultimatelauncher.settings.asState
import app.ultimatelauncher.settings.ui.Condition
import app.ultimatelauncher.settings.ui.Option
import app.ultimatelauncher.settings.ui.needs
import app.ultimatelauncher.settings.ui.page
import app.ultimatelauncher.settings.ui.text
import app.ultimatelauncher.util.AnimationSpeed
import com.android.launcher3.R
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** The colors and fonts of the whole launcher. */
internal fun lookPage(s: UltimateSettings) = page(R.string.look_label) {
    group(R.string.colors) {
        choice(s.launcherTheme, R.string.theme_label, ThemeChoice.options, R.string.theme_description)
        switch(s.pureBlack, R.string.pure_black_label, R.string.pure_black_description, obstacle = needs(R.string.theme_label) { s.launcherTheme.asState().value != ThemeChoice.LIGHT })
        color(s.accentColor, R.string.accent_color, R.string.accent_color_description)
    }
    group(R.string.fonts_label) {
        val hasSeveral: Condition = { s.hasSeveralFonts.asState().value }
        font(s.mainFont, R.string.font_main, R.string.font_main_description, obstacle = needs(R.string.fonts_several_label) { !hasSeveral() })
        switch(s.hasSeveralFonts, R.string.fonts_several_label, R.string.fonts_several_description)
        font(s.fontWorkspace, R.string.font_for_names, isVisible = hasSeveral)
        font(s.fontHeading, R.string.font_for_headings, isVisible = hasSeveral)
        font(s.fontHeadingMedium, R.string.font_for_buttons, isVisible = hasSeveral)
        font(s.fontBody, R.string.font_for_text, isVisible = hasSeveral)
        font(s.fontBodyMedium, R.string.font_for_important_text, isVisible = hasSeveral)
    }
    group(R.string.animations_label) {
        choice(s.animationDuration, R.string.animation_speed_label, AnimationSpeed.options, R.string.animation_speed_description)
        choice(s.closingAppOverlay, R.string.app_closing_animation, ClosingEffect.entries.map { Option(it) { text(it.label) } }, R.string.app_closing_animation_description, isVisible = { s.enableGnc.asState().value })
    }
}

/** What icons look like on the home screen, in the dock and in the app drawer. */
internal fun iconsPage(s: UltimateSettings, context: Context) = page(R.string.icons) {
    group(R.string.icons_look) {
        link(Route.IconPack, R.string.icon_pack, R.string.icon_pack_description) {
            val chosen by s.iconPackPackage.asState()
            IconPacks.INSTANCE.get(context)[chosen]?.label ?: text(R.string.system_icons)
        }
        shape(Route.Shape(), s.iconShape, R.string.icon_shape_label, R.string.icon_shape_description)
        link(Route.ThemedIcons, R.string.themed_icon_title, R.string.themed_icon_description) { text(themedIcons(s).label) }
        choice(s.darkIcons, R.string.dark_icons, DarkIcons.entries.map { Option(it) { text(it.label) } }, R.string.dark_icons_description)
        switch(s.shadowBGIcons, R.string.shadow_bg_icons_label, R.string.shadow_bg_icons_description)
    }
    group(R.string.icons_calendar) {
        switch(s.dayOnCalendars, R.string.calendar_day, R.string.calendar_day_description)
    }
    group(R.string.auto_adaptive_icons_label, R.string.adaptive_icon_background_description) {
        switch(s.wrapAdaptiveIcons, R.string.reshape_unthemed_icons_title, R.string.reshape_unthemed_icons_description)
        slider(s.coloredBackgroundLightness, R.string.background_lightness_label, 0f..1f, 0.1f, summary = R.string.background_lightness_description, obstacle = needs(R.string.reshape_unthemed_icons_title) { s.wrapAdaptiveIcons.asState().value })
    }
    group(R.string.icons_more) {
        switch(s.alwaysReloadIcons, R.string.always_reload_icons_label, R.string.always_reload_icons_description)
        warning(R.string.always_reload_icons_warning) { s.alwaysReloadIcons.asState().value }
        val icons = CustomIcons.INSTANCE.get(context)
        action(
            R.string.reset_custom_icons,
            R.string.reset_custom_icons_description,
            question = R.string.reset_custom_icons_confirmation,
            isVisible = { icons.count.collectAsStateWithLifecycle(0).value > 0 },
            onClick = { MainScope().launch { icons.clear() } },
        )
    }
}

/** Dots and numbers on icons whose app has a notification. */
internal fun dotsPage(s: UltimateSettings) = page(R.string.notification_dots) {
    val hasDots: Condition = { areDotsOn() && canSeeNotifications() }
    val hasCount: Condition = { hasDots() && s.showNotificationCount.asState().value }
    group {
        custom(R.string.notification_dots) { NotificationDotsRow() }
        switch(s.showNotificationCount, R.string.show_notification_count, R.string.show_notification_count_description, isVisible = hasDots)
    }
    group(R.string.colors, isVisible = hasDots) {
        color(s.notificationDotColor, R.string.notification_dots_color, R.string.notification_dots_color_description)
        color(s.notificationDotTextColor, R.string.notification_dots_text_color, R.string.notification_dots_text_color_description, hasCount)
        warning(R.string.notification_dots_color_contrast_warning_sometimes) {
            hasCount() && s.notificationDotColor.asState().value.followsPhone && s.notificationDotTextColor.asState().value != ColorSource.Automatic
        }
        warning(R.string.notification_dots_color_contrast_warning_always) {
            val color by s.notificationDotColor.asState()
            val textColor by s.notificationDotTextColor.asState()
            hasCount() && !(color.followsPhone && textColor != ColorSource.Automatic) && !canBeRead(textColor, color)
        }
    }
}

private val ColorSource.followsPhone get() = this !is ColorSource.Own

@Composable
private fun canBeRead(text: ColorSource, background: ColorSource): Boolean {
    val context = LocalContext.current
    val (textColor, backgroundColor) = listOf(text, background).map { it.getColor(context) }
    // 0 is a color that isn't known here
    return textColor == 0 || backgroundColor == 0 || ColorUtils.calculateContrast(textColor, backgroundColor) >= MIN_CONTRAST
}

private const val MIN_CONTRAST = 1.5

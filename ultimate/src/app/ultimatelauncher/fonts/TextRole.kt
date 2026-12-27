package app.ultimatelauncher.fonts

import androidx.annotation.IdRes
import app.ultimatelauncher.settings.Setting
import app.ultimatelauncher.settings.UltimateSettings
import com.android.launcher3.R

/**
 * The kinds of text that can have their own font.
 *
 * @property id is what layouts have as their `customFontType`.
 * @property isMedium is true if the text is a bit thicker than others.
 * @property grade makes a text of our own font clearer without more thickness.
 */
enum class TextRole(@IdRes private val id: Int, private val isMedium: Boolean = false, private val grade: Int = 0) {
    /** The names of apps and widgets. */
    ICON(R.id.font_base_icon),
    BUTTON(R.id.font_button, isMedium = true),
    HEADING(R.id.font_heading, grade = 100),
    HEADING_MEDIUM(R.id.font_heading_medium, isMedium = true),
    BODY(R.id.font_body),
    BODY_MEDIUM(R.id.font_body_medium, isMedium = true, grade = 100),
    ;

    /** What this kind of text looks like if everything has the same [font]. */
    fun of(font: LauncherFont): LauncherFont {
        val fitting = if (isMedium) font.with(weight = font.weight + MEDIUM) else font
        return if (fitting is FlexFont) fitting.copy(grade = grade) else fitting
    }

    /** The font that the user has chosen for this kind only. */
    fun getOwnSetting(s: UltimateSettings): Setting<LauncherFont> = when (this) {
        ICON -> s.fontWorkspace
        HEADING -> s.fontHeading
        BUTTON, HEADING_MEDIUM -> s.fontHeadingMedium
        BODY -> s.fontBody
        BODY_MEDIUM -> s.fontBodyMedium
    }

    fun getFont(s: UltimateSettings): LauncherFont {
        val font = if (s.hasSeveralFonts.value) getOwnSetting(s).value else of(s.mainFont.value)
        return if (this == ICON && s.boldNames.value && font.weight < LauncherFont.BOLD) font.with(weight = LauncherFont.BOLD) else font
    }

    companion object {
        /** How much thicker something is that has to stand out a bit. */
        internal const val MEDIUM = 100

        fun find(@IdRes id: Int) = entries.find { it.id == id }
    }
}

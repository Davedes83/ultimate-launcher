package app.ultimatelauncher.fonts

import app.ultimatelauncher.settings.UltimateSettings

/**
 * Google's layouts use names like "variable-title-large-emphasized" for the fonts of their own phones.
 * Here they get the font of the launcher.
 */
internal object StyleFont {
    private const val PREFIX = "variable-"
    private const val EMPHASIZED = "-emphasized"

    /** The size of the text that each style is made for. */
    private val sizes = mapOf(
        "display-large" to 57, "display-medium" to 45, "display-small" to 36,
        "headline-large" to 32, "headline-medium" to 28, "headline-small" to 24,
        "title-large" to 22, "title-medium" to 16, "title-small" to 14,
        "body-large" to 16, "body-medium" to 14, "body-small" to 12,
        "label-large" to 14, "label-medium" to 12, "label-small" to 11,
    )

    /** Returns null if [name] isn't one of these styles. The [role] of the text decides which font the user has chosen for it. */
    fun find(name: String?, role: TextRole?, s: UltimateSettings): LauncherFont? {
        val style = name?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX) ?: return null
        val size = sizes[style.removeSuffix(EMPHASIZED)] ?: return null
        val kind = style.substringBefore('-')
        val base = when (role) {
            TextRole.ICON -> TextRole.ICON
            TextRole.BODY, TextRole.BODY_MEDIUM -> TextRole.BODY
            TextRole.BUTTON, TextRole.HEADING, TextRole.HEADING_MEDIUM -> TextRole.HEADING
            null -> if (kind == "body" || kind == "label") TextRole.BODY else TextRole.HEADING
        }
        val font = base.getFont(s)
        val emphasis = when {
            kind == "title" -> 1
            style.endsWith(EMPHASIZED) -> if (kind == "label") 2 else 1
            else -> if (kind == "label") 1 else 0
        }
        val fitting = font.with(weight = font.weight + emphasis * TextRole.MEDIUM)
        return if (fitting is FlexFont) fitting.copy(grade = 0, opticalSize = size) else fitting
    }
}

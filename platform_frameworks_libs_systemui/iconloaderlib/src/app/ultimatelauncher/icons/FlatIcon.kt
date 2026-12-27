package app.ultimatelauncher.icons

import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableWrapper

/** An icon that isn't adaptive, with what the launcher has to know about it. */
class FlatIcon(
    icon: Drawable,
    /** Icon packs and the user choose icons that already look right, so they're never put on a background. */
    val keepsShape: Boolean,
    override val themedLayer: Drawable? = null,
    override val themedSource: Drawable? = null,
) : DrawableWrapper(icon),
    ThemedVersion {

    companion object {
        @JvmStatic
        fun keepsShape(icon: Drawable) = icon is FlatIcon && icon.keepsShape
    }
}

/** An icon that knows where its themed version comes from. */
interface ThemedVersion {
    /** A picture whose color doesn't matter. */
    val themedLayer: Drawable?

    /** Another icon that is used in its place while icons are themed. */
    val themedSource: Drawable?

    /** The user chose this icon for an app and wants to see exactly this one, so it's never themed. */
    val isChosen: Boolean get() = false
}

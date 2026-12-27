package app.ultimatelauncher.icons

import android.content.Context
import android.content.res.Resources
import android.graphics.Path
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.graphics.PathParser
import app.ultimatelauncher.icons.CornerStyle.CUT
import app.ultimatelauncher.icons.CornerStyle.HEXAGON
import app.ultimatelauncher.icons.CornerStyle.IOS
import app.ultimatelauncher.icons.CornerStyle.ONE_UI
import app.ultimatelauncher.icons.CornerStyle.ROUND
import app.ultimatelauncher.icons.CornerStyle.SOFT_3
import com.android.launcher3.R
import com.android.launcher3.graphics.ShapeDelegate
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.shapes.ShapesProvider

/** The shape of icons or folders. */
class IconShape private constructor(
    /** What is saved in the settings. */
    val key: String,
    @StringRes val label: Int,
    /** The outline in a square of 100 x 100. */
    val outline: String,
    /** Only for shapes that are a square with other corners. */
    val corners: Corners?,
) {
    private constructor(key: String, @StringRes label: Int, corners: Corners) : this(key, label, corners.getOutline(), corners)

    private constructor(key: String, @StringRes label: Int, corner: Corner) : this(key, label, Corners(corner))

    /** Made by the user. */
    constructor(corners: Corners) : this(corners.toString(), R.string.custom, corners)

    val isFromPhone get() = key == PHONE

    val isCustom get() = label == R.string.custom

    fun getPath(): Path = parse(outline) ?: Path().apply { addCircle(50f, 50f, 50f, Path.Direction.CW) }

    /** The same shape for Google's code, which also opens folders with it. */
    fun toDelegate(): ShapeDelegate {
        val radius = corners?.radius
        if (radius == 1f) return ShapeDelegate.Circle()
        if (radius != null) return ShapeDelegate.RoundedSquare(radius)
        if (!isFromPhone) {
            try {
                return ShapeDelegate.GenericPathShape(outline)
            } catch (e: RuntimeException) {
                Log.e(TAG, "Can't use the outline of $key", e)
            }
        }
        // Many phones have a circle or a rounded square, which is faster to draw than any other shape
        return ShapeDelegate.pickBestShape(outline)
    }

    override fun equals(other: Any?) = other is IconShape && key == other.key && outline == other.outline

    override fun hashCode() = 31 * key.hashCode() + outline.hashCode()

    override fun toString() = key

    companion object {
        private const val TAG = "IconShape"
        private const val PHONE = "system"

        val CIRCLE = IconShape("circle", R.string.icon_shape_circle, Corner(ROUND, 1f))

        /** All shapes to choose from, apart from the ones of the phone and the user. */
        val all = listOf(
            CIRCLE,
            IconShape("squircle", R.string.icon_shape_squircle, Corner(SOFT_3, 1f)),
            IconShape("sammy", R.string.icon_shape_sammy, Corner(ONE_UI, 1f)),
            IconShape("cupertino", R.string.icon_shape_cupertino, Corner(IOS, 1f)),
            IconShape("roundedSquare", R.string.icon_shape_rounded_square, Corner(ROUND, .6f)),
            IconShape("square", R.string.icon_shape_square, Corner(ROUND, .16f)),
            IconShape("sharpSquare", R.string.icon_shape_sharp_square, Corner(ROUND, 0f)),
            IconShape("teardrop", R.string.icon_shape_teardrop, Corner(ROUND, 1f).let { Corners(it, it, it, Corner(ROUND, .3f)) }),
            IconShape("cylinder", R.string.icon_shape_cylinder, Corner(ROUND, 1f, .6f)),
            IconShape("egg", R.string.icon_shape_egg, Corners(Corner(ROUND, 1f), Corner(ROUND, 1f), Corner(ROUND, .75f), Corner(ROUND, .75f))),
            IconShape("leaf", R.string.icon_shape_leaf, Corners(Corner(ROUND, 0f), Corner(ROUND, .65f), Corner(ROUND, .65f), Corner(ROUND, 0f))),
            IconShape("stretched", R.string.icon_shape_stretched, Corners(Corner(ROUND, 1f), Corner(ROUND, .2f), Corner(ROUND, .2f), Corner(ROUND, 1f))),
            IconShape("hexagon", R.string.icon_shape_hexagon, Corner(HEXAGON, 1f, .5f)),
            ofOutline("roundedhexagon", R.string.icon_shape_roundedhexagon, "M36.1 2C44.2 -2.6 55.8 -2.6 63.9 2L84.6 14C92.7 18.6 98.5 28.7 98.5 38L98.5 62C98.5 71.3 92.7 81.4 84.6 86L63.9 98C55.8 102.6 44.2 102.6 36.1 98L15.4 86C7.3 81.4 1.5 71.3 1.5 62L1.5 38C1.5 28.7 7.3 18.6 15.4 14Z"),
            IconShape("octagon", R.string.icon_shape_octagon, Corner(CUT, .5f)),
            IconShape("diamond", R.string.icon_shape_diamond, Corner(CUT, 1f)),
            ofOutline("pebble", R.string.icon_shape_pebble, "M53 0C83 0 100 27 100 56C100 84 83 100 54 100C26 100 0 79 0 49C0 22 23 0 53 0Z"),
            ofOutline("flower", R.string.icon_shape_flower, "M50 0C55.9 0 62.7 3.8 67.8 7C72.9 10.3 76.2 15.4 80.4 19.6C84.6 23.8 89.7 27.1 93 32.2C96.2 37.3 100 44.1 100 50C100 55.9 96.2 62.7 93 67.8C89.7 72.9 84.6 76.2 80.4 80.4C76.2 84.6 72.9 89.7 67.8 93C62.7 96.2 55.9 100 50 100C44.1 100 37.3 96.2 32.2 93C27.1 89.7 23.8 84.6 19.6 80.4C15.4 76.2 10.3 72.9 7 67.8C3.8 62.7 0 55.9 0 50C0 44.1 3.8 37.3 7 32.2C10.3 27.1 15.4 23.8 19.6 19.6C23.8 15.4 27.1 10.3 32.2 7C37.3 3.8 44.1 0 50 0Z"),
            ofOutline("cloudy", R.string.icon_shape_cloudy, "M50 4.4C56.9 4.4 63.7 -0.6 70.7 0.1C77.7 0.7 87 3.3 91.8 8.2C96.7 13 99.3 22.3 99.9 29.3C100.6 36.3 95.6 43.1 95.6 50C95.6 56.9 100.6 63.7 99.9 70.7C99.3 77.7 96.7 87 91.8 91.8C87 96.7 77.7 99.3 70.7 99.9C63.7 100.6 56.9 95.6 50 95.6C43.1 95.6 36.3 100.6 29.3 99.9C22.3 99.3 13 96.7 8.2 91.8C3.3 87 0.7 77.7 0.1 70.7C-0.6 63.7 4.4 56.9 4.4 50C4.4 43.1 -0.6 36.3 0.1 29.3C0.7 22.3 3.3 13 8.2 8.2C13 3.3 22.3 0.7 29.3 0.1C36.3 -0.6 43.1 4.4 50 4.4Z"),
            ofOutline("vessel", R.string.icon_shape_vessel, "M14 0L86 0C98 0 103 14 97 28C94.5 32 94.5 34 97 38C101 45 101 55 97 62C94.5 66 94.5 68 97 72C103 86 98 100 86 100L14 100C2 100 -3 86 3 72C5.5 68 5.5 66 3 62C-1 55 -1 45 3 38C5.5 34 5.5 32 3 28C-3 14 2 0 14 0Z"),
            ofOutline("heart", R.string.icon_shape_heart, "M50 100C18 78 0 56 0 30C0 12 13 0 28 0C38 0 46 6 50 15C54 6 62 0 72 0C87 0 100 12 100 30C100 56 82 78 50 100Z"),
            ofOutline("meow", R.string.icon_shape_meow, "M50 14C57 14 64 15 70 18L86 3C91 -2 98 0 98 8L99 38C100 42 100 46 100 50C100 80 78 100 50 100C22 100 0 80 0 50C0 46 0 42 1 38L2 8C2 0 9 -2 14 3L30 18C36 15 43 14 50 14Z"),
            ofOutline("verysunny", R.string.icon_shape_very_sunny, "M50 0C53.1 0 56.4 2.2 59.2 3.7C62 5.2 64.2 7.8 67 9C69.8 10.2 73.2 9.8 76.2 10.8C79.3 11.7 83.2 12.5 85.4 14.6C87.5 16.8 88.3 20.7 89.2 23.8C90.2 26.8 89.8 30.2 91 33C92.2 35.8 94.8 38 96.3 40.8C97.8 43.6 100 46.9 100 50C100 53.1 97.8 56.4 96.3 59.2C94.8 62 92.2 64.2 91 67C89.8 69.8 90.2 73.2 89.2 76.2C88.3 79.3 87.5 83.2 85.4 85.4C83.2 87.5 79.3 88.3 76.2 89.2C73.2 90.2 69.8 89.8 67 91C64.2 92.2 62 94.8 59.2 96.3C56.4 97.8 53.1 100 50 100C46.9 100 43.6 97.8 40.8 96.3C38 94.8 35.8 92.2 33 91C30.2 89.8 26.8 90.2 23.8 89.2C20.7 88.3 16.8 87.5 14.6 85.4C12.5 83.2 11.7 79.3 10.8 76.2C9.8 73.2 10.2 69.8 9 67C7.8 64.2 5.2 62 3.7 59.2C2.2 56.4 0 53.1 0 50C0 46.9 2.2 43.6 3.7 40.8C5.2 38 7.8 35.8 9 33C10.2 30.2 9.8 26.8 10.8 23.8C11.7 20.7 12.5 16.8 14.6 14.6C16.8 12.5 20.7 11.7 23.8 10.8C26.8 9.8 30.2 10.2 33 9C35.8 7.8 38 5.2 40.8 3.7C43.6 2.2 46.9 0 50 0Z"),
            ofOutline("complexclover", R.string.icon_shape_complex_clover, "M50 9.5C52.1 4.4 56.8 0.8 62.3 0.1C67.8 -0.6 73.2 1.7 76.6 6C79.9 10.4 80.7 16.3 78.6 21.4C83.7 19.3 89.6 20.1 94 23.4C98.3 26.8 100.6 32.2 99.9 37.7C99.2 43.2 95.6 47.9 90.5 50C95.6 52.1 99.2 56.8 99.9 62.3C100.6 67.8 98.3 73.2 94 76.6C89.6 79.9 83.7 80.7 78.6 78.6C80.7 83.7 79.9 89.6 76.6 94C73.2 98.3 67.8 100.6 62.3 99.9C56.8 99.2 52.1 95.6 50 90.5C47.9 95.6 43.2 99.2 37.7 99.9C32.2 100.6 26.8 98.3 23.4 94C20.1 89.6 19.3 83.7 21.4 78.6C16.3 80.7 10.4 79.9 6 76.6C1.7 73.2 -0.6 67.8 0.1 62.3C0.8 56.8 4.4 52.1 9.5 50C4.4 47.9 0.8 43.2 0.1 37.7C-0.6 32.2 1.7 26.8 6 23.4C10.4 20.1 16.3 19.3 21.4 21.4C19.3 16.3 20.1 10.4 23.4 6C26.8 1.7 32.2 -0.6 37.7 0.1C43.2 0.8 47.9 4.4 50 9.5Z"),
            ofOutline("foursidedcookie", R.string.icon_shape_four_sided_cookie, ShapesProvider.FOUR_SIDED_COOKIE_PATH),
            ofOutline("sevensidedcookie", R.string.icon_shape_seven_sided_cookie, ShapesProvider.SEVEN_SIDED_COOKIE_PATH),
            ofOutline("arch", R.string.icon_shape_arch, ShapesProvider.ARCH_PATH),
        )

        private fun ofOutline(key: String, @StringRes label: Int, outline: String) = IconShape(key, label, outline, null)

        /** The shape that the phone has for its icons now. It can change with the theme of the phone. */
        fun ofPhone(context: Context): IconShape {
            val outline = ThemeManager.CONFIG_ICON_MASK_RES_ID.takeIf { it != Resources.ID_NULL }?.let(context::getString)
            return ofOutline(PHONE, R.string.icon_shape_system, outline?.takeIf { parse(it) != null } ?: CIRCLE.outline)
        }

        fun parse(key: String, context: Context): IconShape? = when (key) {
            PHONE -> ofPhone(context)
            else -> all.firstOrNull { it.key == key } ?: Corners.parse(key)?.let(::IconShape)
        }

        private fun parse(outline: String): Path? = try {
            PathParser.createPathFromPathData(outline).takeUnless { it.isEmpty }
        } catch (e: RuntimeException) {
            Log.e(TAG, "This isn't an outline: $outline", e)
            null
        }
    }
}

package app.ultimatelauncher.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.android.launcher3.R

/** The text styles of Material 3 with the font of the launcher. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal val typography = Typography().run {
    copy(
        displayLarge = displayLarge.medium(),
        displayMedium = displayMedium.medium(),
        displaySmall = displaySmall.medium(),
        headlineLarge = headlineLarge.bold(),
        headlineMedium = headlineMedium.bold(),
        headlineSmall = headlineSmall.bold(),
        titleLarge = titleLarge.bold(),
        titleMedium = titleMedium.bold(),
        titleSmall = titleSmall.copy(fontSize = 16.sp, lineHeight = 21.sp).withFont(FontWeight.Medium, letterSpacing = 0.sp),
        bodyLarge = bodyLarge.withFont(FontWeight.Normal, letterSpacing = 0.sp),
        bodyMedium = bodyMedium.withFont(FontWeight.Normal, letterSpacing = 0.1.sp),
        bodySmall = bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp).withFont(FontWeight.Normal, letterSpacing = 0.1.sp),
        labelLarge = labelLarge.medium(),
        labelMedium = labelMedium.medium(),
        labelSmall = labelSmall.medium(),
        displayLargeEmphasized = displayLargeEmphasized.medium(),
        displayMediumEmphasized = displayMediumEmphasized.medium(),
        displaySmallEmphasized = displaySmallEmphasized.medium(),
        headlineLargeEmphasized = headlineLargeEmphasized.medium(),
        headlineMediumEmphasized = headlineMediumEmphasized.medium(),
        headlineSmallEmphasized = headlineSmallEmphasized.medium(),
        titleLargeEmphasized = titleLargeEmphasized.medium(),
        titleMediumEmphasized = titleMediumEmphasized.medium(),
        titleSmallEmphasized = titleSmallEmphasized.medium(),
        bodyLargeEmphasized = bodyLargeEmphasized.medium(),
        bodyMediumEmphasized = bodyMediumEmphasized.medium(),
        bodySmallEmphasized = bodySmallEmphasized.medium(),
        labelLargeEmphasized = labelLargeEmphasized.withFont(FontWeight.SemiBold),
        labelMediumEmphasized = labelMediumEmphasized.withFont(FontWeight.SemiBold),
        labelSmallEmphasized = labelSmallEmphasized.withFont(FontWeight.SemiBold),
    )
}

private fun TextStyle.medium() = withFont(FontWeight.Medium)

private fun TextStyle.bold() = withFont(FontWeight(650), letterSpacing = 0.sp)

/** The font has the thickness itself, so Android doesn't have to make the letters thicker. */
@OptIn(ExperimentalTextApi::class)
private fun TextStyle.withFont(weight: FontWeight, letterSpacing: TextUnit = this.letterSpacing): TextStyle {
    val shape = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.width(100f),
        FontVariation.grade(0),
        FontVariation.opticalSizing(fontSize),
        FontVariation.Setting("ROND", 0f),
    )
    return copy(fontFamily = FontFamily(Font(R.font.googlesansflex_variable, variationSettings = shape)), letterSpacing = letterSpacing)
}

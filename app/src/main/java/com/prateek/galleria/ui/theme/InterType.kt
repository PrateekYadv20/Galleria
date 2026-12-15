package com.prateek.galleria.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.prateek.galleria.R
import kotlin.math.exp

/*
 * "App Font → Inter": SF Pro can't be shipped outside Apple's platforms, so Galleria bundles
 * Inter (SIL Open Font License, see assets/licenses/Inter-OFL.txt), the closest open design,
 * subset to Latin. One variable file covers every weight and both optical sizes: small text
 * uses the text cut, large text the tighter display cut (like SF Pro Text / SF Pro Display).
 */

private val Weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)

private fun interFamily(opticalSize: Float) = FontFamily(
    Weights.map { weight ->
        Font(
            R.font.inter,
            weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.Setting("opsz", opticalSize),
            ),
        )
    },
)

/**
 * The main pages' titles ("Galleria", "Albums", "Videos"): Inter's display cut at its heaviest
 * weight, set tight — a big, dense wordmark look like Neue Haas Grotesk Display Black. Always
 * Inter, whatever "App Font" is set to.
 */
internal val WordmarkFamily: FontFamily = FontFamily(
    Font(
        R.font.inter,
        FontWeight.Black,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.Black.weight),
            FontVariation.Setting("opsz", 32f),
        ),
    ),
)

/** Tracking for [WordmarkFamily]: tighter than Inter's usual, so the letters nearly touch. */
internal val WordmarkTracking = (-0.035f).em

/** Body and label sizes. */
private val InterText = interFamily(opticalSize = 14f)

/** Titles and headlines. */
private val InterDisplay = interFamily(opticalSize = 32f)

/** Inter's recommended tracking for a size: tighter as text grows (rsms.me/inter/dynmetrics). */
private fun tracking(sizeSp: Float) = (-0.0223f + 0.185f * exp(-0.1745f * sizeSp)).em

private fun TextStyle.inter(family: FontFamily, weight: FontWeight): TextStyle =
    copy(fontFamily = family, fontWeight = weight, letterSpacing = tracking(fontSize.value))

/**
 * The type scale with Inter and Apple-style weights: bold large titles and headlines,
 * semibold titles, medium labels, regular body text.
 */
internal val InterTypography: Typography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.inter(InterDisplay, FontWeight.Bold),
        displayMedium = t.displayMedium.inter(InterDisplay, FontWeight.Bold),
        displaySmall = t.displaySmall.inter(InterDisplay, FontWeight.Bold),
        headlineLarge = t.headlineLarge.inter(InterDisplay, FontWeight.Bold),
        headlineMedium = t.headlineMedium.inter(InterDisplay, FontWeight.Bold),
        // Dialog titles 22sp, as with the system font.
        headlineSmall = t.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp).inter(InterDisplay, FontWeight.SemiBold),
        titleLarge = t.titleLarge.inter(InterDisplay, FontWeight.SemiBold),
        titleMedium = t.titleMedium.inter(InterText, FontWeight.SemiBold),
        titleSmall = t.titleSmall.inter(InterText, FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.inter(InterText, FontWeight.Normal),
        bodyMedium = t.bodyMedium.inter(InterText, FontWeight.Normal),
        bodySmall = t.bodySmall.inter(InterText, FontWeight.Normal),
        labelLarge = t.labelLarge.inter(InterText, FontWeight.Medium),
        labelMedium = t.labelMedium.inter(InterText, FontWeight.Medium),
        labelSmall = t.labelSmall.inter(InterText, FontWeight.Medium),
    )
}

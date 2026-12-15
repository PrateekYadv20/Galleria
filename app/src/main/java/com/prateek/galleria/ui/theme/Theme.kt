package com.prateek.galleria.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.prateek.galleria.data.settings.AppFont
import com.prateek.galleria.data.settings.ThemePalette
import com.prateek.galleria.data.settings.ThemeMode

/** Whether [mode] resolves to the dark theme right now. */
@Composable
@ReadOnlyComposable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Material You needs Android 12. */
val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun GalleriaTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    extraDark: Boolean,
    /** "Color Palette": the colours while Material You is off (or unavailable). */
    palette: ThemePalette = ThemePalette.GRAPHITE,
    appFont: AppFont = AppFont.INTER,
    /** "Select font file": the imported font's file name, used with [AppFont.CUSTOM]. */
    customFontFile: String = "",
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val materialYou = dynamicColor && supportsDynamicColor
    val base = when {
        materialYou -> if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> palette.colors(darkTheme)
    }
    // Photos look best on neutral backgrounds: Material You's accents stay, its tinted canvas
    // turns white (the palettes choose their own).
    val colors = when {
        !darkTheme -> if (materialYou) base.copy(background = Color.White, surface = Color.White) else base
        extraDark -> base.extraDark()
        else -> base
    }
    val monochrome = !materialYou && palette == ThemePalette.GRAPHITE
    val typography = remember(appFont, customFontFile) {
        when (appFont) {
            AppFont.SYSTEM -> GalleriaTypography
            AppFont.INTER -> InterTypography
            // Falls back to Inter if the imported file has gone missing.
            AppFont.CUSTOM -> CustomFonts.file(context, customFontFile)
                ?.let { CustomFonts.typography(it, GalleriaTypography) }
                ?: InterTypography
        }
    }
    CompositionLocalProvider(LocalMonochrome provides monochrome) {
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}

/** Material's type scale with smaller dialog titles: 22sp (Material: 24). Top bar titles stay 22sp. */
private val GalleriaTypography: Typography = Typography().let { t ->
    t.copy(headlineSmall = t.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp))
}

/** "Use extra dark colors": pure black canvas, every surface pulled towards black. */
private fun ColorScheme.extraDark(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = lerp(surfaceVariant, Color.Black, 0.3f),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = lerp(surfaceContainerLow, Color.Black, 0.35f),
    surfaceContainer = lerp(surfaceContainer, Color.Black, 0.25f),
    surfaceContainerHigh = lerp(surfaceContainerHigh, Color.Black, 0.2f),
    surfaceContainerHighest = lerp(surfaceContainerHighest, Color.Black, 0.15f),
)

/**
 * A strong accent for filled marks with white on top (selection checks, switches): the deeper
 * of the theme's two primaries, so white stays readable in both themes.
 */
val ColorScheme.strongAccent: Color
    get() = if (background.luminance() < 0.5f) inversePrimary else primary

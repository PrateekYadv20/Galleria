package com.prateek.galleria.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.prateek.galleria.data.settings.ThemePalette

/**
 * Graphite is drawn in greys alone: switches and segmented choices then use neutral tones (a
 * light knob on a dark track and the like) instead of a colour.
 */
val LocalMonochrome = staticCompositionLocalOf { false }

/** The palette's name, as Settings shows it. */
val ThemePalette.title: String
    get() = when (this) {
        ThemePalette.GRAPHITE -> "Graphite"
        ThemePalette.OCEAN -> "Ocean"
        ThemePalette.FOREST -> "Forest"
        ThemePalette.SUNSET -> "Sunset"
        ThemePalette.LAVENDER -> "Lavender"
        ThemePalette.ROSE -> "Rose"
    }

/** The palette's colours for the light or dark theme. */
fun ThemePalette.colors(dark: Boolean): ColorScheme = when (this) {
    ThemePalette.GRAPHITE -> if (dark) GraphiteDark else GraphiteLight
    ThemePalette.OCEAN -> if (dark) OceanDark else OceanLight
    ThemePalette.FOREST -> if (dark) ForestDark else ForestLight
    ThemePalette.SUNSET -> if (dark) SunsetDark else SunsetLight
    ThemePalette.LAVENDER -> if (dark) LavenderDark else LavenderLight
    ThemePalette.ROSE -> if (dark) RoseDark else RoseLight
}

/** What goes on top of [strongAccent] (ticks, labels): dark on a light accent, white on a deep one. */
val ColorScheme.onStrongAccent: Color
    get() = if (strongAccent.luminance() > 0.5f) Color(0xFF141414) else Color.White

/**
 * The accent where the backdrop is always dark (the video player's panels and menu): a
 * near-black accent (Graphite, light theme) would vanish there, so it turns white.
 */
val ColorScheme.accentOnDark: Color
    get() = if (strongAccent.luminance() < 0.1f) Color(0xFFEDEDED) else strongAccent

private val LightText = Color(0xFF111418)
private val DarkText = Color(0xFFECEEF1)

/** Greys only, after the reference: off-white page and white boxes, or near-black with dark grey boxes. */
private val GraphiteLight = lightColorScheme(
    primary = Color(0xFF1A1A1A),
    onPrimary = Color.White,
    inversePrimary = Color(0xFFE6E6E6),
    background = Color(0xFFF8F8F8),
    surface = Color(0xFFF8F8F8),
    surfaceVariant = Color(0xFFEFEFEF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCFCFC),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF2F2F2),
    surfaceContainerHighest = Color(0xFFE8E8E8),
    secondaryContainer = Color(0xFFE0E0E0),
    onSecondaryContainer = Color(0xFF111111),
    onBackground = Color(0xFF1A1A1A),
    onSurface = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFF555555),
    outline = Color(0xFF8C8C8C),
    outlineVariant = Color(0xFFDADADA),
)

private val GraphiteDark = darkColorScheme(
    primary = Color(0xFFEDEDED),
    onPrimary = Color(0xFF111111),
    inversePrimary = Color(0xFFEDEDED),
    background = Color(0xFF101010),
    surface = Color(0xFF101010),
    surfaceVariant = Color(0xFF1E1E1E),
    surfaceContainerLowest = Color(0xFF0A0A0A),
    surfaceContainerLow = Color(0xFF161616),
    surfaceContainer = Color(0xFF1C1C1C),
    surfaceContainerHigh = Color(0xFF262626),
    surfaceContainerHighest = Color(0xFF303030),
    secondaryContainer = Color(0xFF3A3A3A),
    onSecondaryContainer = Color(0xFFEDEDED),
    onBackground = Color(0xFFE8E8E8),
    onSurface = Color(0xFFE8E8E8),
    onSurfaceVariant = Color(0xFFB0B0B0),
    outline = Color(0xFF8A8A8A),
    outlineVariant = Color(0xFF3A3A3A),
)

/** The blue Galleria had before palettes. */
private val OceanLight = lightColorScheme(
    primary = Color(0xFF3B82F6),
    inversePrimary = Color(0xFF9CC2FF),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F3F5),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF1F3F5),
    surfaceContainerHigh = Color(0xFFEBEDF0),
    surfaceContainerHighest = Color(0xFFE4E6EA),
    secondaryContainer = Color(0xFFDCE6F7),
    onSecondaryContainer = Color(0xFF111C2B),
    onBackground = LightText,
    onSurface = LightText,
    onSurfaceVariant = Color(0xFF5C6370),
    outline = Color(0xFF737B88),
    outlineVariant = Color(0xFFD5DAE1),
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF7FB2FF),
    inversePrimary = Color(0xFF3B82F6),
    background = Color(0xFF121316),
    surface = Color(0xFF121316),
    surfaceVariant = Color(0xFF1F2124),
    surfaceContainerLowest = Color(0xFF0C0D0F),
    surfaceContainerLow = Color(0xFF17181B),
    surfaceContainer = Color(0xFF1C1D20),
    surfaceContainerHigh = Color(0xFF26272B),
    surfaceContainerHighest = Color(0xFF313236),
    secondaryContainer = Color(0xFF3A4253),
    onSecondaryContainer = Color(0xFFDCE4F5),
    onBackground = DarkText,
    onSurface = DarkText,
    onSurfaceVariant = Color(0xFFAAB0BA),
    outline = Color(0xFF8C939E),
    outlineVariant = Color(0xFF3A3D42),
)

private val ForestLight = lightColorScheme(
    primary = Color(0xFF15803D),
    inversePrimary = Color(0xFF86D9A8),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFEEF4F0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6FAF7),
    surfaceContainer = Color(0xFFEEF4F0),
    surfaceContainerHigh = Color(0xFFE6EEE9),
    surfaceContainerHighest = Color(0xFFDDE7E0),
    secondaryContainer = Color(0xFFD3EBDD),
    onSecondaryContainer = Color(0xFF0F2A1B),
    onBackground = LightText,
    onSurface = LightText,
    onSurfaceVariant = Color(0xFF56635B),
    outline = Color(0xFF6F7D74),
    outlineVariant = Color(0xFFD3DED7),
)

private val ForestDark = darkColorScheme(
    primary = Color(0xFF6FD39A),
    inversePrimary = Color(0xFF15803D),
    background = Color(0xFF0F1311),
    surface = Color(0xFF0F1311),
    surfaceVariant = Color(0xFF1B211D),
    surfaceContainerLowest = Color(0xFF0A0D0B),
    surfaceContainerLow = Color(0xFF141915),
    surfaceContainer = Color(0xFF18201B),
    surfaceContainerHigh = Color(0xFF212A24),
    surfaceContainerHighest = Color(0xFF2B362F),
    secondaryContainer = Color(0xFF24402F),
    onSecondaryContainer = Color(0xFFD5F2E0),
    onBackground = DarkText,
    onSurface = DarkText,
    onSurfaceVariant = Color(0xFFA7B5AC),
    outline = Color(0xFF869489),
    outlineVariant = Color(0xFF34403A),
)

private val SunsetLight = lightColorScheme(
    primary = Color(0xFFC2410C),
    inversePrimary = Color(0xFFFFB98F),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFF8F1EC),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCF8F5),
    surfaceContainer = Color(0xFFF7EFE9),
    surfaceContainerHigh = Color(0xFFF1E6DE),
    surfaceContainerHighest = Color(0xFFEADCD2),
    secondaryContainer = Color(0xFFF9DCC8),
    onSecondaryContainer = Color(0xFF3B1D0B),
    onBackground = LightText,
    onSurface = LightText,
    onSurfaceVariant = Color(0xFF6B5D53),
    outline = Color(0xFF85776D),
    outlineVariant = Color(0xFFE6D9CF),
)

private val SunsetDark = darkColorScheme(
    primary = Color(0xFFFFA36B),
    inversePrimary = Color(0xFFC2410C),
    background = Color(0xFF14100D),
    surface = Color(0xFF14100D),
    surfaceVariant = Color(0xFF221B16),
    surfaceContainerLowest = Color(0xFF0D0A08),
    surfaceContainerLow = Color(0xFF1A1511),
    surfaceContainer = Color(0xFF201914),
    surfaceContainerHigh = Color(0xFF2A211B),
    surfaceContainerHighest = Color(0xFF352A22),
    secondaryContainer = Color(0xFF4A2E1C),
    onSecondaryContainer = Color(0xFFFBE0CF),
    onBackground = DarkText,
    onSurface = DarkText,
    onSurfaceVariant = Color(0xFFBBAA9E),
    outline = Color(0xFF9C8B7F),
    outlineVariant = Color(0xFF463A31),
)

private val LavenderLight = lightColorScheme(
    primary = Color(0xFF7C3AED),
    inversePrimary = Color(0xFFC4B5FD),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFF3F0FA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9F7FD),
    surfaceContainer = Color(0xFFF2EFF9),
    surfaceContainerHigh = Color(0xFFEBE6F5),
    surfaceContainerHighest = Color(0xFFE2DCF0),
    secondaryContainer = Color(0xFFE4DBFB),
    onSecondaryContainer = Color(0xFF23164A),
    onBackground = LightText,
    onSurface = LightText,
    onSurfaceVariant = Color(0xFF5F5870),
    outline = Color(0xFF7A7389),
    outlineVariant = Color(0xFFDCD6E8),
)

private val LavenderDark = darkColorScheme(
    primary = Color(0xFFC4B5FD),
    inversePrimary = Color(0xFF7C3AED),
    background = Color(0xFF121017),
    surface = Color(0xFF121017),
    surfaceVariant = Color(0xFF1F1B27),
    surfaceContainerLowest = Color(0xFF0B0A0F),
    surfaceContainerLow = Color(0xFF17141D),
    surfaceContainer = Color(0xFF1D1925),
    surfaceContainerHigh = Color(0xFF26212F),
    surfaceContainerHighest = Color(0xFF302A3B),
    secondaryContainer = Color(0xFF3B2F5C),
    onSecondaryContainer = Color(0xFFE6DEFF),
    onBackground = DarkText,
    onSurface = DarkText,
    onSurfaceVariant = Color(0xFFB1AAC0),
    outline = Color(0xFF918AA0),
    outlineVariant = Color(0xFF3D374A),
)

private val RoseLight = lightColorScheme(
    primary = Color(0xFFBE185D),
    inversePrimary = Color(0xFFF9A8D4),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFFAF0F4),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFDF7F9),
    surfaceContainer = Color(0xFFF9EEF3),
    surfaceContainerHigh = Color(0xFFF4E4EB),
    surfaceContainerHighest = Color(0xFFEDD8E2),
    secondaryContainer = Color(0xFFFBD5E6),
    onSecondaryContainer = Color(0xFF3D0B22),
    onBackground = LightText,
    onSurface = LightText,
    onSurfaceVariant = Color(0xFF6E5560),
    outline = Color(0xFF887079),
    outlineVariant = Color(0xFFE9D6DE),
)

private val RoseDark = darkColorScheme(
    primary = Color(0xFFF9A8D4),
    inversePrimary = Color(0xFFBE185D),
    background = Color(0xFF150E11),
    surface = Color(0xFF150E11),
    surfaceVariant = Color(0xFF241A1F),
    surfaceContainerLowest = Color(0xFF0D090B),
    surfaceContainerLow = Color(0xFF1B1317),
    surfaceContainer = Color(0xFF22171C),
    surfaceContainerHigh = Color(0xFF2C1F25),
    surfaceContainerHighest = Color(0xFF37272F),
    secondaryContainer = Color(0xFF4F1F36),
    onSecondaryContainer = Color(0xFFFDDCEB),
    onBackground = DarkText,
    onSurface = DarkText,
    onSurfaceVariant = Color(0xFFBDA6B0),
    outline = Color(0xFFA08C95),
    outlineVariant = Color(0xFF48363E),
)

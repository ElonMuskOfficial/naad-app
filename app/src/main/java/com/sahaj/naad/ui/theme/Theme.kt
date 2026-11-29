package com.sahaj.naad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * One theme, always dark, like YouTube Music: black page, grey surfaces, and YouTube Music's red
 * (#FF0033) as the primary colour: the Play button, seek and progress bars, liked hearts and the
 * active shuffle/repeat icons. There is no Material You (dynamic colour) and no light scheme on
 * purpose; the palette is the design.
 */
private val NaadColorScheme = darkColorScheme(
    primary = Red,
    onPrimary = White,
    primaryContainer = Grey800,
    onPrimaryContainer = White,
    secondary = Grey300,
    onSecondary = Black,
    // Also the unplayed part of sliders.
    secondaryContainer = Grey700,
    onSecondaryContainer = White,
    tertiary = Red,
    onTertiary = White,
    background = Black,
    onBackground = White,
    surface = Black,
    onSurface = White,
    surfaceVariant = Grey850,
    onSurfaceVariant = Grey300,
    surfaceDim = Black,
    surfaceBright = Grey800,
    surfaceContainerLowest = Black,
    surfaceContainerLow = Grey950,
    // Mini player and navigation bar.
    surfaceContainer = Grey900,
    surfaceContainerHigh = Grey850,
    surfaceContainerHighest = Grey800,
    outline = Grey500,
    outlineVariant = Grey800,
    // Elevation shows as lighter grey from the container colours above, not a white tint.
    surfaceTint = Black,
)

@Composable
fun NaadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NaadColorScheme,
        typography = Typography,
        content = content,
    )
}

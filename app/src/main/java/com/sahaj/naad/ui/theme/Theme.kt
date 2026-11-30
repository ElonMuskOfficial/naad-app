package com.sahaj.naad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * The app is dark only, in black, white and grey: a custom Material 3 colour scheme (the supported way to give a
 * Material app its own colours), so every component picks its colours up from the role it uses and none are
 * set anywhere else. There is no light scheme, no switching with the system setting and no dynamic (wallpaper)
 * colour, so it looks the same on every phone. The error roles keep Material's defaults.
 */
private val NaadColorScheme = darkColorScheme(
    // White is the main colour: the play button, the progress and seek bars, the selected states.
    primary = White,
    onPrimary = Ink,
    primaryContainer = Grey39,
    onPrimaryContainer = GreyF1,
    secondary = GreyAA,
    onSecondary = Ink,
    // Selected chips and navigation items, tonal buttons, the unplayed part of a progress bar.
    secondaryContainer = Grey4A,
    onSecondaryContainer = GreyF1,
    tertiary = GreyAA,
    onTertiary = Ink,
    tertiaryContainer = Grey34,
    onTertiaryContainer = GreyF1,

    background = Black,
    onBackground = GreyF1,
    surface = Black,
    onSurface = GreyF1,
    // Kept different from every container colour below: a component finds its text colour by looking up which
    // role its container colour equals, and two roles with the same colour would give it the wrong one.
    surfaceVariant = Grey2E,
    onSurfaceVariant = GreyAA,
    surfaceDim = Black,
    surfaceBright = Grey34,
    surfaceContainerLowest = Black,
    // One grey for every container, YouTube Music's search input and chip colour (#1A1A1A): the search bar (High),
    // the bottom bar and the mini player (Container), the search pills, the Shuffle button and the song menu sheet
    // (Low) and the queue sheet (High) all match. Container roles share one text colour (onSurface), so giving them
    // the same value is safe.
    surfaceContainerLow = Grey1A,
    surfaceContainer = Grey1A,
    surfaceContainerHigh = Grey1A,
    // Kept lighter: the playing song's row in the queue sits on the queue sheet and must stand out from it.
    surfaceContainerHighest = Grey2B,
    outline = Grey90,
    outlineVariant = Grey34,
    inverseSurface = GreyF1,
    inverseOnSurface = Ink,
    // Elevation shows as the container colours above, not as a tint.
    surfaceTint = Black,
    scrim = Black,
)

@Composable
fun NaadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NaadColorScheme,
        typography = Typography,
        content = content,
    )
}

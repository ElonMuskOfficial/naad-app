package com.sahaj.naad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * One theme, always dark, using YouTube Music's colour roles (docs/colour-scheme.md):
 * a black page, grey surfaces, white as the primary colour (every main action is a white shape with dark
 * content), and white-to-grey text. There is no Material You (dynamic colour) and no light scheme on
 * purpose; the palette is the design.
 */
private val NaadColorScheme = darkColorScheme(
    // White is the primary colour: the Play button, selected chips, progress and seek bars.
    primary = White,
    onPrimary = Ink,
    // A secondary button sits next to a white primary one.
    primaryContainer = Grey39,
    onPrimaryContainer = Grey_F1,
    secondary = GreyAA,
    onSecondary = Ink,
    // The progress line's track, and a selected segment of a switch.
    secondaryContainer = Grey4A,
    onSecondaryContainer = Grey_F1,
    // Links and calls to action.
    tertiary = Blue,
    onTertiary = Ink,

    background = Black,
    onBackground = Grey_F1,
    surface = Black,
    onSurface = Grey_F1,
    surfaceVariant = Grey1D,
    onSurfaceVariant = GreyAA,
    surfaceDim = Black,
    surfaceBright = Grey34,
    surfaceContainerLowest = Black,
    surfaceContainerLow = Grey1A,      // search bar, browse tiles
    surfaceContainer = Grey1D,         // navigation bar, chips, pills, menus
    surfaceContainerHigh = Grey21,     // queue sheet, cards, mini player
    surfaceContainerHighest = Grey2B,  // the current row in the queue
    // Tertiary text such as empty-state messages, and the divider colour.
    outline = Grey90,
    outlineVariant = Grey34,
    // Tooltips and the snackbar are light with dark text.
    inverseSurface = Grey_F1,
    inverseOnSurface = Ink,
    // Elevation shows as the container colours above, not as a tint.
    surfaceTint = Black,
    scrim = Black,
)

/**
 * How much of the on-surface colour is laid over the artwork-tinted player backdrop for each kind of control
 * (measured on YouTube Music): action buttons 9%, the unplayed part of the seek bar 18%, the drag handle 30%.
 */
object BackdropOverlay {
    const val Chip = 0.09f
    const val Track = 0.18f
    const val Handle = 0.30f
}

@Composable
fun NaadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NaadColorScheme,
        typography = Typography,
        content = content,
    )
}

package com.sahaj.naad.ui.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * How much a modal sheet darkens the screen behind it. Material's default is the scrim colour at 32%; YouTube Music
 * dims to about 45% (measured from its song menu: its #1A1A1A search bar shows as #0E0E0E behind the sheet), which
 * keeps the page behind clearly in the background. Passed to every modal sheet as its `scrimColor`.
 */
val sheetScrim: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)

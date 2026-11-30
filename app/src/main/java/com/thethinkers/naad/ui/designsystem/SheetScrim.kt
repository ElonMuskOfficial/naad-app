package com.thethinkers.naad.ui.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * How much a modal sheet darkens the screen behind it: the scrim colour at 45% (Material's default is 32%), which
 * keeps the page behind clearly in the background. Passed to every modal sheet as its `scrimColor`.
 */
val sheetScrim: Color
    @Composable
    @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)

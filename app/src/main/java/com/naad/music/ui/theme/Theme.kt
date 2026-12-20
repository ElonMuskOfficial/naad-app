package com.naad.music.ui.theme

import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable

/**
 * Material 3 Expressive, dark only.
 *
 * - Colours: [NaadColorScheme] (SchemeVibrant from `#FF0033`); components take their colours from the roles they use.
 * - Motion: the expressive spring scheme.
 * - Type: Material's default [androidx.compose.material3.Typography], which already has the emphasized styles the
 *   design uses (`headlineSmallEmphasized`, `titleSmallEmphasized`, …).
 * - Shapes: Material's defaults, which already include `largeIncreased`, `extraLargeIncreased` and
 *   `extraExtraLarge` (4/8/12/16/20/28/32/48 dp, checked against androidx `ShapeTokens`).
 */
@Composable
fun NaadTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = NaadColorScheme,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}

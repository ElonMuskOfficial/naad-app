package com.naad.music.ui.designsystem

import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass

/**
 * The space between the window's edges and its content, from Material's breakpoints: 16 dp on compact windows
 * (phone portrait, under 600 dp wide) and 24 dp from the medium breakpoint up (landscape, foldables, tablets).
 * Provided once by the app shell from the window size; read it with [screenMargin].
 */
val LocalScreenMargin = staticCompositionLocalOf { 16.dp }

fun screenMarginFor(adaptiveInfo: WindowAdaptiveInfo): Dp =
    if (adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)) 24.dp else 16.dp

/** The current window's margin; see [LocalScreenMargin]. */
@Composable
@ReadOnlyComposable
fun screenMargin(): Dp = LocalScreenMargin.current

/**
 * Whether the window is at least Material's expanded width (840 dp: tablets, an unfolded foldable in landscape). The
 * app then keeps Now Playing in a pane beside the content and gives the full player two columns.
 */
@Composable
fun isExpandedWidth(): Boolean =
    currentWindowAdaptiveInfoV2().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

/**
 * Whether Now Playing gets its own pane beside the content: an expanded-width window that is also at least Material's
 * medium height (480 dp). A phone in landscape is wide but short, so it keeps the mini player instead.
 */
@Composable
fun hasNowPlayingPane(): Boolean = isExpandedWidth() && !isShortWindow()

/** Whether the window is shorter than Material's medium height (480 dp): a phone in landscape, a split screen. */
@Composable
fun isShortWindow(): Boolean =
    !currentWindowAdaptiveInfoV2().windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

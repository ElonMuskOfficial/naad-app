package com.naad.music.ui.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

/** The song loaded in the player ([id], null when none) and whether it is playing or paused. */
@Immutable
data class NowPlaying(val id: String? = null, val isPlaying: Boolean = false)

/**
 * Provided once by the app shell so every [TrackRow] can mark the song in the player, with bars that move while it
 * plays and stand still while it is paused, without each screen passing it down.
 */
val LocalNowPlaying = compositionLocalOf { NowPlaying() }

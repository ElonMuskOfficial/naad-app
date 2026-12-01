package com.naad.music.ui.common

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Where a song can send the user: its artist's page or its album. Provided once by the app shell, so the song menu
 * and the full player can offer "Go to artist" / "Go to album" without every screen passing navigation down. Opening
 * a page also shrinks the full player (and closes the queue), as YouTube Music does.
 */
@Stable
class TrackNavigation(val openArtist: (String) -> Unit, val openAlbum: (String) -> Unit)

/** Null outside the app shell (previews, tests that don't need it): the options are then simply not shown. */
val LocalTrackNavigation = staticCompositionLocalOf<TrackNavigation?> { null }

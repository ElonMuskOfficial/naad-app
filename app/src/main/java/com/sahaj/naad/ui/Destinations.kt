package com.sahaj.naad.ui

import com.sahaj.naad.model.Album
import com.sahaj.naad.model.Artist
import com.sahaj.naad.model.MediaEntity
import com.sahaj.naad.model.Playlist
import com.sahaj.naad.model.Track

/** Where screens can send the user. Built once in [NaadApp] over the navigation back stack. */
class Destinations(
    val openAlbum: (String) -> Unit,
    val openArtist: (String) -> Unit,
    val openPlaylist: (String) -> Unit,
    val back: () -> Unit,
    /** Opens the full player, for a screen that has just started something. */
    val openPlayer: () -> Unit,
    /** Switches to the Home tab, as YouTube Music's search back arrow does. */
    val goHome: () -> Unit,
) {
    /** Opens the detail screen for an album, artist or playlist. Songs play instead; callers handle those. */
    fun open(entity: MediaEntity) {
        when (entity) {
            is Album -> openAlbum(entity.id)
            is Artist -> openArtist(entity.id)
            is Playlist -> openPlaylist(entity.id)
            is Track -> Unit
        }
    }
}

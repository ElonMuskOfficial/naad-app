package com.thethinkers.naad.ui

import com.thethinkers.naad.model.Album
import com.thethinkers.naad.model.Artist
import com.thethinkers.naad.model.MediaEntity
import com.thethinkers.naad.model.Playlist
import com.thethinkers.naad.model.Track

/** Where screens can send the user. Built once in [NaadApp] over the navigation back stack. */
class Destinations(
    val openAlbum: (String) -> Unit,
    val openArtist: (String) -> Unit,
    val openPlaylist: (String) -> Unit,
    val back: () -> Unit,
    /** Opens the full player, for a screen that has just started something. */
    val openPlayer: () -> Unit,
    /** Switches to the Home tab. */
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

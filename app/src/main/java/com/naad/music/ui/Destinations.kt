package com.naad.music.ui

import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.MediaEntity
import com.naad.music.model.MoreLink
import com.naad.music.model.Playlist
import com.naad.music.model.PodcastShow
import com.naad.music.model.RadioStation
import com.naad.music.model.Track

/** Where screens can send the user. Built once in [NaadApp] over the navigation back stack. */
class Destinations(
    val openAlbum: (String) -> Unit,
    val openArtist: (String) -> Unit,
    val openPlaylist: (String) -> Unit,
    /** An artist's full song list: the artist's id and name. */
    val openArtistSongs: (String, String) -> Unit,
    /** The music languages page. */
    val openLanguages: () -> Unit,
    /** Settings (languages, autoplay, audio quality). */
    val openSettings: () -> Unit,
    /** A row's full list (its "See all"). */
    val openSeeAll: (title: String, more: MoreLink) -> Unit,
    val back: () -> Unit,
    /** Opens the full player, for a screen that has just started something. */
    val openPlayer: () -> Unit,
    /** Switches to the Home tab. */
    val goHome: () -> Unit,
    /** Starts a radio station and opens the player, or shows a message if JioSaavn has no songs for it. */
    val playStation: (RadioStation) -> Unit,
) {
    /**
     * Opens the detail screen for an album, artist or playlist, or starts a radio station. Songs play instead; callers
     * handle those, because what plays with them depends on the screen.
     */
    fun open(entity: MediaEntity) {
        when (entity) {
            is Album -> openAlbum(entity.id)
            is Artist -> openArtist(entity.id)
            is Playlist -> openPlaylist(entity.id)
            is RadioStation -> playStation(entity)
            // The Show screen comes in step 6.3; until then no screen lists shows.
            is PodcastShow -> Unit
            is Track -> Unit
        }
    }
}

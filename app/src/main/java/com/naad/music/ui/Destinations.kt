package com.naad.music.ui

import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.MediaEntity
import com.naad.music.model.MoreLink
import com.naad.music.model.Playlist
import com.naad.music.model.PodcastShow
import com.naad.music.model.RadioStation
import com.naad.music.model.Section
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
    /** Settings' Streaming Quality page. */
    val openStreamingQuality: () -> Unit,
    /** A row's full list (its "See all"). */
    val openSeeAll: (title: String, more: MoreLink) -> Unit,
    val back: () -> Unit,
    /** Opens the full player, for a screen that has just started something. */
    val openPlayer: () -> Unit,
    /** Switches to the Home tab. */
    val goHome: () -> Unit,
    /** Starts a radio station and opens the player, or shows a message if JioSaavn has no songs for it. */
    val playStation: (RadioStation) -> Unit,
    /** A podcast's page (the Show page): the show's id. */
    val openShow: (String) -> Unit,
    /** A Podcasts row's full list (its "See all"), paged through `podcastMore`. */
    val openPodcastSeeAll: (Section) -> Unit,
    /** Switches to the Search tab (My Library's "Browse"). */
    val openSearch: () -> Unit,
    /** My Library's song pages: Liked Songs, Recently Played, and one of the user's own playlists by its id. */
    val openLikedSongs: () -> Unit,
    val openRecentlyPlayed: () -> Unit,
    val openUserPlaylist: (Long) -> Unit,
    /** The Browse page (all of JioSaavn's channels), and one channel's page by its id. */
    val openBrowse: () -> Unit,
    val openChannel: (String) -> Unit,
) {
    /**
     * Opens the detail screen for an album, artist, playlist or show, or starts a radio station. Songs play instead; callers
     * handle those, because what plays with them depends on the screen.
     */
    fun open(entity: MediaEntity) {
        when (entity) {
            is Album -> openAlbum(entity.id)
            is Artist -> openArtist(entity.id)
            is Playlist -> openPlaylist(entity.id)
            is RadioStation -> playStation(entity)
            is PodcastShow -> openShow(entity.id)
            is Track -> Unit
        }
    }
}

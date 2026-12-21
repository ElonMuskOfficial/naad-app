package com.naad.music.ui.designsystem

import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.MediaEntity
import com.naad.music.model.Playlist
import com.naad.music.model.PodcastShow
import com.naad.music.model.RadioStation
import com.naad.music.model.Track

/** The two lines of text every card and row shows for an entity. */
fun MediaEntity.titleText(): String = when (this) {
    is Track -> title
    is Album -> title
    is Artist -> name
    is Playlist -> title
    is RadioStation -> title
    is PodcastShow -> title
}

/**
 * The line under a card's title (the approved design's rule): JioSaavn's own subtitle when it sends one; for a song, all
 * its main artists; otherwise what the item is ("Album · 8 songs", "Playlist", "Song"), so every card has a second line
 * telling what tapping it opens.
 */
fun MediaEntity.subtitleText(): String = when (this) {
    is Track -> artists.ifEmpty { "Song" }
    is Album -> subtitle ?: artists.ifEmpty { null } ?: songCount?.takeIf { it > 1 }?.let { "Album · $it songs" } ?: "Album"
    is Artist -> "Artist"
    is Playlist -> subtitle ?: "Playlist"
    is RadioStation -> subtitle ?: "Radio"
    is PodcastShow -> subtitle ?: "Podcast"
}

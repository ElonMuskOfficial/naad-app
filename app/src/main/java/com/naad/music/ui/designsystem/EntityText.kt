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

fun MediaEntity.subtitleText(): String? = when (this) {
    is Track -> artists.ifEmpty { null }
    is Album -> listOfNotNull(artists.ifEmpty { null }, year).joinToString(" · ").ifEmpty { null }
    is Artist -> "Artist"
    is Playlist -> songCount?.let { if (it == 1) "1 song" else "$it songs" } ?: "Playlist"
    is RadioStation -> subtitle ?: "Radio"
    is PodcastShow -> subtitle ?: "Podcast"
}

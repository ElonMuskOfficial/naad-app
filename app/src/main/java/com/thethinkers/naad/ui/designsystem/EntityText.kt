package com.thethinkers.naad.ui.designsystem

import com.thethinkers.naad.model.Album
import com.thethinkers.naad.model.Artist
import com.thethinkers.naad.model.MediaEntity
import com.thethinkers.naad.model.Playlist
import com.thethinkers.naad.model.Track

/** The two lines of text every card and row shows for an entity. */
fun MediaEntity.titleText(): String = when (this) {
    is Track -> title
    is Album -> title
    is Artist -> name
    is Playlist -> title
}

fun MediaEntity.subtitleText(): String? = when (this) {
    is Track -> artists.ifEmpty { null }
    is Album -> listOfNotNull(artists.ifEmpty { null }, year).joinToString(" · ").ifEmpty { null }
    is Artist -> "Artist"
    is Playlist -> songCount?.let { if (it == 1) "1 song" else "$it songs" } ?: "Playlist"
}

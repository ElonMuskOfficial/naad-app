package com.naad.music.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.naad.music.model.MediaEntity
import com.naad.music.model.Section
import com.naad.music.model.Track
import com.naad.music.playback.PlayerConnection
import com.naad.music.ui.Destinations
import com.naad.music.ui.designsystem.CarouselSection
import com.naad.music.ui.designsystem.SectionGap

/**
 * What tapping a card in one of JioSaavn's rows does: a song plays with the rest of the row's songs, a radio station
 * starts, anything else opens its page.
 */
fun openFromRow(entity: MediaEntity, row: List<MediaEntity>, player: PlayerConnection, destinations: Destinations, source: String? = null) {
    if (entity is Track) {
        val tracks = row.filterIsInstance<Track>()
        player.play(tracks, tracks.indexOf(entity), source = source)
    } else {
        destinations.open(entity)
    }
}

/**
 * JioSaavn's rows below an album, playlist or artist page, as the server titles and orders them. They follow track
 * rows, which keep 8 dp of their own, so the first row's gap is reduced by that; later rows are a full [SectionGap]
 * apart.
 */
fun LazyListScope.sectionRows(sections: List<Section>, player: PlayerConnection, destinations: Destinations) {
    itemsIndexed(sections, key = { index, section -> "section-$index-${section.title}" }) { index, section ->
        CarouselSection(
            section.title,
            section.items,
            onClick = { openFromRow(it, section.items, player, destinations) },
            Modifier.padding(top = if (index == 0) SectionGap - 8.dp else SectionGap),
            onSeeAll = section.more?.let { more -> { destinations.openSeeAll(section.title, more) } },
        )
    }
}

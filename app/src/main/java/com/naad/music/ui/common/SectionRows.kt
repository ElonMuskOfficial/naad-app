package com.naad.music.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import com.naad.music.model.MediaEntity
import com.naad.music.model.Section
import com.naad.music.model.Track
import com.naad.music.playback.PlayerConnection
import com.naad.music.ui.Destinations
import com.naad.music.ui.designsystem.SectionBlock
import com.naad.music.ui.designsystem.SectionSpacing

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
 * JioSaavn's rows below an album, playlist or artist page, as the server titles and orders them, each a
 * [SectionBlock] (no hero carousel: the page's own cover is the hero) one [SectionSpacing] below what comes before it.
 * A song in a row plays with the row's songs, from the row's title.
 */
fun LazyListScope.sectionRows(sections: List<Section>, player: PlayerConnection, destinations: Destinations) {
    itemsIndexed(sections, key = { index, section -> "section-$index-${section.key ?: section.title}" }) { index, section ->
        SectionBlock(
            section = section,
            index = index,
            onClick = { openFromRow(it, section.items, player, destinations, source = section.title) },
            onSeeAll = section.more?.let { more -> { destinations.openSeeAll(section.title, more) } },
            modifier = Modifier.padding(top = SectionSpacing),
            allowHero = false,
        )
    }
}
